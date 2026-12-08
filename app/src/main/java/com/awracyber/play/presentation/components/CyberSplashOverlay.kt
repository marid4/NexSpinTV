package com.awracyber.play.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.awracyber.play.presentation.theme.TextPrimary
import kotlinx.coroutines.delay

@Composable
fun CyberSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    var startAnim by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            startAnim = true
            delay(1800L)
            onFinished()
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.72f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "splashAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "cdSpin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "cdRotation"
    )
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "b3"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.background

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(420))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.28f), bgColor, bgColor)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .scale(scale)
                    .alpha(alpha)
            ) {
                // Spinning CD Disc Logo
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .rotate(rotation),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f
                        // Disc base
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color(0xFF161B2E),
                                    primaryColor.copy(alpha = 0.35f),
                                    Color(0xFF161B2E),
                                    secondaryColor.copy(alpha = 0.4f),
                                    Color(0xFF161B2E)
                                )
                            ),
                            radius = r
                        )
                        // Outer neon rim
                        drawCircle(
                            brush = Brush.linearGradient(listOf(primaryColor, secondaryColor)),
                            radius = r - 3f,
                            style = Stroke(width = 6f)
                        )
                        // Spinning light arc reflection
                        drawArc(
                            color = primaryColor,
                            startAngle = 20f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset(16f, 16f),
                            size = Size(size.width - 32f, size.height - 32f),
                            style = Stroke(width = 5f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = secondaryColor,
                            startAngle = 200f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset(16f, 16f),
                            size = Size(size.width - 32f, size.height - 32f),
                            style = Stroke(width = 5f, cap = StrokeCap.Round)
                        )
                        // Grooves
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = r * 0.62f,
                            style = Stroke(width = 2f)
                        )
                        // Center spindle hole
                        drawCircle(
                            color = bgColor,
                            radius = r * 0.24f
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = r * 0.24f,
                            style = Stroke(width = 4f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "NexSpin",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Musik & Spirit",
                    style = MaterialTheme.typography.titleMedium,
                    color = primaryColor,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(24.dp)
                ) {
                    listOf(bar1, bar2, bar3, bar1 * 0.85f).forEach { fraction ->
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height((22 * fraction).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Brush.verticalGradient(listOf(primaryColor, secondaryColor)))
                        )
                    }
                }
            }
        }
    }
}
