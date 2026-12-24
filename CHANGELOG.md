# Changelog

## [0.1.24] — 24.12.2026

### Added
- **Playback speed from code** — `KinescopeVideoPlayer.getPlaybackSpeed()`; `setPlaybackSpeed` is now documented, ignores values of `0` or less and keeps the speed for the next videos. See [Settings menu — Speed from code](docs/settings-menu.md)
- **Start position on load** — `loadVideo(videoId, startPositionMs = …)` starts a video at a position in one load, instead of loading and then calling `seekTo` once ready (which buffered twice). See [Quick start — Switch video in the same player](docs/quick-start.md)
- **`KinescopePlayerOptions.controlsHideTimeoutMs`** — how long the controls stay without interaction while playing (default 3000 ms, `0` keeps them until a tap)
- **`KinescopeContentOrientationController.rotationAnimation`** — window rotation animation while the controller is attached; crossfade by default, `null` keeps the system rotation
- **`KinescopePlayerView.portraitSwitchCrossfadeMs`** — a portrait video fades in when `switchTargetView` switches between the inline and the fullscreen view (200 ms, `0` switches at once)

### Changed
- **Fullscreen on rotate is on by default** — turning a landscape video to landscape opens fullscreen while the fullscreen button is shown; turning back to portrait always leaves fullscreen. The controller calls the view's fullscreen button callback when `onRotateFullscreenRequest` is not set, so existing integrations get it without changes. `fullscreenOnRotate` is now `Boolean?`: `null` (default) — only while the button is shown, `true` — always, `false` — never. See [Fullscreen — Fullscreen on rotate](docs/fullscreen.md)
- **Faster start of protected (DRM) videos** — for DASH the license is requested as soon as the manifest is loaded, in parallel with the first segments, instead of after the first segment
- **Faster video switch** — the video surface is no longer hidden before the first frame, so the decoder starts with the source

### Fixed
- **Controls did not hide by themselves** after the start of playback (load, autoplay, a new video) — they stayed until a tap. The expanded options strip (⋯) now hides with the controls as well
- **Seek bar and buttons jumped** when entering or leaving fullscreen by rotation on phones: the inline player keeps the phone layout while the screen turns
- **`showFullscreenButton = false` / `setShowFullscreen(false)`** did not hide the fullscreen button

## [0.1.23] — 30.11.2026

### Fixed
- **Protected live broadcasts (Widevine over HLS)** — the player now attaches the Widevine license from the metadata (`drm.widevine.licenseUrl`) to HLS. Before, HLS was opened without DRM, so encrypted live broadcasts (HLS-only) did not play. DASH is unchanged. Needs Android 7.1 (API 25)+: protected HLS uses `cbcs`. See [Live — Protected live](docs/live.md)
- **`KinescopeVideo.isLive`** — also `true` when the metadata has a `live` block (the server can report `type = "vod"` for a running broadcast). Fixes Chromecast stream type for broadcasts and keeps `startTime` from seeking in a broadcast

### Added
- `KinescopeDrmNotSupportedException` — passed to `loadVideo` `onFailed` when protected HLS cannot play on the device (below Android 7.1); `KinescopeVideoPlayer.isHlsWidevineSupported()` to check in advance
- `KinescopeVideo.widevineLicenseUrl`, `KinescopeVideo.requiresHlsWidevine`

### Demo app
- **API token is entered in the app** — the token is no longer stored in the code: enter it on the main screen, it is saved on the device only. Screens that call the Kinescope API ask for it on first open
- **New main menu** — screens grouped into sections with short descriptions, API token status and SDK version
- **Live** shows a message when the device cannot play protected live (below Android 7.1)

### Known limitations
- Live broadcasts with `free` protection (ClearKey / `SAMPLE-AES` + `identity`) are not supported by Media3 and do not play

## [0.1.22] — 26.11.2026

### Breaking changes

> [!WARNING]
> Update your code when upgrading to 0.1.22. Apps that use only the player and do not download video need no changes.

**1. Download and DRM classes moved to `io.kinescope.sdk.download`.** The DRM classes are only for **offline** downloads (PSSH, offline license, `keySetId`), so they live next to `DownloadVideoOffline`. Online DRM playback needs no code and did not change.

| Old package (≤ 0.1.21) | Classes | New package (0.1.22) |
|---|---|---|
| `io.kinescope.sdk.shorts.download` | `VideoDownloadManager`, `VideoDownloadService`, `OfflineDownloadQualityHelper` | **`io.kinescope.sdk.download`** |
| `io.kinescope.sdk.shorts.drm` | `DrmHelper`, `DrmConfigurator`, `DrmContentProtection` | **`io.kinescope.sdk.download`** |

