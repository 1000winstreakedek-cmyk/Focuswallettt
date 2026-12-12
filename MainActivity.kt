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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class Tab { Home, Focus, Withdraw, Limit, History, System }

class MainActivity : ComponentActivity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { App() } }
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
        val earned = (Wallet.balance(this) - Wallet.sessionBal(this)).coerceAtLeast(0)
        if (earned > 0) Wallet.log(this, earned, "Fokus seansı")
        return earned
    }

    @Composable
    private fun App() {
        val ctx = this
        var tab by remember { mutableStateOf(Tab.Home) }
        var credits by remember { mutableIntStateOf(0) }
        var leftMin by remember { mutableIntStateOf(0) }
        var focusing by remember { mutableStateOf(false) }
        var a11y by remember { mutableStateOf(false) }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var real by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
        var withdrawInit by remember { mutableIntStateOf(15) }
        val apps = remember { loadApps() }
        val notifPerm = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {}

        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            while (true) {
                now = System.currentTimeMillis()
                real = SystemClock.elapsedRealtime()
                credits = Wallet.balance(ctx)
                focusing = FocusService.running
                a11y = a11yOn()
                leftMin = if (Wallet.isUnlocked(ctx))
                    ((Wallet.unlockUntil(ctx) - now) / 60_000L).toInt() + 1
                else 0
                delay(250)
            }
        }

        BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }

        when (tab) {
            Tab.Home -> HomeScreen(
                credits, leftMin, a11y, focusing,
                onNav = { tab = it },
                onFocus = { startFocus(); tab = Tab.Focus },
                onRelock = { Wallet.relock(ctx) },
                onA11y = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )
            Tab.Focus -> FocusScreen(
                credits, Wallet.sessionStart(ctx), now, real, Wallet.sessionBal(ctx), focusing,
                onStop = {
                    val earned = stopFocus()
                    if (earned > 0) {
                        withdrawInit = earned.coerceAtMost(999)
                        tab = Tab.Withdraw
                    } else {
                        Toast.makeText(ctx, "Bu seansda kredit qazanılmadı", Toast.LENGTH_SHORT).show()
                        tab = Tab.Home
                    }
                },
                onBack = { tab = Tab.Home }
            )
            Tab.Withdraw -> WithdrawScreen(
                credits, withdrawInit,
                onClose = { tab = Tab.Home },
                onConfirm = { m ->
                    val e = Wallet.spend(ctx, m)
                    if (e == null) tab = Tab.Home
                    e
                }
            )
            Tab.Limit -> LimitScreen(onBack = { tab = Tab.Home })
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
    credits: Int, leftMin: Int, a11y: Boolean, focusing: Boolean,
    onNav: (Tab) -> Unit, onFocus: () -> Unit, onRelock: () -> Unit, onA11y: () -> Unit
) {
    Page {
        Header("FocusWallet", left = "⚙", onLeft = { onNav(Tab.System) })
        Spacer(Modifier.height(12.dp))
        MetalCard(credits)
        Spacer(Modifier.height(16.dp))
        Text(
            if (leftMin > 0) "Kilid açıqdır · $leftMin dəq qalıb" else "Bloklu tətbiqlər kilidlidir",
            Modifier.align(Alignment.CenterHorizontally), color = Muted, fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Action("≡", "Tarixçə") { onNav(Tab.History) }
            Action("↓", "Xərclə") { onNav(Tab.Withdraw) }
            Action("⊘", "Limit") { onNav(Tab.Limit) }
        }
        Spacer(Modifier.weight(1f))
        if (!a11y) {
            Pill("Accessibility icazəsi ver", filled = false, onClick = onA11y)
            Spacer(Modifier.height(10.dp))
        }
        if (leftMin > 0) {
            Pill("Yenidən kilidlə", filled = false, onClick = onRelock)
            Spacer(Modifier.height(10.dp))
        }
        Pill(if (focusing) "Fokusa qayıt" else "Fokusa başla", onClick = onFocus)
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── Fokus ─────────────────────────

@Composable
fun FocusScreen(
    credits: Int, startedAt: Long, now: Long, real: Long, sessionBal: Int, running: Boolean,
    onStop: () -> Unit, onBack: () -> Unit
) {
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
    val alert = running && phase != FocusState.IDLE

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
                    "Yerə qoy, yoxsa bu dəqiqənin krediti itəcək.", Modifier.fillMaxWidth(),
                    color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center
                )
            } else {
                Text(
                    "Bu dəqiqənin krediti itdi", Modifier.fillMaxWidth(), color = Color.White,
                    fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Telefonu burax və yerə qoy. Növbəti dəqiqə yenidən sayılacaq.",
                    Modifier.fillMaxWidth(), color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                clock(sec), Modifier.align(Alignment.CenterHorizontally),
                color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Ekran vaxtı qazanılır…", Modifier.align(Alignment.CenterHorizontally),
                color = Color(0xFFD0D0D8), fontSize = 16.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "+${(credits - sessionBal).coerceAtLeast(0)} kredit bu seansda",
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
                    "Bu dəqiqə itib", Modifier.align(Alignment.CenterHorizontally),
                    color = Pink, fontSize = 13.sp
                )
            }
        }
        Spacer(Modifier.weight(1f))
        MetalCard(credits)
        Spacer(Modifier.height(14.dp))
        Text(
            "Telefonu masaya qoy. Qaldırsan 5 saniyə titrəyəcək, buraxmasan dəqiqə itəcək.",
            Modifier.fillMaxWidth(), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        Pill("Dayandır", filled = false, onClick = onStop)
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── Xərclə ─────────────────────────

@Composable
fun WithdrawScreen(credits: Int, initial: Int, onClose: () -> Unit, onConfirm: (Int) -> String?) {
    val ctx = LocalContext.current
    var minutes by remember(initial) { mutableIntStateOf(initial) }
    var fresh by remember { mutableStateOf(true) }
    Page {
        Header("Xərclə", "Balans: $credits kredit", left = "×", onLeft = onClose)
        Spacer(Modifier.weight(1f))
        Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
            Text("$minutes", color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold)
            Text(" dəq", Modifier.padding(bottom = 10.dp), color = Muted, fontSize = 28.sp)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.align(Alignment.CenterHorizontally).clip(CircleShape)
                .background(Color(0x22FFFFFF)).padding(horizontal = 14.dp, vertical = 8.dp)
        ) { Text("1 kredit / dəqiqə", color = Color(0xFFD0D0D8), fontSize = 12.sp) }
        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15 to "15d", 30 to "30d", 60 to "1s", 120 to "2s", 240 to "4s").forEach { (v, l) ->
                val sel = minutes == v
                Box(
                    Modifier.weight(1f).clip(CircleShape)
                        .background(if (sel) Color.White else Color(0x22FFFFFF))
                        .clickable { minutes = v; fresh = true }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text(l, color = if (sel) Color.Black else Color.White, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        listOf(
            listOf("1", "2", "3"), listOf("4", "5", "6"),
            listOf("7", "8", "9"), listOf("", "0", "⌫")
        ).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { k ->
                    Box(
                        Modifier.weight(1f).height(56.dp).clickable(enabled = k.isNotEmpty()) {
                            if (k == "⌫") {
                                minutes /= 10
                                fresh = false
                            } else {
                                val d = k.toInt()
                                val next = if (fresh) d else minutes * 10 + d
                                minutes = if (next > 999) minutes else next
                                fresh = false
                            }
                        },
                        contentAlignment = Alignment.Center
                    ) { Text(k, color = Color.White, fontSize = 26.sp) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Pill("Aç") {
            val err = onConfirm(minutes)
            if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_SHORT).show()
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ───────────────────────── Gündəlik limit ─────────────────────────

@Composable
fun LimitScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var v by remember { mutableIntStateOf(Wallet.dailyLimit(ctx)) }
    val maxV = 480
    Page {
        Header("", left = "←", onLeft = onBack)
        Text("Gündəlik limit", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Gündə maksimum açıla bilən ekran vaxtı. Bu gün ${Wallet.spentToday(ctx)} dəq istifadə olunub.",
            color = Muted, fontSize = 13.sp
        )
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Panel).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Limiti seç", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Dairəni sürüşdür. Hər dəqiqə 1 kredi xərcləyir.",
                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.size(260.dp).pointerInput(Unit) {
                    fun upd(p: Offset) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        var deg = Math.toDegrees(
                            atan2((p.y - cy).toDouble(), (p.x - cx).toDouble())
                        ) + 90.0
                        if (deg < 0) deg += 360.0
                        val m = (deg / 360.0 * maxV / 15.0).roundToInt() * 15
                        v = m.coerceIn(15, maxV)
                    }
                    detectDragGestures(
                        onDragStart = { upd(it) },
                        onDrag = { change, _ -> upd(change.position) }
                    )
                },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 36.dp.toPx()
                    val d = size.minDimension - stroke
                    val tl = Offset(stroke / 2, stroke / 2)
                    val arcSize = Size(d, d)
                    drawArc(Color(0xFF2C2C31), -90f, 360f, false, tl, arcSize, style = Stroke(stroke))
                    val sweep = 360f * v / maxV
                    drawArc(
                        Pink, -90f, sweep, false, tl, arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                    val ang = Math.toRadians((-90f + sweep).toDouble())
                    val r = d / 2
                    val c = Offset(
                        size.width / 2 + r * cos(ang).toFloat(),
                        size.height / 2 + r * sin(ang).toFloat()
                    )
                    drawCircle(Color.White, stroke / 2 - 5f, c)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fmtMin(v), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text("$v kredit", color = Muted, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Pill("Yadda saxla") {
            Wallet.setDailyLimit(ctx, v)
            onBack()
        }
        Spacer(Modifier.height(16.dp))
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
                    "Bloklanacaq tətbiqlər", color = Color.White,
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
