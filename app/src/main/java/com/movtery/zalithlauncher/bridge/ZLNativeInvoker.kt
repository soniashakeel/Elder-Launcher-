package com.movtery.zalithlauncher.bridge

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.annotation.Keep
import androidx.core.net.toUri
import java.lang.ref.WeakReference

@Keep
object ZLNativeInvoker {
    private var activityRef: WeakReference<Activity>? = null
    private var exitListener: ((Int, Boolean) -> Unit)? = null

    fun attachActivity(activity: Activity, onExit: ((Int, Boolean) -> Unit)? = null) {
        activityRef = WeakReference(activity)
        exitListener = onExit
    }

    fun detachActivity(activity: Activity) {
        if (activityRef?.get() === activity) {
            activityRef = null
        }
    }

    @Keep
    @JvmStatic
    fun openLink(link: String) {
        val activity = activityRef?.get() ?: return
        activity.runOnUiThread {
            if (!link.startsWith("http://") && !link.startsWith("https://")) return@runOnUiThread
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    @Keep
    @JvmStatic
    fun querySystemClipboard() {
        val activity = activityRef?.get() ?: return
        activity.runOnUiThread {
            val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
            if (ZLBridge.isLoaded()) {
                ZLBridge.clipboardReceived(text, if (text != null) "plain" else null)
            }
        }
    }

    @Keep
    @JvmStatic
    fun putClipboardData(data: String, mimeType: String) {
        val activity = activityRef?.get() ?: return
        activity.runOnUiThread {
            val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@runOnUiThread
            val clip = when (mimeType) {
                "text/plain" -> ClipData.newPlainText("elder_launcher", data)
                "text/html" -> ClipData.newHtmlText("elder_launcher", data, data)
                else -> null
            }
            clip?.let { clipboard.setPrimaryClip(it) }
        }
    }

    @Keep
    @JvmStatic
    fun jvmExit(exitCode: Int, isSignal: Boolean) {
        exitListener?.invoke(exitCode, isSignal)
    }
}