```diff
- import io.kinescope.sdk.shorts.download.VideoDownloadManager
- import io.kinescope.sdk.shorts.drm.DrmConfigurator
- import io.kinescope.sdk.shorts.drm.DrmHelper
+ import io.kinescope.sdk.download.VideoDownloadManager
+ import io.kinescope.sdk.download.DrmConfigurator
+ import io.kinescope.sdk.download.DrmHelper

- val drmHelper = DrmHelper(context, drmConfigurator) { video, pssh -> }
+ val drmHelper = DrmHelper<YourMetadata>(context, drmConfigurator) { video, pssh -> }
```

For downloads pass `io.kinescope.sdk.download.DrmContentProtection` to `DrmConfigurator` (Shorts keeps its own `io.kinescope.sdk.shorts.drm.DrmContentProtection` for online playback only). Storage did not change, so existing downloads and offline licenses keep working.

**2. Shorts is a separate dependency.** `kotlin-kinescope-player` no longer includes Shorts. If you use the Shorts feed, add:

```groovy
implementation 'io.kinescope:kotlin-kinescope-shorts:0.1.22'
```

**3. Only if your app uses Shorts: remove the Shorts offline code.** Shorts has no offline downloads any more, so this code no longer compiles:

- the `getOfflinePlayerActivityIntent(...)` override in your `ActivityProvider` — keep only `getMainActivityIntent()` and `pauseCurrentPlayer()`
- `KinescopeUiConfig.showOfflineButton`, `showSavedVideosButton`, `offlineButtonIconResId`, `savedVideosButtonIconResId`, `downloadNotificationIconResId`
- `NotificationHelper` and imports from `io.kinescope.sdk.shorts.download` / `io.kinescope.sdk.shorts.drm` (except `DrmContentProtection`)
- the offline player Activity you opened from the Shorts feed, if it was only used for that

To keep offline video, download it with the player artifact — see [Offline downloads](docs/offline-downloads.md).

### Added
- **Watermark from the server** — the player reads `sdk.watermark` from the video JSON and draws it over the video: text, `mode` (`random` — jumps around the frame, `stripes` — diagonal rows), `scale`, `display_timeout` (show/hide blinking) and `color` (`#RRGGBBAA`). Set it up in the Kinescope dashboard; no code needed. See [Customization — Watermark](docs/customization.md)
- **Download notification icon** — `VideoDownloadService.notificationIconResId`
- **Web embed parameters** in `KinescopePlayerOptions`, all off / unchanged by default: `startTime` (`t`), `dnt`, `autopause`, `header`, `background`, `transparent`, `autofocus`, `baseUrl`, `userAgent`. `disableFiles` maps to the existing `showAttachments`. See [Player options](docs/player-options.md)

### Changed
- **Player and Shorts are separate artifacts.** The SDK is split into two independent components: `io.kinescope:kotlin-kinescope-player` (player, offline downloads, DRM, Cast) and `io.kinescope:kotlin-kinescope-shorts` (vertical feed). Neither depends on the other. Apps that use only the player get a smaller APK
- **Offline downloads live in the player** — all download and DRM-download classes are in `io.kinescope.sdk.download` (see Breaking changes above)
- **Smaller libraries** — large images converted to WebP (`default_poster`, `live_awaiting_cover`, Shorts `bg_shorts_stub`) and template resources removed. Player AAR: 3.19 MB → 1.90 MB; Shorts AAR: 2.10 MB → 0.92 MB

### Removed (Shorts)
- Offline downloads in the Shorts feed: download / saved-videos buttons, offline playback, download service, `NotificationHelper`
- `KinescopeUiConfig.showOfflineButton`, `showSavedVideosButton`, `offlineButtonIconResId`, `savedVideosButtonIconResId`, `downloadNotificationIconResId`
- `ActivityProvider.getOfflinePlayerActivityIntent` — `ActivityProvider` now has only `getMainActivityIntent()` and `pauseCurrentPlayer()`
- `FOREGROUND_SERVICE` / `POST_NOTIFICATIONS` permissions from the Shorts manifest
- Android Studio template leftovers: `ic_launcher` icons, `Theme.ExoPlayer` / `Base.Theme.ExoPlayer` themes, `purple_*` / `teal_*` colors. They leaked into host apps and could clash with the app's own resources

## [0.1.21] — 24.11.2026

