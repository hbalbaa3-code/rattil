package dev.rattil.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * The two things the invitation offers (model/Invite.kt), both handed to the phone: nothing is
 * sent from Rattil itself, and it never learns whether the reader sent anything or wrote a word.
 */
object InviteActions {
    /** The bot's tour only: draw Settings as on a Play install (the debug build is the GitHub copy). */
    @Volatile
    var testPlayCopy: Boolean? = null

    private const val PACKAGE = "dev.rattil.app"
    private const val PLAY = "com.android.vending"

    /** Whether Google Play installed this copy: only there can the reader write a few words on it. */
    fun fromPlay(context: Context): Boolean = testPlayCopy ?: runCatching {
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
        installer == PLAY
    }.getOrDefault(false)

    /** The phone's share sheet with [message], written in the app's own language. */
    fun share(context: Context, message: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        runCatching { context.startActivity(Intent.createChooser(send, title)) }
    }

    /**
     * Rattil's page in Google Play, to write a few words there; in a browser where the Play app
     * is missing. Never Play's in-app review sheet: its rules do not allow asking for it from a
     * button, and the reader never sees stars from Rattil.
     */
    fun rate(context: Context) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PACKAGE"))
        try {
            context.startActivity(market)
        } catch (_: ActivityNotFoundException) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE")))
            }
        }
    }
}
