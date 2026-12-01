package com.yensobased.lobbyloop

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Taps and swipes on the screen. Android only allows this through an accessibility
 * service, which the user turns on once in Settings > Accessibility.
 */
class TapService : AccessibilityService() {

    companion object {
        const val FORTNITE = "com.epicgames.fortnite"

        @Volatile var instance: TapService? = null
            private set

        /** Package of the app in front (from window changes). */
        @Volatile var frontPackage: String = ""
            private set

        fun isOn(ctx: Context): Boolean {
            if (instance != null) return true
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.contains(ctx.packageName + "/")
        }
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = e.packageName?.toString() ?: return
            // keyboards and the system bar also send these; only count real apps
            if (pkg != "com.android.systemui" && !pkg.contains("inputmethod") && !pkg.contains("keyboard"))
                frontPackage = pkg
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun tap(x: Float, y: Float, holdMs: Long = 140) {
        // a 1-pixel move makes some games count it as a real finger press
        val path = Path().apply { moveTo(x, y); lineTo(x + 1f, y + 1f) }
        val ok = dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, holdMs)).build(),
            object : GestureResultCallback() {
                override fun onCancelled(g: GestureDescription?) {
                    LoopService.addLog("Tap at ${x.toInt()},${y.toInt()} was cancelled by Android")
                }
            }, null)
        if (!ok) LoopService.addLog("Android refused the tap (is Lobby Loop taps still on?)")
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build(), null, null)
    }

    /** Opens Fortnite. Allowed from the background because the system runs this service. */
    fun openFortnite(): Boolean {
        val i = packageManager.getLaunchIntentForPackage(FORTNITE) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try { startActivity(i); true } catch (_: Exception) { false }
    }
}