### Added
- **Fullscreen on rotate** — `KinescopeContentOrientationController.fullscreenOnRotate` (off by default): turning the device to landscape asks the host to enter fullscreen through `onRotateFullscreenRequest(true)`, turning it back to portrait asks to exit. Landscape videos only; respects the system auto-rotate switch (`respectSystemRotationLock`). See [Fullscreen](docs/fullscreen.md)
- **Viewer ID in analytics** — `KinescopePlayerOptions.externalId` is sent with every analytics event as `Session.ExternalID`, like `externalid` in the web embed. See [Analytics](docs/analytics.md)

### Fixed
- **Chapters popup** — no more endless layout loop (UI freeze) when the popup is positioned before the view has a size

## [0.1.20] — 20.10.2026

### Changed
- **Drawable icons** — all player SDK icons renamed with a `kinescope_` prefix (e.g. `ic_play` → `kinescope_ic_play`) to avoid resource merge clashes in multi-module host apps. Update any direct `R.drawable.ic_*` references to SDK icons accordingly.

## [0.1.19] — 16.10.2026

### Added
- **Disable subtitles** — `KinescopePlayerView.disableSubtitles()` turns the text track off, clears the overlay and keeps subtitles off on the next video until the viewer picks a track
- **Enable subtitles** — `KinescopePlayerView.enableSubtitles()` clears the host-off flag set by `disableSubtitles()` and selects the first track

### Fixed
- **Captions during sheet drag** — subtitle margin is not animated while the player is resized every frame, so a Compose video sheet no longer sticks; unused vertical drags pass through to the host. The captions search panel paints to the top edge and pads its content for the status bar, and `openCaptionsSearchIfHit` opens it from a forwarded tap
- **Portrait captions** — bottom offset follows the video, not the window. Rotating a tablet no longer lifts captions; in a portrait video they sit just above the control bar only while it is showing
- **Control icons** — the gap before the trailing icon cluster stays stable when a tablet rotates, including between the seek bar and the first visible button
- **Chapters popup** — the menu stays transparent until it is anchored, so it no longer flashes at the top-start corner

## [0.1.18] — 29.09.2026

### Added
- **Docs** — [Android TV](docs/android-tv.md): casting from the phone/tablet SDK to Android TV / Google Cast receivers (e.g. NVIDIA SHIELD)

### Fixed
- **Pre-start subtitles** — progressive / `SubtitleView` cues stay hidden until `hasStartedPlayback` (no flash over the poster)
- **Cast overlay never shown** — `android:id` on the `<include>` renamed the overlay root, so `findViewById(R.id.kinescope_cast_overlay)` was `null`
- **Cast receiver load** — manifests are sent as `application/dash+xml` / `application/x-mpegurl` (was `video/mp4`); HLS is flagged as fMP4 (CMAF); the Widevine license is sent only for DRM videos (from `drm.widevine.licenseUrl`), including HLS
- **Cast overlay chrome** — no local buffering spinner over the overlay; seek bar track visible; replay icon after the receiver finishes, and play reloads finished media
- **Cast playlist** — a video loaded while casting is sent to the receiver instead of the parked local player
- **Cast session resume** — an already connected session switches the screen to casting on `attach()`
- **Cast button** — hidden while no Cast device is reachable

## [0.1.17] — 14.09.2026

Maven Central version **0.1.17** (skips 0.1.8–0.1.16 so those numbers are not reused after the former JitPack tag line).  
Do not treat Maven Central `0.1.7` as equivalent to historical JitPack `0.1.7` / commit pins.

### Fixed
- **Player APIs restored after merge regression** — `titleChromeEnabled`, `setFramePreviewActive` (+ chrome suppression), poster Glide `fitCenter` / `showDefaultPoster` suppress path, and PiP+frame-preview gesture/chrome gates were dropped when resolving `KinescopePlayerView.kt` in favour of the Shorts branch; restored from `e72c3e3` / former `0.1.16` while keeping captions-search placement + safe-area insets
- **PiP rebuffer chrome** — `isBufferingSpinnerVisible` stays false in PiP; `showSeekFeedbackChrome` gated
- **Pre-start chrome** — control overlay auto-hide waits for `hasStartedPlayback`; loading spinner stays until `STATE_READY` (non-live)
- **R8 / analytics** — `consumer-rules.pro` keeps `com.google.protobuf.GeneratedMessageLite` and `io.kinescope.sdk.analytics.proto.**`

## [0.1.7] — 11.09.2026

