package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.example.data.ChatMessage
import com.example.data.MessageType
import java.nio.charset.StandardCharsets

@Composable
fun InRamImageViewerDialog(
  bytes: ByteArray,
  title: String,
  onDismiss: () -> Unit,
) {
  val bitmap = remember(bytes) {
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
  }
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .systemBarsPadding(),
    ) {
      if (bitmap != null) {
        Image(
          bitmap = bitmap,
          contentDescription = title,
          contentScale = ContentScale.Fit,
          modifier =
            Modifier
              .fillMaxSize()
              .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                  scale = (scale * zoom).coerceIn(1f, 4f)
                  offset = if (scale > 1f) offset + pan else Offset.Zero
                }
              }
              .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
              ),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color.Black.copy(alpha = 0.6f),
        ) {
          Text(
            text = "$title (RAM)",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50)),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White)
        }
      }
    }
  }
}

@OptIn(UnstableApi::class)
@Composable
fun InRamVideoViewerDialog(
  bytes: ByteArray,
  title: String,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val exoPlayer = remember(bytes) {
    val factory = DataSource.Factory { ByteArrayDataSource(bytes) }
    val mediaSource = ProgressiveMediaSource.Factory(factory)
      .createMediaSource(MediaItem.fromUri("memory://shan-ram-video"))
    ExoPlayer.Builder(context).build().apply {
      setMediaSource(mediaSource)
      prepare()
      playWhenReady = true
    }
  }

  DisposableEffect(exoPlayer) {
    onDispose {
      exoPlayer.stop()
      exoPlayer.release()
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .systemBarsPadding(),
    ) {
      AndroidView(
        factory = { ctx ->
          PlayerView(ctx).apply {
            player = exoPlayer
            useController = true
          }
        },
        modifier = Modifier.fillMaxSize(),
      )

      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color.Black.copy(alpha = 0.6f),
        ) {
          Text(
            text = "$title (RAM)",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50)),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White)
        }
      }
    }
  }
}

@Composable
fun InRamFilePreviewDialog(
  message: ChatMessage,
  bytes: ByteArray,
  onDismiss: () -> Unit,
) {
  val meta = message.mediaMeta
  val mime = meta?.mimeType ?: "application/octet-stream"
  val isTextLike = mime.startsWith("text/") ||
    mime.contains("json") ||
    mime.contains("xml") ||
    mime.contains("csv")

  val previewText = remember(bytes, isTextLike) {
    if (!isTextLike) null
    else String(bytes.copyOf(minOf(bytes.size, 32_768)), StandardCharsets.UTF_8)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
    title = { Text(meta?.fileName ?: message.text) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(
          text = "Tür: $mime • Boyut: ${formatBytes(bytes.size.toLong())}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Güvenlik gereği dosya kalıcı depolamaya veya galeriye yazılmaz; yalnızca RAM üzerinde çözülür.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
        if (previewText != null) {
          Spacer(modifier = Modifier.height(12.dp))
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Text(
              text = previewText,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Kapat")
      }
    },
  )
}

@Composable
fun EncryptionInfoDialog(
  selfCode: String,
  peerCode: String,
  fingerprint: String,
  isRealtimeConnected: Boolean,
  isSupabaseConfigured: Boolean,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
    title = { Text("Uçtan Uca Şifreleme") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Protokol: ECDH-P256 + PBKDF2-HMAC-SHA256 + HKDF-SHA256 + AES-256-GCM",
          style = MaterialTheme.typography.bodySmall,
        )
        Text(
          text = "Arama: WebRTC DTLS-SRTP + Şifreli Sinyalleşme",
          style = MaterialTheme.typography.bodySmall,
        )
        Text(
          text = "Otomatik İmha: Tüm mesaj ve medya parçaları 24 saat sonra silinir.",
          style = MaterialTheme.typography.bodySmall,
        )
        Text(
          text = "Katılımcılar: $selfCode ↔ $peerCode",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text =
            "Bağlantı: " +
              when {
                !isSupabaseConfigured -> "Supabase yapılandırılmadı"
                isRealtimeConnected -> "Realtime WebSocket bağlı"
                else -> "Yeniden bağlanıyor..."
              },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(
              text = "Güvenlik Parmak İzi",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = fingerprint,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Tamam")
      }
    },
  )
}

fun formatBytes(bytes: Long): String {
  if (bytes < 1024) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024) return String.format("%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format("%.2f MB", mb)
}
