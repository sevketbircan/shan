package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.CallOverlayScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.MatrixBootScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StealthLoginScreen
import com.example.ui.theme.ShanTheme

@Composable
fun ShanApp(viewModel: ShanViewModel) {
  val stage by viewModel.stage.collectAsStateWithLifecycle()
  val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
  val chatTheme by viewModel.chatTheme.collectAsStateWithLifecycle()
  val wallpaperStyle by viewModel.wallpaperStyle.collectAsStateWithLifecycle()
  val loginCode by viewModel.loginCode.collectAsStateWithLifecycle()
  val prefixSuggestions by viewModel.prefixSuggestions.collectAsStateWithLifecycle()
  val loginError by viewModel.loginError.collectAsStateWithLifecycle()
  val isAuthenticating by viewModel.isAuthenticating.collectAsStateWithLifecycle()
  val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
  val messages by viewModel.messages.collectAsStateWithLifecycle()
  val peerPresence by viewModel.peerPresence.collectAsStateWithLifecycle()
  val composerText by viewModel.composerText.collectAsStateWithLifecycle()
  val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
  val editTarget by viewModel.editTarget.collectAsStateWithLifecycle()
  val mediaStates by viewModel.mediaStates.collectAsStateWithLifecycle()
  val mediaUploadProgress by viewModel.mediaUploadProgress.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val callState by viewModel.callState.collectAsStateWithLifecycle()
  val isRealtimeConnected by viewModel.isRealtimeConnected.collectAsStateWithLifecycle()
  val loveHeartsTrigger by viewModel.loveHeartsTrigger.collectAsStateWithLifecycle()
  val peerNickname by viewModel.peerNickname.collectAsStateWithLifecycle()
  val pendingGalleryDraft by viewModel.pendingMediaDraft.collectAsStateWithLifecycle()
  val readReceiptBanner by viewModel.readReceiptBanner.collectAsStateWithLifecycle()

  // Lock session cleanly if user presses back on Chat/Matrix screen
  BackHandler(enabled = stage == AppStage.CHAT || stage == AppStage.MATRIX_BOOT) {
    if (callState.isOngoing) {
      viewModel.rejectOrHangupCall()
    } else {
      viewModel.lockSession()
    }
  }

  ShanTheme(darkTheme = isDarkTheme, chatTheme = chatTheme) {
    Box(modifier = Modifier.fillMaxSize()) {
      Crossfade(targetState = stage, label = "shan_stage_transition") { currentStage ->
        when (currentStage) {
          AppStage.SPLASH -> {
            SplashScreen(onContinue = viewModel::skipSplash)
          }

          AppStage.LOGIN -> {
            StealthLoginScreen(
              userCode = loginCode,
              prefixSuggestions = prefixSuggestions,
              loginError = loginError,
              isAuthenticating = isAuthenticating,
              isDarkTheme = isDarkTheme,
              onToggleTheme = viewModel::toggleTheme,
              onUserCodeChange = viewModel::onLoginCodeChanged,
              onSuggestionSelected = viewModel::applyPrefixSuggestion,
              onSubmitLogin = viewModel::submitLogin,
            )
          }

          AppStage.MATRIX_BOOT -> {
            MatrixBootScreen(
              selfCode = activeSession?.userCode.orEmpty(),
              selfAlias = activeSession?.selfAlias.orEmpty(),
              fingerprint = activeSession?.safetyFingerprint().orEmpty(),
              onFinished = viewModel::finishMatrixBootEarly,
            )
          }

          AppStage.CHAT -> {
            val session = activeSession
            if (session != null) {
              ChatScreen(
                session = session,
                messages = messages,
                peerPresence = peerPresence,
                composerText = composerText,
                replyTarget = replyTarget,
                editTarget = editTarget,
                mediaStates = mediaStates,
                mediaVault = viewModel.mediaVault,
                mediaUploadProgress = mediaUploadProgress,
                statusBanner = statusBanner,
                readReceiptBanner = readReceiptBanner,
                isDarkTheme = isDarkTheme,
                chatTheme = chatTheme,
                wallpaperStyle = wallpaperStyle,
                loveHeartsTrigger = loveHeartsTrigger,
                peerNickname = peerNickname,
                pendingGalleryDraft = pendingGalleryDraft,
                isRealtimeConnected = isRealtimeConnected,
                isSupabaseConfigured = viewModel.isSupabaseConfigured,
                onComposerTextChange = viewModel::onComposerTextChanged,
                onSendMessage = viewModel::sendOrEditTextMessage,
                onCancelReply = viewModel::cancelReply,
                onCancelEdit = viewModel::cancelEdit,
                onStartReply = viewModel::startReply,
                onStartEdit = viewModel::startEdit,
                onDeleteMessage = viewModel::deleteMessage,
                onToggleReaction = viewModel::toggleReaction,
                onRequestLoadMedia = viewModel::loadMediaIntoRam,
                onMediaSelected = { uri -> viewModel.handlePickedMediaUri(uri, preferViewOnce = false) },
                onMediaSelectedWithOptions = viewModel::handlePickedMediaUri,
                onConfirmGalleryDraft = viewModel::confirmPendingMediaDraft,
                onDiscardGalleryDraft = viewModel::discardPendingMediaDraft,
                onConsumeViewOnce = viewModel::consumeViewOnceMedia,
                onSendCapturedMedia = viewModel::sendCapturedMediaBytes,
                onSendStaticLocation = viewModel::sendStaticLocation,
                onStartLiveLocation = viewModel::startLiveLocationSharing,
                onStopLiveLocation = viewModel::stopLiveLocationSharing,
                onShowMessageBanner = viewModel::showTemporaryBanner,
                onSystemPickerActiveChange = { active -> viewModel.isSystemPickerActive = active },
                onStartCall = viewModel::startOutgoingCall,
                onToggleTheme = viewModel::toggleTheme,
                onSelectChatTheme = viewModel::setChatTheme,
                onSelectWallpaperStyle = viewModel::setWallpaperStyle,
                onSavePeerNickname = viewModel::setPeerNickname,
                onClearAllMessages = viewModel::clearAllMessages,
                onLockSession = viewModel::lockSession,
              )
            }
          }
        }
      }

      if (callState.isOngoing && stage == AppStage.CHAT) {
        CallOverlayScreen(
          callState = callState,
          webRtcManager = viewModel.webRtcManager,
          peerDisplayName = peerNickname.trim().ifEmpty { callState.peerCode },
          onAcceptCall = viewModel::acceptIncomingCall,
          onRejectOrHangup = viewModel::rejectOrHangupCall,
          onToggleMic = viewModel::toggleMicMute,
          onToggleSpeaker = viewModel::toggleSpeaker,
          onToggleCamera = viewModel::toggleCamera,
          onSwitchCamera = viewModel::switchCamera,
        )
      }
    }
  }
}