### Distribution
- **Maven Central** — first Central publish of this Shorts/player line as `io.kinescope:kotlin-kinescope-player:0.1.7` (**note:** not the same content as historical JitPack tags named `0.1.7`)

### Fixed
- **Demo Shorts progressive feed** — failed catalog items no longer stall ordered emission; later videos still reach the pager
- **Demo catalog filters** — `PROJECT_ID` / `FOLDER_ID` default to `null`; blank strings are stripped before Dashboard `getAllVideos`
- **Demo Shorts DRM** — catalog HLS + description no longer skips playback JSON (Widevine license preserved)
- **Captions search insets** — top search panel refreshes when status-bar / safe-area overlap changes
- **Shorts sample feed** — Dashboard/playback OkHttp work runs on `Dispatchers.IO`; Widevine `token=` license URLs append the API key
- **Shorts onLowMemory** — no longer `VideoCache.release()` while players are reading the cache (avoids mid-playback stalls)

## [0.1.6] — 04.09.2026

### Distribution
- **Maven Central** — canonical coordinates: `io.kinescope:kotlin-kinescope-player:0.1.6`; **JitPack is no longer supported** for new integrations (legacy `com.github.kinescope:...` pins remain documented so existing apps are not forced to break)

### Added
- **Shorts description** — `description` from catalog/playback is bound under the title (18 Medium / 14 Regular, Figma Shorts)
- **Shorts posters** — `VideoData.posterUrl` is now rendered in the Shorts thumbnail overlay until the first playback frame arrives
- **Shorts API-only sample flow** — hardcoded Shorts videos were removed from the SDK/demo path; demo Shorts screens now load via `KinescopeVideoProvider`
- **Shorts feed filters** — `project_id` / `folder_id` / `per_page` on `KinescopeApiHelper.getAllVideos(...)`; demo config: `PROJECT_ID`, `FOLDER_ID`, `SHORTS_FEED_LIMIT` (default `50`)
- **Configurable feed size** — `KinescopeUrls(limit = …)` (default `50`)
- **`KinescopeShortsConfig`** — public runtime config in the Shorts SDK (`API_KEY`, `PROJECT_ID`, `FOLDER_ID`, `FEED_LIMIT`) for host apps; sample Dashboard provider stays in `kotlin-kinescope-shorts/app` only (not in the AAR)
- **`KinescopeUiConfig`** — show/hide Shorts side actions, play overlay, scrub/timeline, and preload stub; swap icons (`*IconResId`), sizes (`actionButtonSizeDp` / `playButtonSizeDp`), seek bar colours, and custom stub (`preloadImageResId`)
- **Adaptive Shorts preload** — `PlaybackHealthMonitor` + `PreloadHealth` tiers (`CRITICAL` / `LOW` / `MEDIUM` / `HIGH`) from buffer ahead, bandwidth estimate, Wi‑Fi/metered network, and weak-device caps; depth of `+1` player preload and segment prefetch scales with health

### Changed
- **Shorts scrub UX** — timeline visible on pause / while scrubbing; seek only after hold+drag (tap alone does not seek); time chip follows progress while scrubbing
- **Shorts preload / pooling** — visible pages now reuse the player pool; `+1` prepared player is handed off to the bound page instead of being recreated
- **Shorts cache warmup** — `+2` (and one back item on stronger devices) now warms `VideoCache` by fetching HLS playlists / first segments without creating a second player
- **Shorts current-playback priority** — non-essential preload pauses while the current page rebuffers or while the feed is actively scrolling/flinging, then resumes with debounce
- **Shorts lifecycle** — backgrounding only pauses playback (no `releaseAll` / `clearMediaItems`); resume restores the current page
- **Demo Shorts startup** — progressive feed (`loadVideosProgressive`): pager opens with the first ready video; remaining items append while playback metadata loads in parallel (catalog `hls_link` preferred when present; playback JSON fetched when description is missing)
- **Dashboard catalog client** — `getAllVideos` can filter by project/folder instead of only client-side filtering after the first unfiltered page; `KinescopeVideoApi` includes optional `subtitle` / `description`
- **Shorts layout resource** — renamed to `shorts_*` layouts/drawables/colors so demo/player resources cannot override Shorts UI; removed leftover Shorts assets from the main player module and demo (`custom_player_control_view`, old `list_video` / `activity_save_video_player`)

### Fixed
- **Player settings gear (non-HD)** — restored a valid `evenOdd` vector so the gear no longer renders with a missing quadrant below 1080p
- **Shorts reopen playback** — `VideoCache.release()` no longer leaves a released cache that blocked playback on the next Shorts open; pool shutdown clears players cleanly
- **Shorts domain-restriction toast** — HTTP 403 / Dashboard `4030403` («forbidden») shows a domain-restriction message instead of a generic Source error


