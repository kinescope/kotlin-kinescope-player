package io.kinescope.sdk.player

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.dash.DashChunkSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.hls.HlsManifest
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import io.kinescope.sdk.api.KinescopeFetch
import io.kinescope.sdk.logger.KinescopeLogger
import io.kinescope.sdk.logger.KinescopeLoggerLevel
import io.kinescope.sdk.models.videos.KinescopeVideo
import io.kinescope.sdk.network.FetchBuilder
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.lang.ref.WeakReference

@UnstableApi
class KinescopeVideoPlayer(
    val context: Context,
    val kinescopePlayerOptions: KinescopePlayerOptions
) {
    constructor(context: Context) : this(context, KinescopePlayerOptions())

    var exoPlayer: ExoPlayer? = null
    var onSourceChanged: ((source: String, metricUrl: String?) -> Unit)? = null

    /** [KinescopePlayerOptions.userAgent] or the SDK default for media requests. */
    private val mediaUserAgent: String
        get() = kinescopePlayerOptions.userAgent?.takeIf { it.isNotBlank() }
            ?: KinescopePlayerOptions.DEFAULT_USER_AGENT
    private var currentKinescopeVideo: KinescopeVideo? = null
    /** height → display name from embed `quality_map.name`. */
    private var qualityNamesByHeight: Map<Int, String> = emptyMap()
    private var fetch: KinescopeFetch
    /** Options the current [fetch] was built with; rebuilt when they change. */
    private var fetchConfig: Triple<String, String?, String?>
    private var boundLifecycle: Lifecycle? = null
    private var lifecycleObserver: DefaultLifecycleObserver? = null
    private var resumeOnStart = false
    private var playerHost: KinescopePlayerHost? = null

    /**
     * `true` while a protected HLS video (live broadcast) is loaded: the secure video decoder is
     * used first, so the picture cannot be screenshotted or screen-recorded. Read on the playback
     * thread when a decoder is created.
     */
    @Volatile
    private var preferSecureVideoDecoder = false

    // Declared before init: init adds it to the player.
    private val autopauseListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) pauseOtherPlayersForAutopause(this@KinescopeVideoPlayer)
        }
    }

    private var drmSessionManagerProvider = DefaultDrmSessionManagerProvider()

    private var preacquiredDrmSession: DrmSessionManager.DrmSessionReference? = null
    private var drmPreacquireAttempted = false

    private val drmPreacquireListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            maybePreacquireDrmSession()
        }
    }

    init {
        val toneMapToSdr = KinescopeHdrHelper.shouldToneMapToSdr(context, kinescopePlayerOptions.hdrToneMapping)
        val renderersFactory = if (toneMapToSdr) {
            KinescopeToneMappingRenderersFactory(context, requestOpenGlToneMapping = true)
        } else {
            androidx.media3.exoplayer.DefaultRenderersFactory(context)
        }
        KinescopeSecureDecoderWorkaround.applyTo(renderersFactory) { preferSecureVideoDecoder }

        val playerBuilder = ExoPlayer.Builder(context)
            .setTrackSelector(DefaultTrackSelector(context, AdaptiveTrackSelection.Factory()))
            .setSeekBackIncrementMs(10000)
            .setSeekForwardIncrementMs(10000)
            .setRenderersFactory(renderersFactory)
        exoPlayer = playerBuilder.build()
        playerHost = exoPlayer?.let { KinescopePlayerHost(it) }
        exoPlayer?.addListener(autopauseListener)
        exoPlayer?.addListener(drmPreacquireListener)
        registerForAutopause(this)

        fetchConfig = currentFetchConfig()
        fetch = buildFetch(fetchConfig)
        exoPlayer?.let { KinescopeHdrHelper.configure(it, context, kinescopePlayerOptions.hdrToneMapping) }
    }

    private fun getDashMediaSource(dashLink: String): DashMediaSource {
        val headers: MutableMap<String, String> = HashMap()
        headers["Origin"] = "*/*"
        headers["x-drm-type"] = "widevine"
        headers["Referer"] = kinescopePlayerOptions.referer

        val defaultHttpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(mediaUserAgent)
            .setDefaultRequestProperties(headers)
            .setTransferListener(
                DefaultBandwidthMeter.Builder(context)
                    .setResetOnNetworkTypeChange(false)
                    .build()
            )

        val dashChunkSourceFactory: DashChunkSource.Factory = DefaultDashChunkSource.Factory(
            defaultHttpDataSourceFactory
        )

        val manifestUri = Uri.parse(dashLink)
        val manifestDataSourceFactory =
            KinescopeManifestPrefetchDataSourceFactory(defaultHttpDataSourceFactory, manifestUri)

        return DashMediaSource.Factory(dashChunkSourceFactory, manifestDataSourceFactory)
            .setDrmSessionManagerProvider(drmSessionManagerProvider)
            .setManifestParser(KinescopeDashManifestParser())
            .setLoadErrorHandlingPolicy(KinescopeErrorHandlingPolicy())
            .createMediaSource(
                MediaItem.Builder().setUri(manifestUri)
                    .applyKinescopeWidevineDrm()
                    .setMimeType(MimeTypes.APPLICATION_MPD)
                    .setTag(null)
                    .build()
            )
    }

    private fun setVideo(kinescopeVideo: KinescopeVideo, startPositionMsOverride: Long? = null) {
        val source: String
        releasePreacquiredDrmSession()
        drmSessionManagerProvider = DefaultDrmSessionManagerProvider()

        val mediaSource = when {
            kinescopeVideo.dashLink.isNullOrEmpty().not() -> {
                source = kinescopeVideo.dashLink.orEmpty()
                preferSecureVideoDecoder = false
                if (getShowSubtitles() && kinescopeVideo.subtitles.isNotEmpty()) {
                    KinescopeSubtitleMediaSources.createDashWithSideloadedSubtitles(
                        video = kinescopeVideo,
                        referer = kinescopePlayerOptions.referer,
                        userAgent = mediaUserAgent,
                        drmSessionManagerProvider = drmSessionManagerProvider,
                    )
                } else {
                    getDashMediaSource(kinescopeVideo.dashLink.orEmpty())
                }
            }

            kinescopeVideo.hlsLink.isNullOrEmpty().not() -> {
                source = kinescopeVideo.hlsLink.orEmpty()
                preferSecureVideoDecoder = kinescopeVideo.widevineLicenseUrl != null
                HlsMediaSource.Factory(
                    KinescopeManifestPrefetchDataSourceFactory(
                        DefaultHttpDataSource.Factory().setUserAgent(mediaUserAgent),
                        Uri.parse(source),
                    ),
                )
                    .setDrmSessionManagerProvider(drmSessionManagerProvider)
                    .setLoadErrorHandlingPolicy(KinescopeErrorHandlingPolicy())
                    .setExtractorFactory(KinescopeHlsExtractorFactory())
                    .createMediaSource(hlsMediaItem(kinescopeVideo))
            }

            else -> return
        }

        currentKinescopeVideo = kinescopeVideo
        onSourceChanged?.invoke(
            source,
            kinescopeVideo.sdk?.metricUrl
        )

        val startPositionMs = (
            startPositionMsOverride?.coerceAtLeast(0L)
                ?: KinescopePlayerOptions.startPositionMs(kinescopePlayerOptions.startTime)
            )?.takeUnless { kinescopeVideo.isLive }
        if (startPositionMs != null) {
            exoPlayer?.setMediaSource(mediaSource, startPositionMs)
        } else {
            exoPlayer?.setMediaSource(mediaSource)
        }
        applyPlaybackOptions()
        val castHandler = castVideoChangedHandler.takeIf { isCasting }
        exoPlayer?.playWhenReady = kinescopePlayerOptions.autoplay && castHandler == null
        exoPlayer?.prepare()
        castHandler?.invoke(kinescopeVideo)
    }

    /**
     * HLS item. With a Widevine license URL in the metadata (protected live, HLS-only video)
     * the DRM configuration is attached — without it Media3 cannot open encrypted tracks.
     */
    private fun hlsMediaItem(video: KinescopeVideo): MediaItem {
        val builder = MediaItem.Builder().setUri(video.hlsLink.orEmpty())
        video.widevineLicenseUrl?.let { licenseUrl ->
            builder.setDrmConfiguration(
                MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                    .setLicenseUri(licenseUrl)
                    .setMultiSession(true)
                    .build(),
            )
        }
        return builder.build()
    }

    /**
     * Plays a local or progressive media URI (for example `content://`, `file://`, or a
     * progressive HTTP URL) without loading a Kinescope media id.
     *
     * Clears [getVideo] metadata (no quality/subtitle/chapter menus from Kinescope).
     * Hide unused chrome on the call site with `setShow*` / settings visibility if needed.
     *
     * Invokes [onSourceChanged] with `uri.toString()` and `metricUrl = null`.
     */
    fun setLocalSource(uri: Uri, autoplay: Boolean = false) {
        releasePreacquiredDrmSession()
        currentKinescopeVideo = null
        preferSecureVideoDecoder = false
        onSourceChanged?.invoke(uri.toString(), null)
        exoPlayer?.setMediaItem(MediaItem.fromUri(uri))
        applyPlaybackOptions()
        exoPlayer?.playWhenReady = autoplay
        exoPlayer?.prepare()
    }

    fun applyPlaybackOptions() {
        exoPlayer?.let { player ->
            player.volume = if (kinescopePlayerOptions.muted) 0f else 1f
            player.repeatMode = if (kinescopePlayerOptions.loop) {
                Player.REPEAT_MODE_ALL
            } else {
                Player.REPEAT_MODE_OFF
            }
        }
    }

    private fun maybePreacquireDrmSession() {
        if (drmPreacquireAttempted) return
        val player = exoPlayer ?: return
        val manifest = player.currentManifest ?: return
        val mediaItem = player.currentMediaItem ?: return
        if (mediaItem.localConfiguration?.drmConfiguration == null) return
        val format = when (manifest) {
            is DashManifest -> {
                drmPreacquireAttempted = true
                protectedFormatOf(manifest)
            }
            is HlsManifest -> {
                drmPreacquireAttempted = true
                protectedFormatOf(manifest)
            }
            else -> null
        } ?: return
        preacquiredDrmSession = runCatching {
            drmSessionManagerProvider.get(mediaItem).preacquireSession(null, format)
        }.onFailure {
            KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "DRM preacquire skipped: ${it.message}")
        }.getOrNull()
    }

    private fun protectedFormatOf(manifest: DashManifest): Format? {
        var fallback: Format? = null
        for (periodIndex in 0 until manifest.periodCount) {
            for (adaptationSet in manifest.getPeriod(periodIndex).adaptationSets) {
                for (representation in adaptationSet.representations) {
                    val format = representation.format
                    if (format.drmInitData == null) continue
                    if (adaptationSet.type == C.TRACK_TYPE_VIDEO) return format
                    if (fallback == null) fallback = format
                }
            }
        }
        return fallback
    }

    private fun protectedFormatOf(manifest: HlsManifest): Format? {
        val drmInitData = manifest.mediaPlaylist.segments
            .firstNotNullOfOrNull { it.drmInitData }
            ?: manifest.multivariantPlaylist.sessionKeyDrmInitData.firstOrNull()
            ?: return null
        return Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H264)
            .setDrmInitData(drmInitData)
            .build()
    }

    private fun releasePreacquiredDrmSession() {
        preacquiredDrmSession?.release()
        preacquiredDrmSession = null
        drmPreacquireAttempted = false
    }

    private fun fetchUpdate() {
        fetchConfig = currentFetchConfig()
        fetch = buildFetch(fetchConfig)
    }

    private fun currentFetchConfig(): Triple<String, String?, String?> = Triple(
        kinescopePlayerOptions.referer,
        kinescopePlayerOptions.baseUrl?.takeIf { it.isNotBlank() },
        kinescopePlayerOptions.userAgent?.takeIf { it.isNotBlank() },
    )

    private fun buildFetch(config: Triple<String, String?, String?>): KinescopeFetch =
        FetchBuilder.getKinescopeFetch(
            referer = config.first,
            baseUrl = config.second,
            userAgent = config.third,
        )

    /** Picks up `referer` / `baseUrl` / `userAgent` changed directly in the options. */
    private fun ensureFetchUpToDate() {
        if (currentFetchConfig() != fetchConfig) fetchUpdate()
    }

    fun getVideo(): KinescopeVideo? = currentKinescopeVideo

    /**
     * Sets quality labels from embed `quality_map` (track height → name).
     * Used for offline playback when [getVideo] is unavailable.
     */
    fun setQualityNamesByHeight(namesByHeight: Map<Int, String>) {
        qualityNamesByHeight = namesByHeight
    }

    fun qualityNamesByHeight(): Map<Int, String> {
        if (qualityNamesByHeight.isNotEmpty()) {
            return qualityNamesByHeight
        }
        return currentKinescopeVideo?.qualityMap
            ?.mapNotNull { entry ->
                val name = entry.name.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                entry.height to name
            }
            ?.toMap()
            .orEmpty()
    }

    /** Active media3 player for UI binding (local ExoPlayer by default, CastPlayer when casting). */
    val playbackPlayer: Player?
        get() = playerHost?.activePlayer

    val isCasting: Boolean
        get() = playerHost?.isCasting == true

    /**
     * Facade for swapping the active player (e.g. local ExoPlayer ↔ CastPlayer).
     */
    fun getOrCreatePlayerHost(): KinescopePlayerHost? {
        val player = exoPlayer ?: return null
        return playerHost ?: KinescopePlayerHost(player).also { playerHost = it }
    }

    fun switchToCastPlayer(castPlayer: Player) {
        playerHost?.switchTo(castPlayer)
    }

    fun switchToLocalPlayer() {
        playerHost?.switchToLocal()
    }

    /**
     * Binds pause/resume/release to the Android lifecycle.
     *
     * @param isPipActive Skip pause on [Lifecycle.Event.ON_STOP] while PiP is active.
     * @param backgroundPlaybackAllowed Keep playback running across stop/start.
     */
    fun bindLifecycle(
        lifecycle: Lifecycle,
        isPipActive: () -> Boolean = { false },
        backgroundPlaybackAllowed: Boolean = kinescopePlayerOptions.backgroundPlaybackAllowed,
        releaseOnDestroy: Boolean = true,
    ) {
        unbindLifecycle()
        val observer = object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                if (backgroundPlaybackAllowed) {
                    val finishing = (owner as? Activity)?.isFinishing == true
                    if (finishing) {
                        KinescopePlaybackService.disconnect(context)
                        pause()
                        return
                    }
                    KinescopePlaybackService.connect(context, this@KinescopeVideoPlayer)
                    return
                }
                if (isPipActive()) return
                resumeOnStart = playbackPlayer?.playWhenReady == true
                pause()
            }

            override fun onStart(owner: LifecycleOwner) {
                if (backgroundPlaybackAllowed) {
                    KinescopePlaybackService.disconnect(context)
                }
                if (backgroundPlaybackAllowed || !resumeOnStart) return
                resumeOnStart = false
                play()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                KinescopePlaybackService.disconnect(context)
                unbindLifecycle()
                if (releaseOnDestroy) {
                    releasePlayerEngine()
                }
            }
        }
        boundLifecycle = lifecycle
        lifecycleObserver = observer
        lifecycle.addObserver(observer)
    }

    fun unbindLifecycle() {
        val lifecycle = boundLifecycle ?: return
        lifecycleObserver?.let { lifecycle.removeObserver(it) }
        boundLifecycle = null
        lifecycleObserver = null
        resumeOnStart = false
    }

    fun loadVideo(
        videoId: String,
        onSuccess: ((KinescopeVideo?) -> Unit)? = null,
        onFailed: ((t: Throwable?) -> Unit)? = null,
    ) {
        loadVideo(videoId, startPositionMs = null, onSuccess = onSuccess, onFailed = onFailed)
    }

    fun loadVideo(
        videoId: String,
        startPositionMs: Long?,
        onSuccess: ((KinescopeVideo?) -> Unit)? = null,
        onFailed: ((t: Throwable?) -> Unit)? = null,
    ) {
        ensureFetchUpToDate()
        val drmAuthToken = kinescopePlayerOptions.drmAuthToken?.takeIf { it.isNotBlank() }
        fetch.getVideo(videoId = videoId, drmAuthToken = drmAuthToken)
            .enqueue(object : Callback<KinescopeVideo> {
            override fun onResponse(
                call: Call<KinescopeVideo>,
                response: Response<KinescopeVideo>
            ) {
                if (response.isSuccessful) {
                    val video = response.body()!!
                    if (video.requiresHlsWidevine && !isHlsWidevineSupported()) {
                        val error = KinescopeDrmNotSupportedException(
                            "Protected HLS (Widevine cbcs) needs Android 7.1 (API " +
                                "$MIN_SDK_HLS_WIDEVINE) or newer, device has API ${Build.VERSION.SDK_INT}",
                        )
                        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, error.message.orEmpty())
                        onFailed?.invoke(error)
                        return
                    }
                    setVideo(video, startPositionMs)
                    if (kinescopePlayerOptions.autoplay) {
                        play()
                    }
                    onSuccess?.invoke(video)
                } else {
                    KinescopeLogger.log(
                        KinescopeLoggerLevel.NETWORK,
                        "LoadVideo isSuccessful false"
                    )
                    onFailed?.invoke(null)
                }
            }

            override fun onFailure(call: Call<KinescopeVideo>, t: Throwable) {
                if (onFailed != null) {
                    onFailed(t)
                };
                KinescopeLogger.log(
                    KinescopeLoggerLevel.NETWORK,
                    "LoadVideo failed: $t.message.toString()"
                )
            }
        })
    }

    /** Set by [KinescopeCastSession] while casting; replays finished media on the receiver. */
    internal var castPlayHandler: (() -> Unit)? = null

    /** Set by [KinescopeCastSession] while casting; sends a newly loaded video to the receiver. */
    internal var castVideoChangedHandler: ((KinescopeVideo) -> Unit)? = null

    /** Set by [KinescopeCastSession] while casting; the cast overlay shows replay when true. */
    internal var castPlaybackFinished: (() -> Boolean)? = null

    fun play() {
        val castPlay = castPlayHandler
        if (isCasting && castPlay != null) castPlay() else playbackPlayer?.play()
        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "Start playing")
    }

    fun pause() {
        playbackPlayer?.pause()
        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "Pause playing")
    }

    fun stop() {
        playbackPlayer?.stop()
        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "Stop playing")
    }

    fun release() {
        KinescopePlaybackService.disconnect(context)
        unbindLifecycle()
        releasePlayerEngine()
    }

    private fun releasePlayerEngine() {
        releasePreacquiredDrmSession()
        exoPlayer?.removeListener(drmPreacquireListener)
        exoPlayer?.removeListener(autopauseListener)
        exoPlayer?.release()
        exoPlayer = null
        playerHost = null
        unregisterForAutopause(this)
    }

    /**
     * Swaps the local ExoPlayer instance (e.g. custom offline DRM engine).
     * Re-attach [io.kinescope.sdk.view.KinescopePlayerView] via [setPlayer] after calling this.
     */
    fun replaceExoPlayer(player: ExoPlayer) {
        releasePreacquiredDrmSession()
        exoPlayer?.removeListener(drmPreacquireListener)
        exoPlayer?.removeListener(autopauseListener)
        exoPlayer?.release()
        exoPlayer = player
        playerHost = KinescopePlayerHost(player)
        player.addListener(autopauseListener)
        player.addListener(drmPreacquireListener)
        registerForAutopause(this)
    }

    fun seekTo(toMilliSeconds: Long) {
        val player = playbackPlayer ?: return
        player.seekTo(player.contentPosition + toMilliSeconds)
        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "seek to ${toMilliSeconds / 1000} seconds")
    }

    fun seekToPosition(positionMs: Long) {
        playbackPlayer?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun moveForward() {
        playbackPlayer?.seekForward()
        KinescopeLogger.log(
            KinescopeLoggerLevel.PLAYER,
            "Moved forward to ${exoPlayer?.seekParameters?.toleranceAfterUs}"
        )
    }

    fun moveBack() {
        playbackPlayer?.seekBack()
        KinescopeLogger.log(
            KinescopeLoggerLevel.PLAYER,
            "Moved back to ${exoPlayer?.seekParameters?.toleranceBeforeUs}"
        )
    }

    fun setReferer(value: String) {
        kinescopePlayerOptions.referer = value
        fetchUpdate()
        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "Referer $value")
    }

    fun setPlaybackSpeed(speed: Float) {
        if (!(speed > 0f) || !speed.isFinite()) {
            KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "Ignored playback speed $speed")
            return
        }
        exoPlayer?.setPlaybackSpeed(speed)
        if (isCasting) {
            playbackPlayer?.setPlaybackSpeed(speed)
        }
        KinescopeLogger.log(KinescopeLoggerLevel.PLAYER, "Playback speed changed to $speed")
    }

    fun getPlaybackSpeed(): Float =
        (playbackPlayer ?: exoPlayer)?.playbackParameters?.speed ?: 1f

    fun setShowSubtitles(value: Boolean) {
        kinescopePlayerOptions.showSubtitlesButton = value
    }

    fun setShowCast(value: Boolean) {
        kinescopePlayerOptions.showCastButton = value
    }

    fun getShowCast(): Boolean = kinescopePlayerOptions.showCastButton

    fun setShowOptions(value: Boolean) {
        kinescopePlayerOptions.showOptionsButton = value
    }

    fun getShowSubtitles(): Boolean {
        return kinescopePlayerOptions.showSubtitlesButton
    }

    fun setShowFullscreen(value: Boolean) {
        kinescopePlayerOptions.showFullscreenButton = value
    }

    fun setShowPlayPauseButton(value: Boolean) {
        kinescopePlayerOptions.showPlayPauseButton = value
    }

    fun setShowPlaybackSpeedInSettings(value: Boolean) {
        kinescopePlayerOptions.showPlaybackSpeedInSettings = value
    }

    fun setShowAudioOnlyQualityInSettings(value: Boolean) {
        kinescopePlayerOptions.showAudioOnlyQualityInSettings = value
    }

    fun setShowAudioTracksInSettings(value: Boolean) {
        kinescopePlayerOptions.showAudioTracksInSettings = value
    }

    companion object {
        /** Widevine with `cbcs` (protected HLS, live broadcasts) works from Android 7.1. */
        const val MIN_SDK_HLS_WIDEVINE = Build.VERSION_CODES.N_MR1

        /** `false` on Android 5.0–7.0: protected HLS cannot be played there. */
        @JvmStatic
        fun isHlsWidevineSupported(): Boolean = Build.VERSION.SDK_INT >= MIN_SDK_HLS_WIDEVINE

        /** Live players, for [KinescopePlayerOptions.autopause]. Main thread only. */
        private val autopausePlayers = mutableListOf<WeakReference<KinescopeVideoPlayer>>()

        private fun registerForAutopause(player: KinescopeVideoPlayer) {
            autopausePlayers.removeAll { it.get() == null || it.get() === player }
            autopausePlayers.add(WeakReference(player))
        }

        private fun unregisterForAutopause(player: KinescopeVideoPlayer) {
            autopausePlayers.removeAll { it.get() == null || it.get() === player }
        }

        /** [started] began playing: pause every other player that has `autopause` on. */
        internal fun pauseOtherPlayersForAutopause(started: KinescopeVideoPlayer) {
            autopausePlayers.removeAll { it.get() == null }
            autopausePlayers.mapNotNull { it.get() }
                .filter { it !== started && it.kinescopePlayerOptions.autopause }
                .forEach { other ->
                    if (other.playbackPlayer?.playWhenReady == true) other.pause()
                }
        }
    }
}