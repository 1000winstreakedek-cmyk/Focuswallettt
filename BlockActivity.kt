package app.focuswallet

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class BlockActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        setContent {
            MaterialTheme {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Bu tətbiq bloklanıb", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text("Kredi: ${Wallet.balance(this@BlockActivity)}")
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        if (Wallet.spend(this@BlockActivity, 5)) finish()
                        else Toast.makeText(this@BlockActivity, "Kredit çatmır", Toast.LENGTH_SHORT).show()
                    }) { Text("5 dəq aç (5 kredi)") }
                    OutlinedButton(onClick = {
                        startActivity(Intent(this@BlockActivity, MainActivity::class.java))
                        finish()
                    }) { Text("Fokusa başla") }
                    TextButton(onClick = { goHome() }) { Text("Ana ekran") }
                }
            }
        }
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }
}
