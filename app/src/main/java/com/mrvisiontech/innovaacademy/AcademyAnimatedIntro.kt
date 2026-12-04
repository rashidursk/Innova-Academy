package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun AcademyAnimatedIntro(onFinished: () -> Unit) {
    var step by remember { mutableStateOf(0) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        for (i in 1..13) { delay(115L); step = i }
        delay(350L)
        finish()
    }
    // Reveal the original artwork in place, without changing the brand asset.
    val innovaEdges = listOf(0f, .174f, .332f, .49f, .638f, .768f, 1f)
    val academyEdges = listOf(0f, .287f, .376f, .467f, .563f, .646f, .74f, 1f)
    Box(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.academy_brand), contentDescription = "Innova Academy — Learn, Grow, Succeed",
            modifier = Modifier.padding(24.dp).size(300.dp).drawWithContent {
                val w = size.width
                val h = size.height
                if (step >= 13) {
                    drawContent()
                } else {
                    clipRect(bottom = h * .445f) { this@drawWithContent.drawContent() }
                    if (step > 0) clipRect(top = h * .445f, right = w * innovaEdges[step.coerceIn(0, 6)], bottom = h * .65f) { this@drawWithContent.drawContent() }
                    if (step > 6) clipRect(top = h * .65f, right = w * academyEdges[(step - 6).coerceIn(0, 7)], bottom = h * .765f) { this@drawWithContent.drawContent() }
                }
            })
    }
}
