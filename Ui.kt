package app.focuswallet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

val Ink = Color(0xFF05060A)
val Navy = Color(0xFF1B2347)
val Panel = Color(0xFF1C1C20)
val Muted = Color(0xFF9A9AA6)
val Pink = Color(0xFFFF5C8A)
val Blue = Color(0xFF2F6BFF)
val Green = Color(0xFF4ADE80)

fun clock(s: Long): String {
    val h = s / 3600
    val m = (s % 3600) / 60
    val x = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, x) else "%02d:%02d".format(m, x)
}

/** Qaradan tünd lacivərdə keçən fon (istəsən mərkəzdə parıltı ilə). */
@Composable
fun Page(
    glow: Boolean = false,
    glowColor: Color = Color(0x66127A8C),
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink, Ink, Navy)))) {
        if (glow) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.radialGradient(listOf(glowColor, Color.Transparent)))
            )
        }
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp),
            content = content
        )
    }
}

@Composable
fun CircleBtn(glyph: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color(0x33FFFFFF)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(glyph, color = Color.White, fontSize = 18.sp) }
}

@Composable
fun Header(
    title: String,
    sub: String? = null,
    left: String? = null,
    onLeft: () -> Unit = {},
    right: String? = null,
    onRight: () -> Unit = {}
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp)) { if (left != null) CircleBtn(left, onLeft) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, color = Muted, fontSize = 12.sp)
        }
        Box(Modifier.size(40.dp)) { if (right != null) CircleBtn(right, onRight) }
    }
}

@Composable
fun Pill(text: String, filled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(CircleShape)
            .background(if (filled) Color.White else Color(0x22FFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (filled) Color.Black else Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun RowScope.Action(glyph: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(glyph, color = Color.White, fontSize = 22.sp)
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color(0xFFD0D0D8), fontSize = 12.sp)
    }
}

// ───────────────────────── Kart dizaynları ─────────────────────────

/** pattern: 0 = nazik çəpər xətlər, 1 = toxunma (weave), 2 = şəbəkə */
data class CardDesign(
    val id: String,
    val name: String,
    val price: Int,
    val colors: List<Color>,
    val stripe: Color,
    val ink: Color,
    val pattern: Int
)

object Cards {
    val all = listOf(
        CardDesign(
            "silver", "Gümüş", 0,
            listOf(Color(0xFFF4F4F6), Color(0xFFB4B8C2), Color(0xFFECEDF0), Color(0xFF9AA0AC)),
            Color(0x12000000), Color(0xFF111214), 0
        ),
        CardDesign(
            "black", "Qara", 12,
            listOf(Color(0xFF2A2A2E), Color(0xFF0C0C0E), Color(0xFF232327), Color(0xFF050506)),
            Color(0x16FFFFFF), Color.White, 0
        ),
        CardDesign(
            "ocean", "Okean", 24,
            listOf(Color(0xFF7FB2D9), Color(0xFF1F5F8B), Color(0xFF3F86B5), Color(0xFF123A57)),
            Color(0x30FFFFFF), Color.White, 1
        ),
        CardDesign(
            "ruby", "Yaqut", 24,
            listOf(Color(0xFFF06A94), Color(0xFF9E1F4E), Color(0xFFD24A78), Color(0xFF5E0F2E)),
            Color(0x30FFFFFF), Color.White, 1
        ),
        CardDesign(
            "emerald", "Zümrüd", 36,
            listOf(Color(0xFF6FD6A4), Color(0xFF127A52), Color(0xFF2FA878), Color(0xFF0A4A31)),
            Color(0x28FFFFFF), Color.White, 2
        ),
        CardDesign(
            "gold", "Qızıl", 60,
            listOf(Color(0xFFF7E3A1), Color(0xFFC9A24B), Color(0xFFF1D98A), Color(0xFF8E6B1E)),
            Color(0x18000000), Color(0xFF2B2108), 2
        )
    )

    fun byId(id: String): CardDesign = all.firstOrNull { it.id == id } ?: all[0]
}

private fun DrawScope.drawPattern(d: CardDesign) {
    when (d.pattern) {
        1 -> {
            var x = -size.height
            while (x < size.width) {
                drawLine(d.stripe, Offset(x, size.height), Offset(x + size.height, 0f), 2f)
                x += 9f
            }
            var b = size.width * 0.1f
            repeat(2) {
                drawLine(
                    Color(0x22FFFFFF), Offset(b, size.height),
                    Offset(b + size.height, 0f), size.width * 0.12f
                )
                b += size.width * 0.35f
            }
        }
        2 -> {
            var x = 0f
            while (x < size.width) {
                drawLine(d.stripe, Offset(x, 0f), Offset(x, size.height), 2f)
                x += 28f
            }
            var y = 0f
            while (y < size.height) {
                drawLine(d.stripe, Offset(0f, y), Offset(size.width, y), 2f)
                y += 28f
            }
        }
        else -> {
            var x = -size.height
            while (x < size.width) {
                drawLine(d.stripe, Offset(x, size.height), Offset(x + size.height, 0f), 3f)
                x += 22f
            }
        }
    }
}

/** Kredi kartı. design verilməsə, seçilmiş kart göstərilir. */
@Composable
fun MetalCard(credits: Int, modifier: Modifier = Modifier, design: CardDesign? = null) {
    val ctx = LocalContext.current
    val d = design ?: Cards.byId(Wallet.selectedCard(ctx))
    val sub = d.ink.copy(alpha = 0.7f)
    Box(
        modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(d.colors))
    ) {
        Canvas(Modifier.matchParentSize()) { drawPattern(d) }
        Text(
            "FW", Modifier.align(Alignment.TopStart).padding(20.dp),
            color = d.ink, fontSize = 22.sp, fontWeight = FontWeight.Black
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$credits", color = d.ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text(" kredit", Modifier.padding(bottom = 8.dp), color = d.ink, fontSize = 16.sp)
            }
            Text("5 dəq fokus = 1 kredit", color = sub, fontSize = 12.sp)
        }
        Text(
            d.name.uppercase(), Modifier.align(Alignment.BottomStart).padding(20.dp),
            color = sub, fontSize = 11.sp, letterSpacing = 2.sp
        )
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 24.dp)
                .size(width = 44.dp, height = 34.dp)
                .clip(RoundedCornerShape(6.dp)).background(Color(0x66FFFFFF))
        )
    }
}

// ───────────────────────── Animasiya ─────────────────────────

/** Kadr-kadr artan vaxt (saniyə). Əlavə kitabxana lazım deyil. */
@Composable
fun frameTime(): Float {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) {
            withFrameNanos { n ->
                if (start == 0L) start = n
                t = (n - start) / 1_000_000_000f
            }
        }
    }
    return t
}

/** "Telefonu burax" animasiyası: döyünən dairə + titrəyən telefon. */
@Composable
fun PhoneShake(color: Color, shake: Boolean) {
    val t = frameTime()
    val twoPi = (2 * PI).toFloat()
    val rot = if (shake) sin(t * twoPi * 8f) * 9f else 0f
    val pulse = 1f + 0.12f * sin(t * twoPi * 1.5f)
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(200.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .clip(CircleShape).background(color.copy(alpha = 0.16f))
        )
        Box(
            Modifier.size(width = 70.dp, height = 120.dp)
                .graphicsLayer { rotationZ = rot }
                .clip(RoundedCornerShape(16.dp)).background(Color(0xFFEDEDF0)).padding(5.dp)
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0B0C10)))
        }
    }
}
