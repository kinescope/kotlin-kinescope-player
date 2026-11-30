package io.kinescope.demo

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import io.kinescope.demo.chapters.ChaptersActivity
import io.kinescope.demo.customplayer.CustomPlayerActivity
import io.kinescope.demo.drm.DrmViewingActivity
import io.kinescope.demo.live.LiveActivity
import io.kinescope.demo.offlinedrm.OfflineDrmDemoActivity
import io.kinescope.demo.playlist.PlaylistActivity
import io.kinescope.demo.shorts.ShortsActivity
import io.kinescope.demo.subtitles.SubtitlesActivity
import io.kinescope.sdk.BuildConfig as SdkBuildConfig

class MainActivity : AppCompatActivity() {

    /** One demo screen in the main menu. */
    private class MenuItem(
        @StringRes val title: Int,
        @StringRes val subtitle: Int,
        val screen: Class<*>,
        val needsApiKey: Boolean = false,
    )

    private class MenuSection(@StringRes val title: Int, val items: List<MenuItem>)

    private val sections = listOf(
        MenuSection(
            R.string.main_menu_section_playback,
            listOf(
                MenuItem(R.string.main_menu_playlist, R.string.main_menu_playlist_desc, PlaylistActivity::class.java, needsApiKey = true),
                MenuItem(R.string.main_menu_shorts, R.string.main_menu_shorts_desc, ShortsActivity::class.java, needsApiKey = true),
                MenuItem(R.string.main_menu_live, R.string.main_menu_live_desc, LiveActivity::class.java),
            ),
        ),
        MenuSection(
            R.string.main_menu_section_features,
            listOf(
                MenuItem(R.string.main_menu_subtitles, R.string.main_menu_subtitles_desc, SubtitlesActivity::class.java),
                MenuItem(R.string.main_menu_chapters, R.string.main_menu_chapters_desc, ChaptersActivity::class.java),
                MenuItem(R.string.custom_player_title, R.string.main_menu_custom_player_desc, CustomPlayerActivity::class.java, needsApiKey = true),
            ),
        ),
        MenuSection(
            R.string.main_menu_section_protected,
            listOf(
                MenuItem(R.string.main_menu_drm, R.string.main_menu_drm_desc, DrmViewingActivity::class.java),
                MenuItem(R.string.main_menu_saved, R.string.main_menu_saved_desc, OfflineDrmDemoActivity::class.java),
            ),
        ),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        findViewById<MaterialButton>(R.id.btn_api_key).setOnClickListener { showApiKeyDialog() }
        findViewById<TextView>(R.id.tv_sdk_version).text =
            getString(R.string.main_menu_sdk_version, SdkBuildConfig.VERSION_NAME)
        buildMenu()
        updateApiKeyStatus()
    }

    private fun buildMenu() {
        val container = findViewById<LinearLayout>(R.id.main_menu_container)
        val inflater = LayoutInflater.from(this)
        sections.forEach { section ->
            val header = inflater.inflate(R.layout.item_main_menu_section, container, false) as TextView
            header.setText(section.title)
            container.addView(header)
            section.items.forEach { item ->
                val row = inflater.inflate(R.layout.item_main_menu, container, false)
                row.findViewById<TextView>(R.id.tv_menu_title).setText(item.title)
                row.findViewById<TextView>(R.id.tv_menu_subtitle).setText(item.subtitle)
                row.findViewById<TextView>(R.id.tv_menu_badge).isVisible = item.needsApiKey
                row.setOnClickListener { open(item) }
                container.addView(row)
            }
        }
    }

    /** Screens that call the Kinescope API need a token; ask for it first. */
    private fun open(item: MenuItem) {
        val intent = Intent(this, item.screen)
        if (!item.needsApiKey || KinescopeDemoConfig.hasApiKey) {
            startActivity(intent)
        } else {
            showApiKeyDialog { startActivity(intent) }
        }
    }

    private fun showApiKeyDialog(onSaved: (() -> Unit)? = null) {
        val input = EditText(this).apply {
            hint = getString(R.string.api_key_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            isSingleLine = true
            setText(KinescopeDemoConfig.apiKey)
            setSelection(text.length)
        }
        val padding = (20 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(this).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.api_key_title)
            .setMessage(R.string.api_key_message)
            .setView(container)
            .setPositiveButton(R.string.api_key_save) { _, _ ->
                KinescopeDemoConfig.saveApiKey(this, input.text.toString())
                updateApiKeyStatus()
                if (KinescopeDemoConfig.hasApiKey) {
                    onSaved?.invoke()
                } else {
                    Toast.makeText(this, R.string.api_key_required, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateApiKeyStatus() {
        val key = KinescopeDemoConfig.apiKey
        val status = findViewById<TextView>(R.id.tv_api_key_status)
        val hint = findViewById<TextView>(R.id.tv_api_key_hint)
        val button = findViewById<MaterialButton>(R.id.btn_api_key)
        if (KinescopeDemoConfig.hasApiKey) {
            status.text = getString(R.string.main_menu_api_key_set, key.takeLast(4))
            hint.setText(R.string.main_menu_api_key_set_hint)
            button.setText(R.string.main_menu_api_key_change)
        } else {
            status.setText(R.string.main_menu_api_key_empty)
            hint.setText(R.string.main_menu_api_key_empty_hint)
            button.setText(R.string.main_menu_api_key_enter)
        }
    }
}
