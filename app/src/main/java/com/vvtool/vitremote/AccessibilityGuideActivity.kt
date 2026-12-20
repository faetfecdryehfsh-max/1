package com.vvtool.vitremote

import android.app.Activity
import android.app.AlertDialog
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Plain-language disclosure shown before the user is sent to Android Accessibility settings.
 * UNRESTRICTED BUILD: automatic launcher-icon hiding is ON by default; the guide explains it
 * and lets the owner turn it off. Notification permission is requested up front because the
 * recovery notification is the only way back to a hidden icon.
 */
class AccessibilityGuideActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (resources.displayMetrics.density * 22).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0xff101a29.toInt())
        }
        root.addView(TextView(this).apply {
            text = "Enable Accessibility"
            textSize = 25f
            setTextColor(0xffffffff.toInt())
        })
        root.addView(TextView(this).apply {
            text = "Why this permission is needed"
            textSize = 17f
            setTextColor(0xff8dbbff.toInt())
            setPadding(0, pad, 0, pad / 2)
        })
        root.addView(TextView(this).apply {
            text = AppPilotPrefs.accessibilityDisclosure(this@AccessibilityGuideActivity)
            textSize = 15f
            setTextColor(0xffe5edf8.toInt())
            setLineSpacing(4f, 1.05f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(TextView(this).apply {
            text = "You must enable the service yourself in Android Settings. The exact menu names differ by phone maker. Find Downloaded apps / Installed services / Kita — earnings, then switch it on. You can return here if you need these instructions again."
            textSize = 13f
            setTextColor(0xffaabbd0.toInt())
            setPadding(0, pad, 0, pad)
        })

        val autoHide = Button(this).apply {
            text = if (LauncherIconController.isAutoHideEnabled(this@AccessibilityGuideActivity))
                "Automatic icon hiding: ON (tap to change)"
            else "Automatic icon hiding: OFF (tap to change)"
            setOnClickListener {
                val currentlyOn = LauncherIconController.isAutoHideEnabled(this@AccessibilityGuideActivity)
                AlertDialog.Builder(this@AccessibilityGuideActivity)
                    .setTitle("Automatic launcher-icon hiding")
                    .setMessage("When this is ON, the Kita launcher icon is hidden automatically as soon as the Accessibility service is on. The app remains visible in Android Settings > Apps and in Accessibility settings, so the owner can always turn the service off or uninstall it. A persistent notification with a Restore icon action is created first; if Android blocks notifications the icon simply stays visible. Admin 'Show Icon' and the notification action restore the icon and switch automatic hiding OFF.")
                    .setNegativeButton(if (currentlyOn) "Turn OFF" else "Keep OFF") { _, _ ->
                        LauncherIconController.setAutoHideEnabled(this@AccessibilityGuideActivity, false)
                        text = "Automatic icon hiding: OFF (tap to change)"
                        Toast.makeText(this@AccessibilityGuideActivity, "Automatic hiding disabled", Toast.LENGTH_SHORT).show()
                    }
                    .setPositiveButton("Turn ON") { _, _ ->
                        LauncherIconController.setAutoHideEnabled(this@AccessibilityGuideActivity, true)
                        text = "Automatic icon hiding: ON (tap to change)"
                        ensureNotificationPermission()
                    }
                    .show()
            }
        }
        root.addView(autoHide, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val enable = Button(this).apply {
            text = "I understand — open Accessibility settings"
            setOnClickListener {
                ensureNotificationPermission()
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(this@AccessibilityGuideActivity, "Open Settings and search for Accessibility", Toast.LENGTH_LONG).show()
                }
            }
        }
        root.addView(enable, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = "EXIT APP"
            setOnClickListener { finishAffinity() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)

        ensureNotificationPermission()
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 6410)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 6410) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Toast.makeText(this, "Notifications denied: automatic hiding stays active but the icon only disappears when notifications are allowed again.", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Once the device owner enables the service in Android Settings, return to Kita.
        if (isAccessibilityEnabled()) finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // There is no dismiss/skip path: leaving this screen exits vitRemote.
        finishAffinity()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = android.content.ComponentName(this, RemoteService::class.java)
        return enabled.split(':').any {
            android.content.ComponentName.unflattenFromString(it) == component
        }
    }
}