## [0.1.5] — 17.08.2026

### Added
- **`drmAuthToken`** — `KinescopePlayerOptions.drmAuthToken` passes `drmauthtoken` on `{videoId}.json` (same as web embed / RN), enabling Authorization Backend with DRM-protected videos
- **`showDefaultPoster`** — opt out of the built-in `default_poster` fallback when metadata has no poster URL (default remains `true`)

### Notes
- Live awaiting cover was already controllable via `showLiveAwaitingCover` (default `true`)
- **Domain restrictions** — when the video is limited to specific domains, call `kinescopePlayer.setReferer("https://your-domain.com/")` before `loadVideo` so the app’s `Referer` matches the allow list (default is `https://kinescope.io/`). This does not open embedding on other sites; see [player-options.md](docs/player-options.md)

## [0.1.4] — 13.08.2026

### Added
- **Offline download quality picker** — before caching, choose a single HLS/DASH quality (`DownloadVideoOffline.listDownloadQualities` / `startDownloadWithQuality`)
- Quality labels from embed `quality_map.name` in settings and the download picker
- **`KinescopeContentOrientationController`** — screen orientation follows video aspect (portrait stays portrait, including fullscreen) for any `KinescopePlayerView`

### Changed
- Offline download cache uses `NoOpCacheEvictor` (Media3 requirement) instead of a 300 MB LRU limit
- Offline quality selection uses an explicit `TrackSelectionOverride` / filtered HLS master so the chosen height is what gets cached
- Demo activities use content-aware orientation instead of always forcing landscape in fullscreen
- Fullscreen captions sit lower (just above the control bar) when the control overlay is shown
- Inline (non-fullscreen) captions also sit just above the control bar when chrome is shown
- Paused playback no longer keeps top/bottom gradient overlays stuck after a tap to dismiss chrome
- Offline fullscreen no longer flashes the play icon after `switchTargetView` (removed premature `setPlayer`)

### Fixed
- **Decoder / playback after re-download** — probing qualities (or downloading the same video again) no longer leaves the OEM secure AVC decoder stuck (`c2.qti.avc.decoder.secure`); offline playback uses the secure-decoder workaround + fallback so the video plays after download
- Download progress no longer rolls back mid-download when the cache hit the old 300 MB LRU cap
- Intermittent offline Source error from holey completed downloads after LRU eviction; offline `CacheDataSource` no longer sets `FLAG_IGNORE_CACHE_ON_ERROR` with a null upstream

## [0.1.3] — 30.07.2026

### Added
- **`setLocalSource(uri, autoplay)`** — play a local/progressive URI (`content://`, `file://`, progressive HTTP) through `KinescopeVideoPlayer` without a Kinescope media id; see [docs/local-playback.md](docs/local-playback.md)

## [0.1.2] — 23.07.2026

### Added
- **Tap captions to search** — tapping the on-video caption box opens Captions search
- **Fullscreen Captions search** — panel fills the player height; dark backdrop stays full-bleed while search field and list use side insets

### Changed
- Fullscreen captions sit slightly lower and use wider side margins so the caption box is not edge-to-edge
- Inline (non-fullscreen) captions sit slightly closer to the bottom edge
- Fullscreen caption text size is slightly smaller relative to player height

### Fixed
- Subtitles settings menu no longer clips the last language when the Captions search row is shown (one language was hidden with a single track; with two languages only one appeared)
- Captions no longer flash/flicker when the control overlay appears (progressive overlay no longer briefly doubles onto `SubtitleView`)

## [0.1.1] — 14.07.2026

### Added (Live)
- **Live informer** — bottom-left badge while a scheduled broadcast has not started yet; replaces the buffering spinner and shows the start time plus a countdown title (`Прямой эфир через N мин` / hours / days)
- **`showLiveStartDate(startDate)`** — display the scheduled start from `KinescopeVideo.live.startsAt`, `hideLiveStartDate()` to dismiss
- **`showLiveAwaitingCover()`** — default awaiting poster before the stream starts; opt out with `KinescopePlayerOptions.showLiveAwaitingCover = false`
- **Live badge layout** — horizontal gap between the **Live** / **В эфире** badge and the seek bar so labels no longer overlap

### Fixed
- Playback stall toast no longer appears while waiting for a live broadcast to start
- Live informer switches to **В ожидании эфира** when one second or less remains before the scheduled start
