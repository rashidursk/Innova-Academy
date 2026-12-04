package com.mrvisiontech.innovaacademy

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.*
import kotlin.math.sin

@Composable
internal fun AcademySessionLoader(message: String, dark: Boolean) {
    val transition = rememberInfiniteTransition(label = "session wave")
    val phase = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "letter phase"
    )
    val lift = with(LocalDensity.current) { 12.dp.toPx() }
    val blue = if (dark) Color(0xFFA8C7FF) else Color(0xFF1246A0)
    val red = if (dark) Color(0xFFFF858A) else Color(0xFFDF2028)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.height(80.dp).clearAndSetSemantics { contentDescription = "Innova" }, verticalAlignment = Alignment.CenterVertically) {
                    "InnoVa".forEachIndexed { index, letter ->
                        Text(letter.toString(), color = if (letter == 'V') red else blue,
                            fontSize = 46.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.graphicsLayer {
                                val t = (phase.value - index * 0.075f + 1f) % 1f
                                val wave = if (t < 0.45f) sin((t / 0.45f * Math.PI)).toFloat() else 0f
                                translationY = -lift * wave
                                alpha = 1f - 0.25f * wave
                            })
                    }
                }
                Text("ACADEMY", color = blue, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 5.sp)
                Spacer(Modifier.height(28.dp))
                LinearProgressIndicator(Modifier.widthIn(max = 240.dp).fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
