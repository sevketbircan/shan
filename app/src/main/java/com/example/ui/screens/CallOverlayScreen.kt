package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.CallPhase
import com.example.data.CallUiState
import com.example.rtc.WebRtcCallManager
import com.example.ui.theme.ShanDeepNavy
import com.example.ui.theme.ShanEmerald
import com.example.ui.theme.ShanErrorRed
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun CallOverlayScreen(
  callState: CallUiState,
  webRtcManager: WebRtcCallManager,
  peerDisplayName: String = callState.peerCode,
  onAcceptCall: () -> Unit,
  onRejectOrHangup: () -> Unit,
  onToggleMic: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onToggleCamera: () -> Unit,
  onSwitchCamera: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var elapsedSeconds by remember(callState.callId, callState.phase) { mutableLongStateOf(0L) }

  LaunchedEffect(callState.phase, callState.startedAtMillis) {
    if (callState.phase == CallPhase.ACTIVE && callState.startedAtMillis != null) {
      while (true) {
        elapsedSeconds = ((System.currentTimeMillis() - callState.startedAtMillis) / 1000L).coerceAtLeast(0L)
        delay(1_000)
      }
    }
  }

  val acceptPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val micOk = grants[Manifest.permission.RECORD_AUDIO] == true
    val camOk = !callState.isVideo || grants[Manifest.permission.CAMERA] == true
    if (micOk && camOk) {
      onAcceptCall()
    } else {
      onRejectOrHangup()
    }
  }

  val phaseLabel = when (callState.phase) {
    CallPhase.OUTGOING_RINGING -> stringResource(id = R.string.call_outgoing)
    CallPhase.INCOMING_RINGING ->
      stringResource(
        id = if (callState.isVideo) R.string.call_incoming_video else R.string.call_incoming_audio,
      )
    CallPhase.CONNECTING -> stringResource(id = R.string.call_connecting)
    CallPhase.ACTIVE -> String.format("%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)
    CallPhase.IDLE -> ""
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ShanDeepNavy)
        .systemBarsPadding()
        .testTag("call_overlay_screen"),
  ) {
    if (callState.isVideo && callState.phase != CallPhase.INCOMING_RINGING) {
      var localView: SurfaceViewRenderer? = remember { null }
      var remoteView: SurfaceViewRenderer? = remember { null }

      AndroidView(
        factory = { ctx ->
          SurfaceViewRenderer(ctx).apply {
            init(webRtcManager.getEglContext(), null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
            remoteView = this
            webRtcManager.attachRenderers(localView, remoteView)
          }
        },
        modifier = Modifier.fillMaxSize(),
      )

      AndroidView(
        factory = { ctx ->
          SurfaceViewRenderer(ctx).apply {
            init(webRtcManager.getEglContext(), null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setMirror(true)
            setZOrderMediaOverlay(true)
            localView = this
            webRtcManager.attachRenderers(localView, remoteView)
          }
        },
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(top = 72.dp, end = 16.dp)
            .size(width = 110.dp, height = 160.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
      )

      DisposableEffect(callState.callId) {
        onDispose {
          webRtcManager.detachRenderers()
          runCatching { localView?.release() }
          runCatching { remoteView?.release() }
        }
      }
    }

    // Top info header (ONLY peer userCode, never real name)
    Column(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .padding(top = 36.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.45f),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = ShanEmerald,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "DTLS-SRTP + P-256",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = peerDisplayName.ifBlank { callState.peerCode },
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = phaseLabel,
        style = MaterialTheme.typography.bodyLarge,
        color = Color(0xFFB8C7DC),
      )
    }

    // Bottom call controls
    Row(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (callState.phase == CallPhase.INCOMING_RINGING) {
        FilledIconButton(
          onClick = onRejectOrHangup,
          colors = IconButtonDefaults.filledIconButtonColors(containerColor = ShanErrorRed),
          modifier = Modifier.size(64.dp).testTag("call_reject_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.CallEnd,
            contentDescription = stringResource(id = R.string.call_reject),
            tint = Color.White,
          )
        }

        FilledIconButton(
          onClick = {
            val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
            val camOk = !callState.isVideo ||
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
              PackageManager.PERMISSION_GRANTED
            if (micOk && camOk) {
              onAcceptCall()
            } else {
              val perms = if (callState.isVideo) {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
              } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
              }
              acceptPermLauncher.launch(perms)
            }
          },
          colors = IconButtonDefaults.filledIconButtonColors(containerColor = ShanEmerald),
          modifier = Modifier.size(64.dp).testTag("call_accept_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = stringResource(id = R.string.call_accept),
            tint = Color.White,
          )
        }
      } else {
        FilledIconButton(
          onClick = onToggleMic,
          colors =
            IconButtonDefaults.filledIconButtonColors(
              containerColor =
                if (callState.isMicMuted) Color.White else Color(0xFF1A2B45),
            ),
          modifier = Modifier.size(54.dp),
        ) {
          Icon(
            imageVector = if (callState.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            contentDescription = stringResource(id = R.string.call_mute),
            tint = if (callState.isMicMuted) ShanDeepNavy else Color.White,
          )
        }

        FilledIconButton(
          onClick = onToggleSpeaker,
          colors =
            IconButtonDefaults.filledIconButtonColors(
              containerColor =
                if (callState.isSpeakerOn) Color.White else Color(0xFF1A2B45),
            ),
          modifier = Modifier.size(54.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = stringResource(id = R.string.call_speaker),
            tint = if (callState.isSpeakerOn) ShanDeepNavy else Color.White,
          )
        }

        if (callState.isVideo) {
          FilledIconButton(
            onClick = onToggleCamera,
            colors =
              IconButtonDefaults.filledIconButtonColors(
                containerColor =
                  if (!callState.isCameraEnabled) Color.White else Color(0xFF1A2B45),
              ),
            modifier = Modifier.size(54.dp),
          ) {
            Icon(
              imageVector =
                if (callState.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
              contentDescription = stringResource(id = R.string.call_camera),
              tint = if (!callState.isCameraEnabled) ShanDeepNavy else Color.White,
            )
          }

          FilledIconButton(
            onClick = onSwitchCamera,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1A2B45)),
            modifier = Modifier.size(54.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Cameraswitch,
              contentDescription = stringResource(id = R.string.call_switch_camera),
              tint = Color.White,
            )
          }
        }

        FilledIconButton(
          onClick = onRejectOrHangup,
          colors = IconButtonDefaults.filledIconButtonColors(containerColor = ShanErrorRed),
          modifier = Modifier.size(62.dp).clip(CircleShape).testTag("call_hangup_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.CallEnd,
            contentDescription = stringResource(id = R.string.call_hangup),
            tint = Color.White,
          )
        }
      }
    }
  }
}
