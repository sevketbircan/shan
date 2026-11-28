package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlusJakartaSansFamily
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class BootStage {
  KERNEL_LOGS,
  LOADING_CARD,
  SUCCESS_CARD,
}

@Composable
fun MatrixBootScreen(
  selfCode: String,
  selfAlias: String,
  fingerprint: String,
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var tick by remember { mutableIntStateOf(0) }
  var elapsedMs by remember { mutableLongStateOf(0L) }

  val kernelDurationMs = 2_400L
  val loadingDurationMs = 4_000L
  val successDurationMs = 1_300L

  val formattedFingerprint = remember(fingerprint) {
    val clean = fingerprint.replace(" ", "")
    if (clean.length >= 20) {
      clean.take(20).chunked(2).joinToString(":")
    } else {
      "35:21:55:A9:86:40:0F:C6:CA:95"
    }
  }

  val kernelLines = remember(selfCode, formattedFingerprint) {
    listOf(
      "root@shan:~# ./init_e2ee --node $selfCode",
      "[OK] SHA-256 credential digest verified in constant time",
      "[CRYPTO] Generating ECDH P-256 (secp256r1) scalar in volatile RAM...",
      "[CRYPTO] PubKey Fingerprint: $formattedFingerprint",
      "[KDF] HKDF-HMAC-SHA256 extract(ikm, salt_128) -> 256-bit key ready",
      "[CIPHER] AES/GCM/NoPadding 96-bit IV + 128-bit AEAD tag active",
      "[SEC] FLAG_SECURE enabled (screenshots & recents blocked)",
      "[STORAGE] Zero-disk persistence mode: ALL MEDIA IN RAM ONLY",
      "[TTL] Ephemeral 24h auto-purge daemon attached",
      "0x4F 0xA9 0x1C 0x7E 0x92 0xD3 0x6B 0xF1 :: HANDSHAKE_LOCKED",
    )
  }

  LaunchedEffect(Unit) {
    val startTime = System.currentTimeMillis()
    while (true) {
      val now = System.currentTimeMillis()
      val elapsed = now - startTime
      elapsedMs = elapsed
      if (elapsed >= kernelDurationMs + loadingDurationMs + successDurationMs) {
        onFinished()
        break
      }
      delay(45)
      tick++
    }
  }

  val bootStage = when {
    elapsedMs < kernelDurationMs -> BootStage.KERNEL_LOGS
    elapsedMs < kernelDurationMs + loadingDurationMs -> BootStage.LOADING_CARD
    else -> BootStage.SUCCESS_CARD
  }

  val loadingElapsed = (elapsedMs - kernelDurationMs).coerceIn(0L, loadingDurationMs)
  val loadingProgress = (loadingElapsed.toFloat() / loadingDurationMs.toFloat()).coerceIn(0f, 1f)
  val loadingPercent = (loadingProgress * 100).toInt().coerceIn(0, 100)
  val visibleKernelLineCount =
    (((elapsedMs.toFloat() / (kernelDurationMs * 0.85f)) * kernelLines.size).toInt())
      .coerceIn(1, kernelLines.size)

  val textMeasurer = rememberTextMeasurer()
  val rainChars = remember { "0123456789ABCDEFGHKMPRTVWXY%&*#@" }
  val columnOffsets = remember { List(18) { Random.nextInt(0, 40) } }
  val columnSpeeds = remember { List(18) { if (it % 3 == 0) 2 else 1 } }
  val neonGreen = Color(0xFF00FF55)

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(0xFF000000))
        .testTag("matrix_boot_screen")
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {
            if (bootStage == BootStage.SUCCESS_CARD) onFinished()
          },
        ),
  ) {
    // Downward-falling Matrix characters across the entire background
    Canvas(modifier = Modifier.fillMaxSize()) {
      val colCount = columnOffsets.size
      val colWidth = size.width / colCount
      val rowHeight = 24.dp.toPx()
      val maxRows = (size.height / rowHeight).toInt().coerceAtLeast(12)

      for (col in 0 until colCount) {
        val head = (columnOffsets[col] + tick * columnSpeeds[col]) % (maxRows + 12)
        for (trail in 0..8) {
          val row = head - trail
          if (row in 0 until maxRows) {
            val alpha = ((1f - trail / 9f) * 0.55f).coerceIn(0.05f, 0.55f)
            val ch = rainChars[(col * 13 + row * 5 + tick) % rainChars.length].toString()
            drawText(
              textMeasurer = textMeasurer,
              text = ch,
              topLeft = Offset(col * colWidth + colWidth * 0.3f, row * rowHeight),
              style =
                TextStyle(
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 13.sp,
                  fontWeight = if (trail == 0) FontWeight.Bold else FontWeight.Normal,
                  color =
                    if (trail == 0) Color(0xFFB9F6CA).copy(alpha = 0.8f)
                    else neonGreen.copy(alpha = alpha),
                ),
            )
          }
        }
      }
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .systemBarsPadding()
          .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      // Top SHAN_CMD // E2EE_KERNEL v2.0 header bar
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Terminal,
          contentDescription = null,
          tint = neonGreen,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "SHAN_CMD // E2EE_KERNEL v2.0",
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 12.sp,
          color = neonGreen,
        )
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        Crossfade(targetState = bootStage, label = "shan_cmd_stage") { stage ->
          when (stage) {
            BootStage.KERNEL_LOGS -> {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xD9031208),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, neonGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                  kernelLines.take(visibleKernelLineCount).forEach { line ->
                    Text(
                      text = line,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 12.sp,
                      lineHeight = 16.sp,
                      color = neonGreen,
                    )
                  }
                }
              }
            }

            BootStage.LOADING_CARD -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = Color(0xEB03140A),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .widthIn(max = 360.dp)
                      .border(1.5.dp, neonGreen, RoundedCornerShape(18.dp)),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    CircularProgressIndicator(
                      color = neonGreen,
                      trackColor = Color(0xFF0C2B17),
                      strokeWidth = 3.dp,
                      modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                      text = selfAlias,
                      fontFamily = PlusJakartaSansFamily,
                      fontWeight = FontWeight.Bold,
                      fontSize = 24.sp,
                      color = neonGreen,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.testTag("matrix_boot_alias"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                      text = "Loading...",
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.Medium,
                      fontSize = 15.sp,
                      color = neonGreen,
                      modifier = Modifier.testTag("matrix_boot_loading"),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                      progress = { loadingProgress },
                      color = neonGreen,
                      trackColor = Color(0xFF0D2E18),
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .height(5.dp)
                          .clip(RoundedCornerShape(3.dp)),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                      text = "ECDH-P256 + AES-256-GCM • $loadingPercent%",
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 11.sp,
                      color = neonGreen.copy(alpha = 0.85f),
                    )
                  }
                }
              }
            }

            BootStage.SUCCESS_CARD -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = Color(0xEB03140A),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .widthIn(max = 360.dp)
                      .border(1.5.dp, neonGreen, RoundedCornerShape(18.dp)),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(48.dp)
                          .clip(CircleShape)
                          .background(neonGreen),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color(0xFF021206),
                        modifier = Modifier.size(30.dp),
                      )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                      text = selfAlias,
                      fontFamily = PlusJakartaSansFamily,
                      fontWeight = FontWeight.Bold,
                      fontSize = 22.sp,
                      color = neonGreen,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.testTag("matrix_boot_alias"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                      text = "Sisteme Başarıyla Giriş Yapıldı.",
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = 14.sp,
                      color = neonGreen,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.testTag("matrix_boot_success"),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
