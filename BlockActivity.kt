package app.focuswallet

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Fokus zamanı bloklu tətbiq açılanda göstərilən ekran. */
class BlockActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val ctx = this@BlockActivity
                Page(glow = true) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Bloklanıb", Modifier.align(Alignment.CenterHorizontally),
                        color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Fokus davam edir. Bu tətbiq fokus bitəndən sonra açılacaq.",
                        Modifier.fillMaxWidth(), color = Muted, fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    MetalCard(Wallet.balance(ctx))
                    Spacer(Modifier.weight(1f))
                    Pill("Fokusa qayıt") {
                        startActivity(Intent(ctx, MainActivity::class.java))
                        finish()
                    }
                    Spacer(Modifier.height(10.dp))
                    Pill("Ana ekran", filled = false) { goHome() }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        FocusState.lockVisible = true
    }

    override fun onStop() {
        FocusState.lockVisible = false
        super.onStop()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }
}
