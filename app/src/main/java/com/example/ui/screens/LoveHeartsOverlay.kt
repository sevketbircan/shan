package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class HeartParticle(
  val startXFraction: Float,
  val startYFraction: Float,
  val sizeDp: Float,
  val speedMultiplier: Float,
  val swayAmplitudeDp: Float,
  val swayFrequency: Float,
  val phaseOffset: Float,
  val baseRotationDeg: Float,
  val startDelayFrac: Float,
  val color: Color,
)

private val HEART_COLORS = listOf(
  Color(0xFFFF1744),
  Color(0xFFFF4081),
  Color(0xFFF50057),
  Color(0xFFFB7185),
  Color(0xFFE11D48),
  Color(0xFFFF6B8B),
  Color(0xFFFF80AB),
)

@Composable
fun LoveHeartsOverlay(
  triggerId: Long,
  modifier: Modifier = Modifier,
) {
  var activeBurstId by remember { mutableStateOf(0L) }
  val progress = remember { Animatable(0f) }

  val particles = remember(activeBurstId) {
    if (activeBurstId == 0L) {
      emptyList()
    } else {
      val rng = Random(activeBurstId)
      List(40) { index ->
        val sizeTier = when {
          index % 5 == 0 -> rng.nextFloat() * 18f + 42f // Large hearts (42-60dp)
          index % 2 == 0 -> rng.nextFloat() * 14f + 26f // Medium hearts (26-40dp)
          else -> rng.nextFloat() * 10f + 14f // Small hearts (14-24dp)
        }
        HeartParticle(
          startXFraction = 0.06f + rng.nextFloat() * 0.88f,
          startYFraction = 0.78f + rng.nextFloat() * 0.34f,
          sizeDp = sizeTier,
          speedMultiplier = 0.80f + rng.nextFloat() * 0.55f,
          swayAmplitudeDp = 10f + rng.nextFloat() * 24f,
          swayFrequency = 1.5f + rng.nextFloat() * 2.2f,
          phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
          baseRotationDeg = -22f + rng.nextFloat() * 44f,
          startDelayFrac = rng.nextFloat() * 0.35f,
          color = HEART_COLORS[index % HEART_COLORS.size],
        )
      }
    }
  }

  LaunchedEffect(triggerId) {
    if (triggerId > 0L) {
      activeBurstId = triggerId
      progress.snapTo(0f)
      progress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 3800, easing = LinearEasing),
      )
      activeBurstId = 0L
    }
  }

  if (activeBurstId > 0L && particles.isNotEmpty()) {
    val t = progress.value
    Canvas(modifier = modifier.fillMaxSize()) {
      particles.forEach { p ->
        val localT = ((t - p.startDelayFrac) / (1f - p.startDelayFrac)).coerceIn(0f, 1f)
        if (localT > 0f && localT < 1f) {
          val popScale = when {
            localT < 0.14f -> (localT / 0.14f) * 1.15f
            localT < 0.24f -> 1.15f - ((localT - 0.14f) / 0.10f) * 0.15f
            else -> 1f + 0.06f * sin(localT * 10f * PI.toFloat())
          }
          val alpha = when {
            localT < 0.10f -> localT / 0.10f
            localT > 0.72f -> ((1f - localT) / 0.28f).coerceIn(0f, 1f)
            else -> 1f
          }

          val baseX = size.width * p.startXFraction
          val swayPx = sin(localT * p.swayFrequency * 2f * PI.toFloat() + p.phaseOffset) *
            p.swayAmplitudeDp.dp.toPx()
          val x = baseX + swayPx

          val startY = size.height * p.startYFraction
          val travelY = size.height * 1.08f * p.speedMultiplier
          val y = startY - (localT * travelY)

          val heartSizePx = p.sizeDp.dp.toPx() * popScale
          val tilt = p.baseRotationDeg + sin(localT * 6f + p.phaseOffset) * 10f

          withTransform({
            translate(left = x, top = y)
            rotate(degrees = tilt, pivot = androidx.compose.ui.geometry.Offset.Zero)
          }) {
            drawHeart(
              heartSizePx = heartSizePx,
              color = p.color.copy(alpha = alpha * 0.92f),
              glowColor = p.color.copy(alpha = alpha * 0.28f),
            )
          }
        }
      }
    }
  }
}

private fun DrawScope.drawHeart(
  heartSizePx: Float,
  color: Color,
  glowColor: Color,
) {
  val half = heartSizePx / 2f
  val path = Path().apply {
    moveTo(0f, half * 0.35f)
    cubicTo(
      -half * 0.05f, -half * 0.15f,
      -half * 0.55f, -half * 0.45f,
      -half * 0.85f, -half * 0.12f,
    )
    cubicTo(
      -half * 1.15f, half * 0.25f,
      -half * 0.72f, half * 0.72f,
      0f, half * 1.05f,
    )
    cubicTo(
      half * 0.72f, half * 0.72f,
      half * 1.15f, half * 0.25f,
      half * 0.85f, -half * 0.12f,
    )
    cubicTo(
      half * 0.55f, -half * 0.45f,
      half * 0.05f, -half * 0.15f,
      0f, half * 0.35f,
    )
    close()
  }

  // Soft outer glow + crisp heart fill
  withTransform({
    scale(scaleX = 1.18f, scaleY = 1.18f, pivot = androidx.compose.ui.geometry.Offset.Zero)
  }) {
    drawPath(path = path, color = glowColor)
  }
  drawPath(path = path, color = color)
}
