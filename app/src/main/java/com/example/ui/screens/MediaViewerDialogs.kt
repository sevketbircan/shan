package com.example.ui.screens

import android.graphics.BitmapFactory
import android.os.Build
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.ui.PendingMediaDraft
import java.nio.charset.StandardCharsets

@Composable
private fun ApplyDialogFlagSecure() {
  val view = LocalView.current
  DisposableEffect(view) {
    val window = (view.parent as? DialogWindowProvider)?.window
    val isEmu = Build.FINGERPRINT.lowercase().let {
      it.startsWith("generic") || it.startsWith("unknown") || it.contains("emulator")
    } || Build.MODEL.lowercase().contains("emulator")
    if (window != null && !isEmu) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    onDispose {}
  }
}

@Composable
fun ViewOnceTogglePill(
  isSelected: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color =
      if (isSelected) MaterialTheme.colorScheme.primary
      else Color.Black.copy(alpha = 0.65f),
    border = BorderStroke(
      width = 1.2.dp,
      color =
        if (isSelected) MaterialTheme.colorScheme.primary
        else Color.White.copy(alpha = 0.5f),
    ),
    modifier = modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick = onToggle),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(
              width = 1.5.dp,
              color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White,
              shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "1",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White,
        )
      }
      Text(
        text = stringResource(id = R.string.view_once_toggle),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White,
      )
      if (isSelected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
fun GalleryMediaPreviewOverlay(
  draft: PendingMediaDraft,
  onSend: (isViewOnce: Boolean) -> Unit,
  onCancel: () -> Unit,
) {
  var isViewOnce by remember(draft) { mutableStateOf(draft.initialViewOnce) }

  Dialog(
    onDismissRequest = onCancel,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    ApplyDialogFlagSecure()
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .systemBarsPadding(),
    ) {
      if (draft.type == MessageType.IMAGE) {
        val bitmap = remember(draft.bytes) {
          BitmapFactory.decodeByteArray(draft.bytes, 0, draft.bytes.size)?.asImageBitmap()
        }
        if (bitmap != null) {
          Image(
            bitmap = bitmap,
            contentDescription = draft.fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(bottom = 120.dp),
          )
        }
      } else {
        Column(
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Rounded.Videocam,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = draft.fileName,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "${formatBytes(draft.bytes.size.toLong())} • RAM'de şifrelenecek",
            color = Color.White.copy(alpha = 0.75f),
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color.Black.copy(alpha = 0.6f),
        ) {
          Text(
            text = stringResource(id = R.string.gallery_preview_title),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
        IconButton(
          onClick = onCancel,
          modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White)
        }
      }

      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ViewOnceTogglePill(
          isSelected = isViewOnce,
          onToggle = { isViewOnce = !isViewOnce },
          modifier = Modifier.testTag("gallery_view_once_toggle"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = onCancel,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.weight(1f).height(50.dp),
          ) {
            Text(stringResource(id = R.string.clear_all_cancel))
          }
          Button(
            onClick = { onSend(isViewOnce) },
            modifier = Modifier.weight(1f).height(50.dp).testTag("gallery_confirm_send_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(id = R.string.camera_send))
          }
        }
      }
    }
  }
}

@Composable
fun InRamImageViewerDialog(
  bytes: ByteArray,
  title: String,
  isViewOnce: Boolean = false,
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
    ApplyDialogFlagSecure()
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
          color =
            if (isViewOnce) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            else Color.Black.copy(alpha = 0.6f),
        ) {
          Text(
            text =
              if (isViewOnce) stringResource(id = R.string.view_once_viewer_badge)
              else "$title (RAM)",
            color = if (isViewOnce) MaterialTheme.colorScheme.onPrimary else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isViewOnce) FontWeight.Bold else FontWeight.Medium,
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

      if (isViewOnce) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.Black.copy(alpha = 0.7f),
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
        ) {
          Text(
            text = stringResource(id = R.string.view_once_viewer_notice),
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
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
  isViewOnce: Boolean = false,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val exoPlayer = remember(bytes) {
    val factory = DataSource.Factory { ByteArrayDataSource(bytes) }
    val mediaSource = ProgressiveMediaSource.Factory(factory)
      .createMediaSource(MediaItem.fromUri("memory://shan-ram-video"))
    ExoPlayer.Builder(context).build().apply {
      setMediaSource(mediaSource)
      repeatMode = Player.REPEAT_MODE_OFF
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
    ApplyDialogFlagSecure()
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
          color =
            if (isViewOnce) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            else Color.Black.copy(alpha = 0.6f),
        ) {
          Text(
            text =
              if (isViewOnce) stringResource(id = R.string.view_once_viewer_badge)
              else "$title (RAM)",
            color = if (isViewOnce) MaterialTheme.colorScheme.onPrimary else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isViewOnce) FontWeight.Bold else FontWeight.Medium,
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

      if (isViewOnce) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.Black.copy(alpha = 0.7f),
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp),
        ) {
          Text(
            text = stringResource(id = R.string.view_once_viewer_notice),
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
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
