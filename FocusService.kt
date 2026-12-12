package app.focuswallet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import kotlin.math.sqrt

/** UI-nin oxuduğu canlı vəziyyət. Vaxtlar SystemClock.elapsedRealtime() ilədir. */
object FocusState {
    const val IDLE = 0   // telefon yerindədir
    const val WARN = 1   // əldə qaldırılıb: 5 san titrəyir, "burax" animasiyası
    const val LOST = 2   // 5 san-də buraxılmadı: bu dəqiqə itdi
    @Volatile var phase = IDLE
    @Volatile var warnEnd = 0L
    @Volatile var minuteStart = 0L
    @Volatile var minuteLost = false
    @Volatile var lockShownAt = 0L      // kilid ekranı axırıncı dəfə nə vaxt göstərilib
    @Volatile var lockVisible = false   // kilid ekranı indi açıqdır
}

// ---- Həssaslıq ayarları (lazım olsa bunları dəyiş) ----
private const val MOVE_T = 0.35f    // bundan çox titrəmə = telefon əldədir
private const val STILL_T = 0.12f   // bundan az = telefon yerindədir
private const val VERIFY_T = 0.18f  // titrəmə bitəndən sonra orta hərəkət bundan azdırsa, buraxılıb sayılır
private const val WARN_MS = 5000L

/** Fokus seansı: telefon yerində dayanırsa 5 dəqiqə = 1 kredi. */
class FocusService : Service(), SensorEventListener {
    companion object {
        @Volatile var running = false
    }

    private val h = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private var vib: Vibrator? = null
    private var goal = 0
    private var minutesElapsed = 0

    private val last = FloatArray(3)
    private var hasLast = false
    private var jitter = 0f
    private var movingSince = 0L
    private var stillSince = 0L
    private var verifying = false
    private var vSum = 0f
    private var vN = 0

    // Hər dəqiqənin sonunda: itməyibsə fokus dəqiqəsi sayılır
    private val minuteTick = object : Runnable {
        override fun run() {
            minutesElapsed++
            if (!FocusState.minuteLost) Wallet.addFocusMinute(this@FocusService)
            // hələ də əldədirsə yeni dəqiqə də itmiş sayılır
            FocusState.minuteLost = FocusState.phase == FocusState.LOST
            FocusState.minuteStart = SystemClock.elapsedRealtime()
            FocusWidget.refresh(this@FocusService)
            if (goal > 0 && minutesElapsed >= goal) {
                complete()
                return
            }
            h.postDelayed(this, 60_000)
        }
    }

    private fun complete() {
        val bonus = Wallet.pomodoroBonus(goal)
        Wallet.addBonus(this, bonus)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("done", "Bitdi", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val n = Notification.Builder(this, "done")
            .setContentTitle("Pomodoro bitdi!")
            .setContentText("+$bonus bonus kredit. İndi fasilə verə bilərsən.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setAutoCancel(true)
            .build()
        nm.notify(2, n)
        stopSelf()
    }

    private val endWarn = Runnable {
        vib?.cancel()
        h.postDelayed(beginVerify, 300) // titrəmənin əks-sədası keçsin
    }

    private val beginVerify = Runnable {
        vSum = 0f; vN = 0; jitter = 0f; hasLast = false
        verifying = true
        h.postDelayed(finishVerify, 1500)
    }

    private val finishVerify = Runnable {
        verifying = false
        val avg = if (vN > 0) vSum / vN else 0f
        if (avg > VERIFY_T) {
            FocusState.minuteLost = true
            FocusState.phase = FocusState.LOST
            stillSince = 0L
        } else {
            FocusState.phase = FocusState.IDLE
            movingSince = 0L
        }
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        else getSystemService(Vibrator::class.java)

    private fun startWarn() {
        FocusState.warnEnd = SystemClock.elapsedRealtime() + WARN_MS
        FocusState.phase = FocusState.WARN
        verifying = false
        vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 250), 0))
        h.postDelayed(endWarn, WARN_MS)
    }

    /** Kilid ekranı açılanda xəbərdarlığı (titrəmə + animasiya) ləğv edir. */
    private fun cancelWarn() {
        h.removeCallbacks(endWarn)
        h.removeCallbacks(beginVerify)
        h.removeCallbacks(finishVerify)
        vib?.cancel()
        verifying = false
        FocusState.phase = FocusState.IDLE
        movingSince = 0L
        jitter = 0f
        hasLast = false
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("focus", "Fokus", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "focus")
            .setContentTitle("Fokus seansı davam edir")
            .setContentText("Telefonu yerində saxla: 5 dəqiqə = 1 kredi")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)

        if (!running) {
            FocusState.phase = FocusState.IDLE
            FocusState.minuteLost = false
            FocusState.minuteStart = SystemClock.elapsedRealtime()
            goal = Wallet.goal(this)
            minutesElapsed = 0
            running = true

            // Ekran sönəndə CPU yatmasın (əks halda taymer və sensor dayanırdı)
            wake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "focuswallet:focus")
                .apply { acquire(4 * 60 * 60 * 1000L) }

            vib = vibrator()
            val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            h.postDelayed(minuteTick, 60_000)
            FocusWidget.refresh(this)
        }
        return START_STICKY
    }

    override fun onSensorChanged(e: SensorEvent) {
        val x = e.values[0]
        val y = e.values[1]
        val z = e.values[2]
        if (!hasLast) {
            last[0] = x; last[1] = y; last[2] = z
            hasLast = true
            return
        }
        val dx = x - last[0]
        val dy = y - last[1]
        val dz = z - last[2]
        last[0] = x; last[1] = y; last[2] = z
        val d = sqrt(dx * dx + dy * dy + dz * dz)

        // Bloklu tətbiq kilidi açıqdırsa titrəmə/animasiya olmasın
        val lockActive = FocusState.lockVisible ||
            SystemClock.elapsedRealtime() - FocusState.lockShownAt < 8000
        if (lockActive) {
            if (FocusState.phase == FocusState.WARN) cancelWarn()
            if (FocusState.phase != FocusState.LOST) {
                movingSince = 0L
                jitter = 0f
                return
            }
        }

        // Telefon titrəyərkən öz titrəməsini hərəkət saymasın
        if (FocusState.phase == FocusState.WARN && !verifying) return

        jitter = jitter * 0.8f + d * 0.2f
        val now = SystemClock.elapsedRealtime()
        when (FocusState.phase) {
            FocusState.IDLE -> {
                if (jitter > MOVE_T) {
                    if (movingSince == 0L) movingSince = now
                    if (now - movingSince >= 400) startWarn()
                } else movingSince = 0L
            }
            FocusState.WARN -> { vSum += jitter; vN++ }
            FocusState.LOST -> {
                if (jitter < STILL_T) {
                    if (stillSince == 0L) stillSince = now
                    if (now - stillSince >= 1500) {
                        FocusState.phase = FocusState.IDLE
                        stillSince = 0L
                        movingSince = 0L
                    }
                } else stillSince = 0L
            }
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    override fun onDestroy() {
        running = false
        h.removeCallbacksAndMessages(null)
        vib?.cancel()
        (getSystemService(Context.SENSOR_SERVICE) as SensorManager).unregisterListener(this)
        wake?.takeIf { it.isHeld }?.release()
        FocusState.phase = FocusState.IDLE
        FocusState.minuteLost = false

        val earned = Wallet.sessionEarned(this)
        if (earned > 0) {
            Wallet.log(this, earned, if (goal > 0) "Pomodoro $goal dəq" else "Fokus seansı")
        }
        FocusWidget.refresh(this)
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
