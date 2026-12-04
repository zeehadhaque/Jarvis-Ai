package com.jarvis.assistant.ui.hud

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.UltronPalette
import kotlinx.coroutines.delay

@Composable
fun UltronOpeningSplash(
    onFinished: () -> Unit
) {
    var visible by remember { mutableStateOf(true) }
    var startAnim by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        startAnim = true
        delay(1250L)
        visible = false
        delay(280L)
        onFinished()
    }

    val titleScale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.72f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "title_spring"
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "title_fade"
    )
    val inf = rememberInfiniteTransition(label = "splash_sweep")
    val sweep by inf.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "laser_sweep"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 1.08f)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF140710), Color(0xFF050812), Color(0xFF020306))
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension * 0.24f
                drawCircle(
                    color = UltronPalette.CrimsonCore.copy(alpha = 0.28f),
                    radius = r * 1.25f,
                    center = c,
                    style = Stroke(width = 2f)
                )
                drawCircle(
                    color = UltronPalette.ElectricCyan.copy(alpha = 0.35f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 3f)
                )
                val y = size.height * sweep
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, UltronPalette.ElectricCyan.copy(alpha = 0.65f), UltronPalette.CrimsonCore.copy(alpha = 0.7f), Color.Transparent)
                    ),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 3f
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .scale(titleScale)
                    .alpha(titleAlpha)
            ) {
                Text(
                    text = "Z E E A I",
                    color = UltronPalette.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 38.sp,
                    letterSpacing = 8.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "ULTRON HUD • NEURAL CORE ONLINE",
                    color = UltronPalette.ElectricCyan,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}
