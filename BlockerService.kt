package app.focuswallet

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/** Yalnız fokus davam edərkən: bloklu tətbiq açılsa kilid ekranı göstərir. */
class BlockerService : AccessibilityService() {
    private val h = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            enforce(rootInActiveWindow?.packageName?.toString())
            h.postDelayed(this, 3000)
        }
    }

    override fun onServiceConnected() { h.post(tick) }

    override fun onDestroy() {
        h.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            enforce(e.packageName?.toString())
        }
    }

    private fun enforce(pkg: String?) {
        if (pkg == null || pkg == packageName) return
        if (!FocusService.running) return            // fokus yoxdursa heç nə bloklanmır
        if (pkg in Wallet.blocked(this)) {
            FocusState.lockShownAt = SystemClock.elapsedRealtime()
            startActivity(
                Intent(this, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    override fun onInterrupt() {}
}
