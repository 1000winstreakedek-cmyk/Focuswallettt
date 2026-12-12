package app.focuswallet

import android.content.Context
import java.time.LocalDate

data class Tx(val time: Long, val delta: Int, val label: String)

/** Kredi cüzdanı, gündəlik limit, tarixçə və blok siyahısı. */
object Wallet {
    private fun p(c: Context) = c.getSharedPreferences("wallet", Context.MODE_PRIVATE)

    fun balance(c: Context) = p(c).getInt("credits", 0)
    fun add(c: Context, n: Int) = p(c).edit().putInt("credits", balance(c) + n).apply()

    fun unlockUntil(c: Context) = p(c).getLong("unlock_until", 0L)
    fun isUnlocked(c: Context) = System.currentTimeMillis() < unlockUntil(c)

    // ---- gündəlik limit (dəqiqə) ----
    fun dailyLimit(c: Context) = p(c).getInt("limit", 90)
    fun setDailyLimit(c: Context, m: Int) = p(c).edit().putInt("limit", m).apply()

    fun spentToday(c: Context): Int {
        val d = LocalDate.now().toString()
        return if (p(c).getString("spent_day", "") == d) p(c).getInt("spent", 0) else 0
    }

    private fun addSpent(c: Context, delta: Int) {
        val v = (spentToday(c) + delta).coerceAtLeast(0)
        p(c).edit().putString("spent_day", LocalDate.now().toString()).putInt("spent", v).apply()
    }

    /** 1 dəqiqə = 1 kredi. Uğurlu olarsa null, olmazsa xəta mətni qaytarır. */
    fun spend(c: Context, minutes: Int): String? {
        if (minutes <= 0) return "Müddət seç"
        if (balance(c) < minutes) return "Kredit çatmır"
        if (spentToday(c) + minutes > dailyLimit(c)) return "Gündəlik limit dolub"
        val base = maxOf(System.currentTimeMillis(), unlockUntil(c))
        p(c).edit()
            .putInt("credits", balance(c) - minutes)
            .putLong("unlock_until", base + minutes * 60_000L)
            .apply()
        addSpent(c, minutes)
        log(c, -minutes, "$minutes dəq açıldı")
        return null
    }

    /** Erkən kilidləmə: istifadə olunmayan dəqiqələr krediti geri qayıdır. */
    fun relock(c: Context) {
        val left = ((unlockUntil(c) - System.currentTimeMillis()) / 60_000L).toInt()
        if (left > 0) {
            add(c, left)
            addSpent(c, -left)
            log(c, left, "Erkən kilid: geri qaytarıldı")
        }
        p(c).edit().putLong("unlock_until", 0L).apply()
    }

    // ---- fokus seansı ----
    fun startSession(c: Context) =
        p(c).edit().putLong("s_start", System.currentTimeMillis()).putInt("s_bal", balance(c)).apply()
    fun sessionStart(c: Context) = p(c).getLong("s_start", 0L)
    fun sessionBal(c: Context) = p(c).getInt("s_bal", 0)

    // ---- tarixçə ----
    fun log(c: Context, delta: Int, label: String) {
        val old = p(c).getString("txs", "") ?: ""
        val line = "${System.currentTimeMillis()}|$delta|${label.replace("|", " ")}"
        val lines = (listOf(line) + old.split("\n").filter { it.isNotBlank() }).take(60)
        p(c).edit().putString("txs", lines.joinToString("\n")).apply()
    }

    fun txs(c: Context): List<Tx> =
        (p(c).getString("txs", "") ?: "").split("\n").mapNotNull { l ->
            val s = l.split("|")
            if (s.size < 3) null else Tx(s[0].toLongOrNull() ?: 0L, s[1].toIntOrNull() ?: 0, s[2])
        }

    // ---- blok siyahısı ----
    fun blocked(c: Context): Set<String> = p(c).getStringSet("blocked", emptySet()) ?: emptySet()
    fun setBlocked(c: Context, s: Set<String>) = p(c).edit().putStringSet("blocked", HashSet(s)).apply()
}
