package io.kinescope.sdk.models.videos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Live detection and protected HLS (0.1.23). */
class KinescopeVideoLiveDrmTest {

    @Test
    fun live_byType() {
        assertTrue(video(type = "live").isLive)
    }

    @Test
    fun live_byLiveBlock_evenWhenTypeIsVod() {
        assertTrue(video(type = "vod", live = KinescopeVideoLive(startsAt = null, metricsUrl = null)).isLive)
    }

    @Test
    fun vod_isNotLive() {
        assertFalse(video(type = "vod").isLive)
    }

    @Test
    fun widevineLicenseUrl_blankIsNull() {
        assertNull(video(licenseUrl = "  ").widevineLicenseUrl)
        assertNull(video(licenseUrl = null).widevineLicenseUrl)
        assertEquals("https://license.example/acquire", video(licenseUrl = " https://license.example/acquire ").widevineLicenseUrl)
    }

    @Test
    fun hlsOnlyWithLicense_requiresHlsWidevine() {
        assertTrue(video(hls = "https://x/master.m3u8", dash = null, licenseUrl = "https://l").requiresHlsWidevine)
    }

    @Test
    fun dashAvailable_doesNotRequireHlsWidevine() {
        assertFalse(video(hls = "https://x/master.m3u8", dash = "https://x/manifest.mpd", licenseUrl = "https://l").requiresHlsWidevine)
    }

    @Test
    fun noLicense_doesNotRequireHlsWidevine() {
        assertFalse(video(hls = "https://x/master.m3u8", dash = null, licenseUrl = null).requiresHlsWidevine)
    }

    private fun video(
        type: String = "vod",
        live: KinescopeVideoLive? = null,
        hls: String? = "https://x/master.m3u8",
        dash: String? = null,
        licenseUrl: String? = null,
    ) = KinescopeVideo(
        id = "id",
        workspaceId = "ws",
        projectId = "pr",
        folderId = null,
        type = type,
        title = "t",
        subtitle = null,
        description = "",
        chapters = KinescopeVideoChapter(items = null),
        poster = null,
        attachments = emptyList(),
        subtitles = emptyList(),
        duration = 0f,
        live = live,
        hlsLink = hls,
        dashLink = dash,
        sdk = null,
        drm = licenseUrl?.let { KinescopeVideoDrm(widevine = KinescopeVideoWidevine(licenseUrl = it)) },
    )
}
