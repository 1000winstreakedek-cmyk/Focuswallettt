package app.focuswallet

import android.content.Context
import java.time.LocalDate

data class Tx(val time: Long, val delta: Int, val label: String)

/** Kredi, fokus statistikası, streak, kartlar və blok siyahısı. */
object Wallet {
    const val MIN_PER_CREDIT = 5      // 5 dəq fokus = 1 kredi
    const val STREAK_MIN = 5          // gündə ən azı bu qədər dəq fokus = seriya günü

    private fun p(c: Context) = c.getSharedPreferences("wallet", Context.MODE_PRIVATE)

    fun balance(c: Context) = p(c).getInt("credits", 0)
    fun pending(c: Context) = p(c).getInt("pending", 0)

    // ---- fokus seansı ----
    fun startSession(c: Context) =
        p(c).edit().putLong("s_start", System.currentTimeMillis()).putInt("s_earned", 0).apply()
    fun sessionStart(c: Context) = p(c).getLong("s_start", 0L)
    fun sessionEarned(c: Context) = p(c).getInt("s_earned", 0)

    /** Düzgün keçmiş 1 fokus dəqiqəsi. 5 dəqiqə yığılanda 1 kredi verir. */
    fun addFocusMinute(c: Context): Boolean {
        val key = "d_" + LocalDate.now()
        var pend = pending(c) + 1
        var gained = 0
        if (pend >= MIN_PER_CREDIT) {
            pend -= MIN_PER_CREDIT
            gained = 1
        }
        p(c).edit()
            .putInt(key, p(c).getInt(key, 0) + 1)
            .putInt("pending", pend)
            .putInt("credits", balance(c) + gained)
            .putInt("s_earned", sessionEarned(c) + gained)
            .apply()
        return gained > 0
    }

    fun addBonus(c: Context, n: Int) {
        p(c).edit()
            .putInt("credits", balance(c) + n)
            .putInt("s_earned", sessionEarned(c) + n)
            .apply()
    }

    // ---- Pomodoro ----
    fun goal(c: Context) = p(c).getInt("goal", 0)          // 0 = sərbəst
    fun setGoal(c: Context, m: Int) = p(c).edit().putInt("goal", m).apply()
    fun pomodoroBonus(goalMin: Int) = maxOf(1, goalMin / 10)

    // ---- statistika və streak ----
    fun minutesOn(c: Context, d: LocalDate) = p(c).getInt("d_$d", 0)

    fun streak(c: Context): Int {
        var d = LocalDate.now()
        if (minutesOn(c, d) < STREAK_MIN) d = d.minusDays(1)
        var n = 0
        while (minutesOn(c, d) >= STREAK_MIN && n < 3650) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    fun week(c: Context): List<Pair<LocalDate, Int>> =
        (6 downTo 0).map {
            val d = LocalDate.now().minusDays(it.toLong())
            d to minutesOn(c, d)
        }

    // ---- kartlar ----
    fun ownedCards(c: Context): Set<String> =
        HashSet(p(c).getStringSet("cards", setOf("silver")) ?: setOf("silver"))
    fun selectedCard(c: Context): String = p(c).getString("card", "silver") ?: "silver"
    fun selectCard(c: Context, id: String) {
        if (id in ownedCards(c)) p(c).edit().putString("card", id).apply()
    }

    /** Uğurlu olarsa null, olmazsa xəta mətni. */
    fun buyCard(c: Context, id: String, name: String, price: Int): String? {
        if (id in ownedCards(c)) return null
        if (balance(c) < price) return "Kredit çatmır"
        p(c).edit()
            .putInt("credits", balance(c) - price)
            .putStringSet("cards", HashSet(ownedCards(c) + id))
            .putString("card", id)
            .apply()
        log(c, -price, "$name kartı alındı")
        return null
    }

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
