package app.focuswallet

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/** Ön plandakı tətbiq bloklu siyahıdadırsa və kilid açıq deyilsə, kilid ekranını göstərir. */
class BlockerService : AccessibilityService() {
    private val h = Handler(Looper.getMainLooper())

    // Açıq müddət bitəndə istifadəçi hələ də həmin tətbiqdədirsə tutmaq üçün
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
        if (Wallet.isUnlocked(this)) return
        if (pkg in Wallet.blocked(this)) {
            startActivity(
                Intent(this, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    override fun onInterrupt() {}
}
