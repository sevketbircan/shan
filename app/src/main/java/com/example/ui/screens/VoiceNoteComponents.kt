package com.example.ui.screens

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.data.ChatMessage
import com.example.data.MediaLoadState
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import java.util.UUID

class VoiceRecorderController(private val context: Context) {
  private var recorder: MediaRecorder? = null
  private var tempFile: File? = null
  private var startedAtMs: Long = 0L

  val isRecording: Boolean
    get() = recorder != null

  fun start(): Boolean {
    if (recorder != null) return false
    val outFile = File(context.cacheDir, "shan_voice_${UUID.randomUUID()}.m4a")
    val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      MediaRecorder(context)
    } else {
      @Suppress("DEPRECATION")
      MediaRecorder()
    }
    return try {
      mr.setAudioSource(MediaRecorder.AudioSource.MIC)
      mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      mr.setAudioEncodingBitRate(64_000)
      mr.setAudioSamplingRate(44_100)
      mr.setMaxDuration(180_000)
      mr.setOutputFile(outFile.absolutePath)
      mr.prepare()
      mr.start()
      recorder = mr
      tempFile = outFile
      startedAtMs = System.currentTimeMillis()
      true
    } catch (_: Throwable) {
      runCatching { mr.release() }
      runCatching { outFile.delete() }
      recorder = null
      tempFile = null
      false
    }
  }

  /** Stops recording, reads audio bytes into RAM, and immediately removes the temporary file. */
  fun stopAndReadBytes(): Pair<ByteArray, Int>? {
    val mr = recorder ?: return null
    val file = tempFile
    val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
    recorder = null
    tempFile = null

    return try {
      runCatching { mr.stop() }
      runCatching { mr.release() }
      if (elapsedMs < 550L || file == null || !file.exists()) {
        null
      } else {
        val bytes = file.readBytes()
        if (bytes.isEmpty()) null
        else bytes to ((elapsedMs / 1000L).toInt().coerceAtLeast(1))
      }
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { file?.delete() }
    }
  }

  fun cancel() {
    val mr = recorder
    val file = tempFile
    recorder = null
    tempFile = null
    if (mr != null) {
      runCatching { mr.stop() }
      runCatching { mr.release() }
    }
    runCatching { file?.delete() }
  }
}

@OptIn(UnstableApi::class)
@Composable
fun VoiceMessageBubbleCard(
  message: ChatMessage,
  ramBytes: ByteArray?,
  loadState: MediaLoadState,
  onRetryLoad: () -> Unit,
) {
  val context = LocalContext.current
  var isPlaying by remember(message.id) { mutableStateOf(false) }
  var progressFraction by remember(message.id) { mutableFloatStateOf(0f) }
  var currentPositionMs by remember(message.id) { mutableLongStateOf(0L) }
  var playerDurationMs by remember(message.id) {
    mutableLongStateOf(((message.mediaMeta?.durationSec ?: 0) * 1000L))
  }

  val exoPlayer = remember(message.id, ramBytes) {
    if (ramBytes == null) {
      null
    } else {
      val factory = DataSource.Factory { ByteArrayDataSource(ramBytes) }
      val mediaSource = ProgressiveMediaSource.Factory(factory)
        .createMediaSource(MediaItem.fromUri("memory://shan-ram-audio-${message.id}"))
      ExoPlayer.Builder(context).build().apply {
        setMediaSource(mediaSource)
        prepare()
      }
    }
  }

  DisposableEffect(exoPlayer) {
    val listener = object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY && exoPlayer != null && exoPlayer.duration > 0L) {
          playerDurationMs = exoPlayer.duration
        }
        if (playbackState == Player.STATE_ENDED && exoPlayer != null) {
          exoPlayer.pause()
          exoPlayer.seekTo(0L)
          isPlaying = false
          progressFraction = 0f
          currentPositionMs = 0L
        }
      }

      override fun onIsPlayingChanged(playing: Boolean) {
        isPlaying = playing
      }
    }
    exoPlayer?.addListener(listener)
    onDispose {
      exoPlayer?.removeListener(listener)
      exoPlayer?.stop()
      exoPlayer?.release()
    }
  }

  LaunchedEffect(isPlaying, exoPlayer) {
    while (isPlaying && exoPlayer != null) {
      val dur = exoPlayer.duration.takeIf { it > 0L } ?: playerDurationMs.coerceAtLeast(1L)
      val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
      currentPositionMs = pos
      progressFraction = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
      delay(80L)
    }
  }

  val displaySeconds = if (isPlaying || currentPositionMs > 0L) {
    (currentPositionMs / 1000L).toInt()
  } else {
    (playerDurationMs / 1000L).toInt().coerceAtLeast(message.mediaMeta?.durationSec ?: 0)
  }

  Row(
    modifier = Modifier.width(235.dp).padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    when {
      ramBytes == null && loadState == MediaLoadState.ERROR -> {
        IconButton(
          onClick = onRetryLoad,
          modifier =
            Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Tekrar yükle",
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      ramBytes == null -> {
        Box(
          modifier =
            Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        }
      }

      else -> {
        IconButton(
          onClick = {
            val player = exoPlayer ?: return@IconButton
            if (player.isPlaying) {
              player.pause()
            } else {
              if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
              }
              player.play()
            }
          },
          modifier =
            Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Duraklat" else "Oynat",
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        LinearProgressIndicator(
          progress = { progressFraction },
          modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(4.dp)),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = formatVoiceDuration(displaySeconds),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${formatBytes(message.mediaMeta?.sizeBytes ?: 0L)} • RAM ses",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

fun formatVoiceDuration(totalSeconds: Int): String {
  val mins = totalSeconds / 60
  val secs = totalSeconds % 60
  return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}
