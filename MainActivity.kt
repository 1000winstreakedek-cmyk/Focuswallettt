package app.focuswallet

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent { MaterialTheme { Screen() } }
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

    @Composable
    private fun Screen() {
        val ctx = this
        var credits by remember { mutableIntStateOf(0) }
        var leftMin by remember { mutableIntStateOf(0) }
        var focusing by remember { mutableStateOf(false) }
        var a11y by remember { mutableStateOf(false) }
        var blocked by remember { mutableStateOf(Wallet.blocked(ctx)) }
        val apps = remember { loadApps() }
        val notifPerm = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {}

        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            while (true) {
                credits = Wallet.balance(ctx)
                focusing = FocusService.running
                a11y = a11yOn()
                leftMin = if (Wallet.isUnlocked(ctx))
                    ((Wallet.unlockUntil(ctx) - System.currentTimeMillis()) / 60_000L).toInt() + 1
                else 0
                delay(1000)
            }
        }

        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Kredi: $credits", style = MaterialTheme.typography.headlineMedium)
                Text(if (leftMin > 0) "Kilid açıqdır: $leftMin dəq qalıb" else "Bloklu tətbiqlər kilidlidir")
            }
            if (!a11y) item {
                Button(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                    Text("Accessibility icazəsi ver (məcburi)")
                }
            }
            item {
                Button(onClick = {
                    val i = Intent(ctx, FocusService::class.java)
                    if (focusing) stopService(i) else ContextCompat.startForegroundService(ctx, i)
                }) { Text(if (focusing) "Fokusu dayandır" else "Fokusa başla") }
            }
            item {
                Text("Kredi xərclə (1 dəq = 1 kredi)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { m ->
                        Button(onClick = {
                            if (!Wallet.spend(ctx, m))
                                Toast.makeText(ctx, "Kredit çatmır", Toast.LENGTH_SHORT).show()
                        }) { Text("$m dəq") }
                    }
                }
                if (leftMin > 0) OutlinedButton(onClick = { Wallet.relock(ctx) }) {
                    Text("Yenidən kilidlə (qalan krediti qaytar)")
                }
            }
            item { Text("Bloklanacaq tətbiqlər", style = MaterialTheme.typography.titleMedium) }
            items(apps, key = { it.first }) { (pkg, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        blocked = if (pkg in blocked) blocked - pkg else blocked + pkg
                        Wallet.setBlocked(ctx, blocked)
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = pkg in blocked, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Text(label)
                }
            }
        }
    }
}
