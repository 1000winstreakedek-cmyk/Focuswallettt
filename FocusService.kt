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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import kotlin.math.abs
import kotlin.math.sqrt

/** Fokus seansı: telefon yerində dayanırsa hər dəqiqə 1 kredi verir. */
class FocusService : Service(), SensorEventListener {
    companion object {
        @Volatile var running = false
    }

    private val h = Handler(Looper.getMainLooper())
    private var moved = false

    private val tick = object : Runnable {
        override fun run() {
            if (!moved) Wallet.add(this@FocusService, 1)
            moved = false
            h.postDelayed(this, 60_000)
        }
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("focus", "Fokus", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "focus")
            .setContentTitle("Fokus seansı davam edir")
            .setContentText("Telefonu yerində saxla: hər dəqiqə 1 kredi")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)

        if (!running) {
            running = true
            val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
            h.postDelayed(tick, 60_000)
        }
        return START_STICKY
    }

    override fun onSensorChanged(e: SensorEvent) {
        val v = e.values
        val g = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        if (abs(g - SensorManager.GRAVITY_EARTH) > 1.5f) moved = true
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    override fun onDestroy() {
        running = false
        h.removeCallbacks(tick)
        (getSystemService(Context.SENSOR_SERVICE) as SensorManager).unregisterListener(this)
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
