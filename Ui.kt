package app.focuswallet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF05060A)
val Navy = Color(0xFF1B2347)
val Panel = Color(0xFF1C1C20)
val Muted = Color(0xFF9A9AA6)
val Pink = Color(0xFFFF5C8A)
val Blue = Color(0xFF2F6BFF)
val Green = Color(0xFF4ADE80)

fun fmtMin(m: Int): String = when {
    m < 60 -> "${m}d"
    m % 60 == 0 -> "${m / 60}s"
    else -> "${m / 60}s ${m % 60}d"
}

fun clock(s: Long): String {
    val h = s / 3600
    val m = (s % 3600) / 60
    val x = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, x) else "%02d:%02d".format(m, x)
}

/** Qaradan tünd lacivərdə keçən fon (istəsən mərkəzdə parıltı ilə). */
@Composable
fun Page(glow: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink, Ink, Navy)))) {
        if (glow) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.radialGradient(listOf(Color(0x66127A8C), Color.Transparent)))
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

/** Gümüşü metal kart: kredi balansını göstərir. */
@Composable
fun MetalCard(credits: Int, modifier: Modifier = Modifier) {
    val ink = Color(0xFF111214)
    Box(
        modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFF4F4F6), Color(0xFFB4B8C2), Color(0xFFECEDF0), Color(0xFF9AA0AC))
                )
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            var x = -size.height
            while (x < size.width) {
                drawLine(Color(0x12000000), Offset(x, size.height), Offset(x + size.height, 0f), 3f)
                x += 22f
            }
        }
        Text(
            "FW", Modifier.align(Alignment.TopStart).padding(20.dp),
            color = ink, fontSize = 22.sp, fontWeight = FontWeight.Black
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$credits", color = ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text(" kredit", Modifier.padding(bottom = 8.dp), color = ink, fontSize = 16.sp)
            }
            Text("= $credits dəq ekran vaxtı", color = Color(0xFF2A2C33), fontSize = 12.sp)
        }
        Text(
            "FOKUSLA QAZAN", Modifier.align(Alignment.BottomStart).padding(20.dp),
            color = Color(0xFF2A2C33), fontSize = 11.sp, letterSpacing = 2.sp
        )
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 24.dp)
                .size(width = 44.dp, height = 34.dp)
                .clip(RoundedCornerShape(6.dp)).background(Color(0x66FFFFFF))
        )
    }
}
