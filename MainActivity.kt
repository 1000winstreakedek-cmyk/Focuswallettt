package app.focuswallet

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

enum class Tab { Home, Focus, Cards, Stats, History, System }

class MainActivity : ComponentActivity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { App() } }
    }

    override fun onStop() {
        super.onStop()
        FocusWidget.refresh(this)
    }

    private fun loadApps(): List<Pair<String, String>> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    private fun a11yOn(): Boolean {
        val s = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return s.contains("$packageName/${BlockerService::class.java.name}")
    }

    private fun startFocus() {
        if (FocusService.running) return
        Wallet.startSession(this)
        ContextCompat.startForegroundService(this, Intent(this, FocusService::class.java))
    }

    private fun stopFocus(): Int {
        stopService(Intent(this, FocusService::class.java))
        return Wallet.sessionEarned(this)
    }

    @Composable
    private fun App() {
        val ctx = this
        var tab by remember { mutableStateOf(if (FocusService.running) Tab.Focus else Tab.Home) }
        var credits by remember { mutableIntStateOf(0) }
        var streak by remember { mutableIntStateOf(0) }
        var goal by remember { mutableIntStateOf(Wallet.goal(ctx)) }
        var focusing by remember { mutableStateOf(false) }
        var a11y by remember { mutableStateOf(false) }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var real by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
        val apps = remember { loadApps() }
        val notifPerm = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {}

        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            var prev = FocusService.running
            while (true) {
                now = System.currentTimeMillis()
                real = SystemClock.elapsedRealtime()
                credits = Wallet.balance(ctx)
                streak = Wallet.streak(ctx)
                val f = FocusService.running
                focusing = f
                a11y = a11yOn()
                // Pomodoro öz-özünə bitdisə, ana ekrana qayıt
                if (prev && !f && tab == Tab.Focus) {
                    val earned = Wallet.sessionEarned(ctx)
                    Toast.makeText(
                        ctx,
                        if (earned > 0) "Seans bitdi: +$earned kredit" else "Seans bitdi",
                        Toast.LENGTH_LONG
                    ).show()
                    tab = Tab.Home
                }
                prev = f
                delay(250)
            }
        }

        BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }

        when (tab) {
            Tab.Home -> HomeScreen(
                credits, streak, goal, a11y, focusing,
                onGoal = { goal = it; Wallet.setGoal(ctx, it) },
                onNav = { tab = it },
                onFocus = { startFocus(); tab = Tab.Focus },
                onA11y = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )
            Tab.Focus -> FocusScreen(
                credits, Wallet.sessionStart(ctx), now, real, focusing, goal,
                onStop = {
                    val earned = stopFocus()
                    Toast.makeText(
                        ctx,
                        if (earned > 0) "$earned kredit qazandın" else "Bu seansda kredit qazanılmadı",
                        Toast.LENGTH_SHORT
                    ).show()
                    tab = Tab.Home
                },
                onBack = { tab = Tab.Home }
            )
            Tab.Cards -> CardsScreen(credits, onBack = { tab = Tab.Home })
            Tab.Stats -> StatsScreen(onBack = { tab = Tab.Home })
            Tab.History -> HistoryScreen(onBack = { tab = Tab.Home })
            Tab.System -> SystemScreen(
                a11y, apps,
                onBack = { tab = Tab.Home },
                onA11y = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )
        }
    }
}

// ───────────────────────── Ana ekran ─────────────────────────

