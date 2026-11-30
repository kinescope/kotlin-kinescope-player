package io.kinescope.sdk.models.videos

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.io.Serializable

@JsonClass(generateAdapter = true)
data class KinescopeVideo(
    @Json(name = "id") val id: String,
    @Json(name = "workspace_id") val workspaceId: String,
    @Json(name = "project_id") val projectId: String,
    @Json(name = "folder_id") val folderId: String?,
    @Json(name = "type") val type: String,
    @Json(name = "title") val title: String,
    @Json(name = "subtitle") val subtitle: String?,
    @Json(name = "description") val description: String,
    @Json(name = "chapters") val chapters: KinescopeVideoChapter,
    @Json(name = "poster") val poster: KinescopeVideoPoster?,
    @Json(name = "attachments") val attachments: List<KinescopeVideoAttachments>,
    @Json(name = "subtitles") val subtitles: List<KinescopeVideoSubtitle>,
    @Json(name = "duration") val duration: Float,
    @Json(name = "live") val live: KinescopeVideoLive?,
    @Json(name = "hls_link") val hlsLink: String?,
    @Json(name = "dash_link") val dashLink: String?,
    @Json(name = "sdk") val sdk: KinescopeSdk?,
    @Json(name = "quality_map") val qualityMap: List<KinescopeQualityMapEntry>? = null,
    @Json(name = "drm") val drm: KinescopeVideoDrm? = null,
) : Serializable {

    /**
     * Live broadcast, also while it has not started yet: `type == "live"` or a `live` block.
     * The metadata may report `type = "vod"` for a running broadcast, so `live` is checked too.
     */
    val isLive: Boolean
        get() = type == TYPE_LIVE || live != null

    /** Widevine license URL from the metadata (`drm.widevine.licenseUrl`), `null` when blank. */
    val widevineLicenseUrl: String?
        get() = drm?.widevine?.licenseUrl?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Plays over HLS with Widevine: no DASH link, an HLS link and a license URL — protected live
     * broadcasts are HLS-only. Such streams use `cbcs` encryption, supported from Android 7.1 (API 25).
     */
    val requiresHlsWidevine: Boolean
        get() = dashLink.isNullOrEmpty() && !hlsLink.isNullOrEmpty() && widevineLicenseUrl != null

    companion object {
        private const val TYPE_LIVE = "live"
    }
}