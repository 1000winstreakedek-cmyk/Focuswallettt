package app.focuswallet

import android.content.Context

/** Kredi cüzdanı + blok siyahısı. SharedPreferences ilə lokal saxlanır. */
object Wallet {
    private fun p(c: Context) = c.getSharedPreferences("wallet", Context.MODE_PRIVATE)

    fun balance(c: Context) = p(c).getInt("credits", 0)
    fun add(c: Context, n: Int) = p(c).edit().putInt("credits", balance(c) + n).apply()

    fun unlockUntil(c: Context) = p(c).getLong("unlock_until", 0L)
    fun isUnlocked(c: Context) = System.currentTimeMillis() < unlockUntil(c)

    /** 1 dəqiqə = 1 kredi. Uğurlu olarsa true qaytarır. */
    fun spend(c: Context, minutes: Int): Boolean {
        if (balance(c) < minutes) return false
        val base = maxOf(System.currentTimeMillis(), unlockUntil(c))
        p(c).edit()
            .putInt("credits", balance(c) - minutes)
            .putLong("unlock_until", base + minutes * 60_000L)
            .apply()
        return true
    }

    /** Erkən kilidləmə: istifadə olunmayan dəqiqələr krediti geri qayıdır. */
    fun relock(c: Context) {
        val left = ((unlockUntil(c) - System.currentTimeMillis()) / 60_000L).toInt()
        if (left > 0) add(c, left)
        p(c).edit().putLong("unlock_until", 0L).apply()
    }

    fun blocked(c: Context): Set<String> = p(c).getStringSet("blocked", emptySet()) ?: emptySet()
    fun setBlocked(c: Context, s: Set<String>) = p(c).edit().putStringSet("blocked", HashSet(s)).apply()
}