@Composable
fun HomeScreen(
    credits: Int, streak: Int, goal: Int, a11y: Boolean, focusing: Boolean,
    onGoal: (Int) -> Unit, onNav: (Tab) -> Unit, onFocus: () -> Unit, onA11y: () -> Unit
) {
    Page {
        Header("FocusWallet", left = "⚙", onLeft = { onNav(Tab.System) })
        Spacer(Modifier.height(12.dp))
        MetalCard(credits)
        Spacer(Modifier.height(14.dp))
        Text(
            "🔥 $streak gün seriya", Modifier.align(Alignment.CenterHorizontally),
            color = Color.White, fontSize = 14.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Action("≡", "Tarixçə") { onNav(Tab.History) }
            Action("▣", "Kartlar") { onNav(Tab.Cards) }
            Action("◔", "Statistika") { onNav(Tab.Stats) }
        }
        Spacer(Modifier.weight(1f))
        if (!focusing) {
            Text("Fokus rejimi", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Sərbəst", 25 to "25 dəq", 45 to "45 dəq", 60 to "60 dəq").forEach { (v, l) ->
                    val sel = goal == v
                    Box(
                        Modifier.weight(1f).clip(CircleShape)
                            .background(if (sel) Color.White else Color(0x22FFFFFF))
                            .clickable { onGoal(v) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(l, color = if (sel) Color.Black else Color.White, fontSize = 13.sp) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (goal > 0) "Pomodoro: bitəndə +${Wallet.pomodoroBonus(goal)} bonus kredit"
                else "5 dəq fokus = 1 kredit",
                Modifier.fillMaxWidth(), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
        }
        if (!a11y) {
            Pill("Accessibility icazəsi ver", filled = false, onClick = onA11y)
            Spacer(Modifier.height(10.dp))
        }
        Pill(if (focusing) "Fokusa qayıt" else "Fokusa başla", onClick = onFocus)
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── Fokus ─────────────────────────

@Composable
fun FocusScreen(
    credits: Int, startedAt: Long, now: Long, real: Long, running: Boolean, goal: Int,
    onStop: () -> Unit, onBack: () -> Unit
) {
    val ctx = LocalContext.current
    // Fokus ekranı açıq olanda ekran sönməsin ki, animasiya görünsün
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val phase = FocusState.phase
    val lost = FocusState.minuteLost
    val warnSec = ceil((FocusState.warnEnd - real).coerceAtLeast(0L) / 1000.0).toInt().coerceAtLeast(1)
    val frac = if (running) ((real - FocusState.minuteStart).coerceAtLeast(0L) % 60_000L) / 60_000f else 0f
    val sec = if (running && startedAt > 0) ((now - startedAt) / 1000).coerceAtLeast(0) else 0L
    val shown = if (goal > 0) (goal * 60L - sec).coerceAtLeast(0L) else sec
    val alert = running && phase != FocusState.IDLE
    val untilCredit = Wallet.MIN_PER_CREDIT - Wallet.pending(ctx)
    val earned = Wallet.sessionEarned(ctx)

    Page(glow = true, glowColor = if (alert) Color(0x66FF3B5C) else Color(0x66127A8C)) {
        Header("Fokus", left = "←", onLeft = onBack)
        Spacer(Modifier.weight(1f))
        if (alert) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PhoneShake(Pink, phase == FocusState.WARN)
            }
            Spacer(Modifier.height(24.dp))
            if (phase == FocusState.WARN) {
                Text(
                    "Telefonu burax!", Modifier.fillMaxWidth(), color = Color.White,
                    fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Text(
                    "$warnSec", Modifier.fillMaxWidth(), color = Pink,
                    fontSize = 64.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Text(
                    "Yerə qoy, yoxsa bu dəqiqə sayılmayacaq.", Modifier.fillMaxWidth(),
                    color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center
                )
            } else {
                Text(
                    "Bu dəqiqə sayılmadı", Modifier.fillMaxWidth(), color = Color.White,
                    fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Telefonu burax və yerə qoy. Növbəti dəqiqə yenidən sayılacaq.",
                    Modifier.fillMaxWidth(), color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center
                )
            }
        } else {
            if (goal > 0) {
                Text(
                    "Pomodoro · $goal dəq", Modifier.align(Alignment.CenterHorizontally),
                    color = Muted, fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                clock(shown), Modifier.align(Alignment.CenterHorizontally),
                color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Fokus davam edir…", Modifier.align(Alignment.CenterHorizontally),
                color = Color(0xFFD0D0D8), fontSize = 16.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "+$earned kredit bu seansda · növbəti kreditə $untilCredit dəq",
                Modifier.align(Alignment.CenterHorizontally), color = Muted, fontSize = 13.sp
            )
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth(0.6f).height(4.dp).align(Alignment.CenterHorizontally)
                    .clip(CircleShape).background(Color(0x33FFFFFF))
            ) {
                Box(
                    Modifier.fillMaxWidth(frac).fillMaxHeight()
                        .background(if (lost) Pink else Color.White)
                )
            }
            if (lost) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Bu dəqiqə sayılmayacaq", Modifier.align(Alignment.CenterHorizontally),
                    color = Pink, fontSize = 13.sp
                )
            }
        }
        Spacer(Modifier.weight(1f))
        MetalCard(credits)
        Spacer(Modifier.height(14.dp))
        Text(
            "Telefonu masaya qoy. Qaldırsan 5 saniyə titrəyəcək, buraxmasan dəqiqə sayılmaz. Bloklu tətbiqlər fokus bitənə qədər bağlıdır.",
            Modifier.fillMaxWidth(), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        Pill("Dayandır", filled = false, onClick = onStop)
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── Kartlar ─────────────────────────

@Composable
fun CardsScreen(credits: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var owned by remember { mutableStateOf(Wallet.ownedCards(ctx)) }
    var sel by remember { mutableStateOf(Wallet.selectedCard(ctx)) }
    Page {
        Header("Kartlar", "Balans: $credits kredit", left = "←", onLeft = onBack)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(22.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(Cards.all, key = { it.id }) { d ->
                val isOwned = d.id in owned
                val isSel = d.id == sel
                val active = !isSel && (isOwned || credits >= d.price)
                val label = when {
                    isSel -> "Seçilib ✓"
                    isOwned -> "Seç"
                    else -> "Al"
                }
                Column {
                    MetalCard(credits, design = d)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (d.price == 0) "Pulsuz" else "${d.price} kredit",
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        Box(
                            Modifier.clip(CircleShape)
                                .background(if (active) Color.White else Color(0x22FFFFFF))
                                .clickable(enabled = !isSel) {
                                    if (!isOwned) {
                                        val e = Wallet.buyCard(ctx, d.id, d.name, d.price)
                                        if (e != null) Toast.makeText(ctx, e, Toast.LENGTH_SHORT).show()
                                    } else {
                                        Wallet.selectCard(ctx, d.id)
                                    }
                                    owned = Wallet.ownedCards(ctx)
                                    sel = Wallet.selectedCard(ctx)
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(
                                label,
                                color = if (active) Color.Black else Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Statistika və streak ─────────────────────────

private fun dayLabel(d: LocalDate): String = when (d.dayOfWeek) {
    DayOfWeek.MONDAY -> "B.e"
    DayOfWeek.TUESDAY -> "Ç.a"
    DayOfWeek.WEDNESDAY -> "Ç"
    DayOfWeek.THURSDAY -> "C.a"
    DayOfWeek.FRIDAY -> "C"
    DayOfWeek.SATURDAY -> "Ş"
    DayOfWeek.SUNDAY -> "B"
}

@Composable
fun StatsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val week = remember { Wallet.week(ctx) }
    val streak = remember { Wallet.streak(ctx) }
    val today = remember { Wallet.minutesOn(ctx, LocalDate.now()) }
    val maxV = maxOf(week.maxOf { it.second }, 30)
    Page {
        Header("Statistika", left = "←", onLeft = onBack)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Panel).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🔥", fontSize = 40.sp)
            Text("$streak", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Bold)
            Text("gün ardıcıl seriya", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Seriya üçün gündə ən azı ${Wallet.STREAK_MIN} dəq fokus et",
                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Panel).padding(20.dp)
        ) {
            Text("Son 7 gün (dəq)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(150.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                week.forEach { (d, m) ->
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text("$m", color = Muted, fontSize = 10.sp)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier.width(18.dp)
                                .height(maxOf(3f, 90f * m / maxV).dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (m >= Wallet.STREAK_MIN) Pink else Color(0xFF3A3A40))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(dayLabel(d), color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Bu gün: $today dəq fokus", color = Muted, fontSize = 13.sp)
    }
}

// ───────────────────────── Tarixçə ─────────────────────────

@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val rows = remember { Wallet.txs(ctx) }
    val fmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
    Page {
        Header("Tarixçə", left = "←", onLeft = onBack)
        if (rows.isEmpty()) {
            Text("Hələ əməliyyat yoxdur", Modifier.padding(top = 24.dp), color = Muted)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.label, color = Color.White, fontSize = 15.sp)
                        Text(fmt.format(Date(t.time)), color = Muted, fontSize = 12.sp)
                    }
                    Text(
                        (if (t.delta > 0) "+" else "") + "${t.delta}",
                        color = if (t.delta > 0) Green else Pink,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ───────────────────────── Sistem (bloklanacaq tətbiqlər) ─────────────────────────

@Composable
fun SystemScreen(
    a11y: Boolean, apps: List<Pair<String, String>>,
    onBack: () -> Unit, onA11y: () -> Unit
) {
    val ctx = LocalContext.current
    var blocked by remember { mutableStateOf(Wallet.blocked(ctx)) }
    Page {
        Header("Sistem", left = "←", onLeft = onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Bloklama xidməti", color = Color.White, fontSize = 15.sp)
                        Text(
                            if (a11y) "Aktivdir" else "Accessibility icazəsi lazımdır",
                            color = if (a11y) Green else Muted, fontSize = 12.sp
                        )
                    }
                    if (!a11y) {
                        Box(
                            Modifier.clip(CircleShape).background(Color.White)
                                .clickable(onClick = onA11y)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) { Text("Ver", color = Color.Black, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Fokus zamanı bloklanacaq tətbiqlər", color = Color.White,
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold
                )
            }
            items(apps, key = { it.first }) { (pkg, label) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel)
                        .clickable {
                            blocked = if (pkg in blocked) blocked - pkg else blocked + pkg
                            Wallet.setBlocked(ctx, blocked)
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, Modifier.weight(1f), color = Color.White, fontSize = 15.sp)
                    Switch(
                        checked = pkg in blocked,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = Blue,
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFF3A3A40),
                            uncheckedThumbColor = Color.White,
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }
    }
}
