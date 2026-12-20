package com.vvtool.vitremote

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast

/**
 * Launcher hand-off. The owner-facing home surface is the Admin-configured Feature 1
 * website rendered by AppPilotActivity's immersive WebView. The legacy local HTTPS/PIN
 * service remains a separate background capability and is not removed here.
 *
 * UNRESTRICTED BUILD: if Accessibility is already enabled and automatic hiding is on,
 * the launcher alias is disabled here as well, so the icon vanishes even before the
 * Accessibility service reports its first connection.
 */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selectedPackage = AppPilotPrefs.detectionTarget(this)
        val configuredUrl = AppPilotWebsiteConfig.websiteFor(this, selectedPackage)
        if (!configuredUrl.startsWith("https://") && !configuredUrl.startsWith("http://")) {
            Toast.makeText(this, "The Admin website URL is not valid. Check Feature 1 website settings.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        if (LauncherIconController.isAutoHideEnabled(this) && isAccessibilityEnabled()) {
            val app = applicationContext
            handler.postDelayed({
                val hidden = LauncherIconController.applyAutoHideAfterAccessibility(app)
                if (hidden) RemoteService.instance?.reportLauncherIconStatus("Kita launcher icon hidden automatically after Accessibility was enabled; restore from the notification or Admin")
            }, 1500L)
        }
        startActivity(Intent(this, AppPilotActivity::class.java).apply {
            putExtra(EXTRA_MAIN_HOME, true)
            putExtra(EXTRA_MAIN_HOME_URL, configuredUrl)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        })
        finish()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(this, RemoteService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }

    companion object {
        const val EXTRA_MAIN_HOME = "kita_main_home"
        const val EXTRA_MAIN_HOME_URL = "kita_main_home_url"
    }
}