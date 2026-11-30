package io.kinescope.demo

import android.content.Context

/**
 * Demo app settings and sample content IDs.
 *
 * The Kinescope API token is not stored in the code: enter it on the main screen
 * (button "Enter API key"). It is saved on the device only. Replace video IDs with
 * your own if needed.
 */
object KinescopeDemoConfig {

    private const val PREFS_NAME = "kinescope_demo"
    private const val PREF_TOKEN = "api_token"

    /**
     * Kinescope API token (Dashboard API: playlist, custom player templates, Shorts,
     * offline downloads). Empty until the user enters it on the main screen.
     */
    @Volatile
    var apiKey: String = ""
        private set

    val hasApiKey: Boolean get() = apiKey.isNotBlank()

    /** Reads the saved token. Called once from `Application.onCreate`. */
    fun loadApiKey(context: Context) {
        apiKey = prefs(context).getString(PREF_TOKEN, null).orEmpty()
    }

    /** Saves the token entered by the user (blank value clears it). */
    fun saveApiKey(context: Context, value: String) {
        apiKey = value.trim()
        prefs(context).edit().putString(PREF_TOKEN, apiKey).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Shorts feed filter — Dashboard `project_id`. Null = no filter (do not use ""). */
    val PROJECT_ID: String? = null

    /** Shorts feed filter — Dashboard `folder_id`. Null = any folder (do not use ""). */
    val FOLDER_ID: String? = null

    /** Max videos to load into the Shorts feed (`per_page` for Dashboard catalog). */
    const val SHORTS_FEED_LIMIT = 100

    /** Default VOD — Custom UI, Custom Player, Compose player screens. */
    const val DEFAULT_VIDEO_ID = "b138bf19-72fc-474b-901b-00f323899598"

    /** Widevine-protected VOD — DRM viewing screen. */
    const val DRM_VIDEO_ID = "eNWM8F6wbVTVa8fBeR66y6"

    /** Video with subtitles — Subtitles test screen. */
    const val SUBTITLES_VIDEO_ID = "4CCHqgs4MkL33akyL7jJtS"

    /** Video with chapters — Chapters test screen. */
    const val CHAPTERS_VIDEO_ID = "mMLazQrkPgThuhB7kkzQ69"

    /** Default live stream ID when the Live test input is empty. */
    const val DEFAULT_LIVE_ID = "aLJgR9TJfe2EUBejpH5Fuo"
}
