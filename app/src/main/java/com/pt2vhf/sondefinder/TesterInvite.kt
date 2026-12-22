package com.pt2vhf.sondefinder

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri

/**
 * Site APK only: invites the user to join the Google Play test (sign up on the site, uninstall the
 * APK, install from the store). Shown again every 3 days until "Don't show again" or "Join".
 */
object TesterInvite {
    private const val EVERY_MS = 3 * 86_400_000L

    fun maybeShow(a: Activity) {
        if (!BuildConfig.OTA) return
        val p = a.getSharedPreferences("cfg", Activity.MODE_PRIVATE)
        if (p.getBoolean("inviteDone", false)) return
        val now = System.currentTimeMillis()
        if (now - p.getLong("inviteAt", 0L) < EVERY_MS) return
        p.edit().putLong("inviteAt", now).apply()
        AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(R.string.invite_title)
            .setMessage(R.string.invite_msg)
            .setPositiveButton(R.string.invite_join) { _, _ ->
                p.edit().putBoolean("inviteDone", true).apply()
                try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.pt2vhf.com/sonde"))) } catch (_: Exception) {}
            }
            .setNeutralButton(R.string.invite_never) { _, _ -> p.edit().putBoolean("inviteDone", true).apply() }
            .setNegativeButton(R.string.upd_play_later, null)
            .show()
    }
}
