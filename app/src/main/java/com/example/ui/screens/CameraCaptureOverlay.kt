package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.MessageType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private data class CapturedMediaPreview(
  val bytes: ByteArray,
  val fileName: String,
  val mimeType: String,
  val type: MessageType,
  val durationSec: Int? = null,
)

@SuppressLint("MissingPermission")
@Composable
fun CameraCaptureOverlay(
  hasAudioPermission: Boolean,
  initialViewOnce: Boolean = false,
  onMediaCapturedAndSend: (
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
    type: MessageType,
    durationSec: Int?,
    isViewOnce: Boolean,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

  var isFrontCamera by remember { mutableStateOf(false) }
  var isFlashOn by remember { mutableStateOf(false) }
  var isRecordingVideo by remember { mutableStateOf(false) }
  var isBusyCapturing by remember { mutableStateOf(false) }
  var isViewOnce by remember(initialViewOnce) { mutableStateOf(initialViewOnce) }
  var recordingSeconds by remember { mutableIntStateOf(0) }
  var previewMedia by remember { mutableStateOf<CapturedMediaPreview?>(null) }
  var activeRecording by remember { mutableStateOf<Recording?>(null) }
  var activeVideoFile by remember { mutableStateOf<File?>(null) }

  val cameraController = remember(context) {
    LifecycleCameraController(context).apply {
      setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.VIDEO_CAPTURE)
      cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    }
  }

  LaunchedEffect(lifecycleOwner, cameraController) {
    cameraController.bindToLifecycle(lifecycleOwner)
  }

  LaunchedEffect(isFrontCamera) {
    cameraController.cameraSelector =
      if (isFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
      else CameraSelector.DEFAULT_BACK_CAMERA
    if (isFrontCamera) {
      isFlashOn = false
      cameraController.enableTorch(false)
    }
  }

  LaunchedEffect(isFlashOn) {
    cameraController.enableTorch(isFlashOn && !isFrontCamera)
    cameraController.imageCaptureFlashMode =
      if (isFlashOn && !isFrontCamera) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
  }

  LaunchedEffect(isRecordingVideo) {
    if (isRecordingVideo) {
      recordingSeconds = 0
      while (isRecordingVideo) {
        delay(1000L)
        recordingSeconds += 1
        if (recordingSeconds >= 45) {
          activeRecording?.stop()
          break
        }
      }
    } else {
      recordingSeconds = 0
    }
  }

  DisposableEffect(cameraController) {
    onDispose {
      runCatching { activeRecording?.stop() }
      runCatching { activeVideoFile?.delete() }
      runCatching { cameraController.enableTorch(false) }
      runCatching { cameraController.unbind() }
    }
  }

  fun capturePhoto() {
    if (isBusyCapturing || isRecordingVideo) return
    isBusyCapturing = true
    val tempPhotoFile = File(context.cacheDir, "shan_photo_${UUID.randomUUID()}.jpg")
    val outputOptions = ImageCapture.OutputFileOptions.Builder(tempPhotoFile).build()
    cameraController.takePicture(
      outputOptions,
      mainExecutor,
      object : ImageCapture.OnImageSavedCallback {
        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
          val bytes = try {
            if (tempPhotoFile.exists()) tempPhotoFile.readBytes() else ByteArray(0)
          } finally {
            runCatching { tempPhotoFile.delete() }
          }
          isBusyCapturing = false
          if (bytes.isNotEmpty()) {
            previewMedia = CapturedMediaPreview(
              bytes = bytes,
              fileName = "shan_${System.currentTimeMillis()}.jpg",
              mimeType = "image/jpeg",
              type = MessageType.IMAGE,
            )
          }
        }

        override fun onError(exception: ImageCaptureException) {
          runCatching { tempPhotoFile.delete() }
          isBusyCapturing = false
        }
      },
    )
  }

  fun startVideoCapture() {
    if (isRecordingVideo || isBusyCapturing) return
    val tempVideoFile = File(context.cacheDir, "shan_video_${UUID.randomUUID()}.mp4")
    activeVideoFile = tempVideoFile
    val outputOptions = FileOutputOptions.Builder(tempVideoFile).build()
    val audioConfig = AudioConfig.create(hasAudioPermission)
    val startMs = System.currentTimeMillis()

    isRecordingVideo = true
    activeRecording = cameraController.startRecording(
      outputOptions,
      audioConfig,
      mainExecutor,
    ) { event ->
      when (event) {
        is VideoRecordEvent.Finalize -> {
          val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
          isRecordingVideo = false
          activeRecording = null
          val bytes = try {
            if (!event.hasError() && tempVideoFile.exists()) tempVideoFile.readBytes()
            else ByteArray(0)
          } finally {
            runCatching { tempVideoFile.delete() }
            activeVideoFile = null
          }
          if (bytes.isNotEmpty()) {
            previewMedia = CapturedMediaPreview(
              bytes = bytes,
              fileName = "shan_video_${System.currentTimeMillis()}.mp4",
              mimeType = "video/mp4",
              type = MessageType.VIDEO,
              durationSec = elapsedSec,
            )
          }
        }
      }
    }
  }

  fun stopVideoCapture() {
    activeRecording?.stop()
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black)
        .systemBarsPadding(),
  ) {
    val currentPreview = previewMedia
    if (currentPreview == null) {
      AndroidView(
        factory = { ctx ->
          PreviewView(ctx).apply {
            controller = cameraController
            scaleType = PreviewView.ScaleType.FILL_CENTER
          }
        },
        modifier = Modifier.fillMaxSize(),
      )

      // Top camera controls
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = {
            if (isRecordingVideo) stopVideoCapture()
            onDismiss()
          },
          modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White)
        }

        if (isRecordingVideo) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFDC2626),
          ) {
            Text(
              text = "REC ${formatVoiceDuration(recordingSeconds)}",
              color = Color.White,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!isFrontCamera) {
            IconButton(
              onClick = { isFlashOn = !isFlashOn },
              modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape),
            ) {
              Icon(
                imageVector = if (isFlashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                contentDescription = "Flaş",
                tint = if (isFlashOn) Color(0xFFFACC15) else Color.White,
              )
            }
          }
          IconButton(
            onClick = { if (!isRecordingVideo) isFrontCamera = !isFrontCamera },
            modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape),
          ) {
            Icon(Icons.Rounded.Cameraswitch, contentDescription = "Kamera Değiştir", tint = Color.White)
          }
        }
      }

      // Bottom shutter button: Tap = Photo, Hold = Video
      Column(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color.Black.copy(alpha = 0.55f),
        ) {
          Text(
            text = stringResource(id = R.string.camera_hint),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Box(
          modifier =
            Modifier
              .size(84.dp)
              .clip(CircleShape)
              .border(
                width = 4.dp,
                color = if (isRecordingVideo) Color(0xFFEF4444) else Color.White,
                shape = CircleShape,
              )
              .padding(7.dp)
              .clip(CircleShape)
              .background(if (isRecordingVideo) Color(0xFFEF4444) else Color.White)
              .pointerInput(hasAudioPermission, isFrontCamera) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  var longPressed = false
                  val holdJob = scope.launch {
                    delay(320L)
                    longPressed = true
                    startVideoCapture()
                  }
                  var releasedNormally = false
                  try {
                    while (true) {
                      val event = awaitPointerEvent()
                      val anyPressed = event.changes.any { it.pressed }
                      if (!anyPressed) {
                        releasedNormally = true
                        break
                      }
                    }
                  } finally {
                    holdJob.cancel()
                    if (longPressed) {
                      stopVideoCapture()
                    } else if (releasedNormally) {
                      capturePhoto()
                    }
                  }
                }
              }
              .testTag("camera_shutter_button"),
          contentAlignment = Alignment.Center,
        ) {
          if (isRecordingVideo) {
            Box(
              modifier =
                Modifier
                  .size(26.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color.White),
            )
          }
        }
      }
    } else {
      // Quick confirmation preview in RAM before encrypting & sending
      if (currentPreview.type == MessageType.IMAGE) {
        val bitmap = remember(currentPreview.bytes) {
          BitmapFactory.decodeByteArray(currentPreview.bytes, 0, currentPreview.bytes.size)
            ?.asImageBitmap()
        }
        if (bitmap != null) {
          Image(
            bitmap = bitmap,
            contentDescription = currentPreview.fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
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
            text = "Video yakalandı (${formatVoiceDuration(currentPreview.durationSec ?: 1)})",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "${formatBytes(currentPreview.bytes.size.toLong())} • RAM'de şifrelenecek",
            color = Color.White.copy(alpha = 0.75f),
            style = MaterialTheme.typography.bodySmall,
          )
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
          modifier = Modifier.testTag("camera_view_once_toggle"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = {
              currentPreview.bytes.fill(0)
              previewMedia = null
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.weight(1f).height(50.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(id = R.string.camera_retake))
          }
          Button(
            onClick = {
              val captured = currentPreview
              val sendViewOnce = isViewOnce
              previewMedia = null
              onMediaCapturedAndSend(
                captured.bytes,
                captured.fileName,
                captured.mimeType,
                captured.type,
                captured.durationSec,
                sendViewOnce,
              )
            },
            modifier = Modifier.weight(1f).height(50.dp).testTag("camera_confirm_send_button"),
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
