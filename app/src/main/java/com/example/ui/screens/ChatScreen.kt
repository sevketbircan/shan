package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.auth.ActiveSession
import com.example.data.ChatMessage
import com.example.data.InMemoryMediaVault
import com.example.data.MediaLoadState
import com.example.data.MessageType
import com.example.data.PeerPresence
import com.example.location.ShanLocationManager
import com.example.notifications.ShanNotificationHelper
import com.example.ui.PendingMediaDraft
import com.example.ui.theme.ChatThemePreset
import com.example.ui.theme.ChatWallpaperStyle
import com.example.ui.theme.ShanTickReadDark
import com.example.ui.theme.ShanTickReadLight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_EMOJIS = listOf("❤️", "👍", "😂", "😮", "😢", "🔥")

private data class ActiveMediaViewer(
  val message: ChatMessage,
  val bytes: ByteArray,
  val isViewOnce: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
  session: ActiveSession,
  messages: List<ChatMessage>,
  peerPresence: PeerPresence,
  composerText: String,
  replyTarget: ChatMessage?,
  editTarget: ChatMessage?,
  mediaStates: Map<String, MediaLoadState>,
  mediaVault: InMemoryMediaVault,
  mediaUploadProgress: String?,
  statusBanner: String?,
  readReceiptBanner: String? = null,
  isDarkTheme: Boolean,
  chatTheme: ChatThemePreset = ChatThemePreset.EMERALD,
  wallpaperStyle: ChatWallpaperStyle = ChatWallpaperStyle.CLEAN,
  loveHeartsTrigger: Long = 0L,
  peerNickname: String = "",
  pendingGalleryDraft: PendingMediaDraft? = null,
  isRealtimeConnected: Boolean,
  isSupabaseConfigured: Boolean,
  onComposerTextChange: (String) -> Unit,
  onSendMessage: () -> Unit,
  onCancelReply: () -> Unit,
  onCancelEdit: () -> Unit,
  onStartReply: (ChatMessage) -> Unit,
  onStartEdit: (ChatMessage) -> Unit,
  onDeleteMessage: (ChatMessage) -> Unit,
  onToggleReaction: (ChatMessage, String) -> Unit,
  onRequestLoadMedia: (ChatMessage) -> Unit,
  onMediaSelected: (Uri) -> Unit,
  onMediaSelectedWithOptions: (Uri, Boolean) -> Unit = { uri, _ -> onMediaSelected(uri) },
  onConfirmGalleryDraft: (Boolean) -> Unit = {},
  onDiscardGalleryDraft: () -> Unit = {},
  onConsumeViewOnce: (ChatMessage) -> Unit = {},
  onSendCapturedMedia: (
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
    type: MessageType,
    durationSec: Int?,
    isViewOnce: Boolean,
  ) -> Unit = { _, _, _, _, _, _ -> },
  onSendStaticLocation: (Double, Double, String, Float?) -> Unit = { _, _, _, _ -> },
  onStartLiveLocation: (Double, Double, String, Float?, Int) -> Unit = { _, _, _, _, _ -> },
  onStopLiveLocation: (String) -> Unit = {},
  onShowMessageBanner: (String) -> Unit = {},
  onSystemPickerActiveChange: (Boolean) -> Unit,
  onStartCall: (Boolean) -> Unit,
  onToggleTheme: () -> Unit,
  onSelectChatTheme: (ChatThemePreset) -> Unit = {},
  onSelectWallpaperStyle: (ChatWallpaperStyle) -> Unit = {},
  onSavePeerNickname: (String) -> Unit = {},
  onClearAllMessages: () -> Unit,
  onLockSession: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val voiceRecorder = remember(context) { VoiceRecorderController(context) }

  var showOverflowMenu by remember { mutableStateOf(false) }
  var showEncryptionDialog by remember { mutableStateOf(false) }
  var showThemeSheet by remember { mutableStateOf(false) }
  var showNicknameDialog by remember { mutableStateOf(false) }
  var showClearAllDialog by remember { mutableStateOf(false) }
  var showAttachmentSheet by remember { mutableStateOf(false) }
  var showLocationSheet by remember { mutableStateOf(false) }
  var attachViewOnceMode by remember { mutableStateOf(false) }
  var showCameraCapture by remember { mutableStateOf(false) }
  var isRecordingVoice by remember { mutableStateOf(false) }
  var voiceSlideCanceled by remember { mutableStateOf(false) }
  var voiceRecordingSeconds by remember { mutableIntStateOf(0) }
  var voiceDragOffsetX by remember { mutableFloatStateOf(0f) }
  var isSearchOpen by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var actionTargetMessage by remember { mutableStateOf<ChatMessage?>(null) }
  var activeViewer by remember { mutableStateOf<ActiveMediaViewer?>(null) }
  var pendingViewOnceMessageId by remember { mutableStateOf<String?>(null) }
  var pendingCallIsVideo by remember { mutableStateOf<Boolean?>(null) }

  val peerDisplayName = remember(peerNickname, peerPresence.peerCode, session.peerCode) {
    peerNickname.trim().ifEmpty { peerPresence.peerCode.ifEmpty { session.peerCode } }
  }
  val voiceTooShortMsg = stringResource(id = R.string.voice_too_short)
  val viewOnceSenderBlockedMsg = stringResource(id = R.string.view_once_sender_blocked)
  val locationPermissionRequiredMsg = stringResource(id = R.string.location_permission_required)

  DisposableEffect(voiceRecorder) {
    onDispose {
      voiceRecorder.cancel()
    }
  }

  LaunchedEffect(isRecordingVoice) {
    if (isRecordingVoice) {
      voiceRecordingSeconds = 0
      while (isRecordingVoice) {
        delay(1000L)
        voiceRecordingSeconds += 1
      }
    } else {
      voiceRecordingSeconds = 0
    }
  }

  val cameraCapturePermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    onSystemPickerActiveChange(false)
    if (grants[Manifest.permission.CAMERA] == true) {
      showCameraCapture = true
    } else {
      onShowMessageBanner("Kamera izni gerekli.")
    }
  }

  val voiceMicPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    onSystemPickerActiveChange(false)
    if (!granted) {
      onShowMessageBanner("Sesli mesaj için mikrofon izni gerekli.")
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    onSystemPickerActiveChange(false)
    val fineOk = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
    val coarseOk = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (fineOk || coarseOk) {
      showLocationSheet = true
    } else {
      onShowMessageBanner(locationPermissionRequiredMsg)
    }
  }

  var notificationPrompted by rememberSaveable { mutableStateOf(false) }
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ ->
    onSystemPickerActiveChange(false)
  }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !notificationPrompted &&
      !ShanNotificationHelper.hasNotificationPermission(context)
    ) {
      notificationPrompted = true
      onSystemPickerActiveChange(true)
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val displayedMessages = remember(messages, isSearchOpen, searchQuery) {
    val q = searchQuery.trim()
    if (!isSearchOpen || q.isEmpty()) {
      messages
    } else {
      messages.filter { msg ->
        !msg.isDeleted && (
          msg.text.contains(q, ignoreCase = true) ||
            (msg.mediaMeta?.fileName?.contains(q, ignoreCase = true) == true)
        )
      }
    }
  }

  val showScrollToBottom by remember(displayedMessages) {
    derivedStateOf {
      val total = displayedMessages.size
      if (total == 0) {
        false
      } else {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: (total - 1)
        lastVisible < total - 2
      }
    }
  }

  val callPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val isVideo = pendingCallIsVideo
    pendingCallIsVideo = null
    if (isVideo != null) {
      val micOk = grants[Manifest.permission.RECORD_AUDIO] == true
      val camOk = !isVideo || grants[Manifest.permission.CAMERA] == true
      if (micOk && camOk) {
        onStartCall(isVideo)
      }
    }
  }

  val launchCallWithPermissions = { isVideo: Boolean ->
    val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED
    val camOk = !isVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
      PackageManager.PERMISSION_GRANTED
    if (micOk && camOk) {
      onStartCall(isVideo)
    } else {
      pendingCallIsVideo = isVideo
      val perms = if (isVideo) {
        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
      } else {
        arrayOf(Manifest.permission.RECORD_AUDIO)
      }
      callPermissionLauncher.launch(perms)
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    onSystemPickerActiveChange(false)
    if (uri != null) {
      onMediaSelectedWithOptions(uri, attachViewOnceMode)
    }
  }

  LaunchedEffect(pendingViewOnceMessageId, mediaStates, messages) {
    val targetId = pendingViewOnceMessageId ?: return@LaunchedEffect
    val msg = messages.firstOrNull { it.id == targetId }
    val state = mediaStates[targetId]
    if (msg == null || msg.isDeleted || msg.isViewOnceOpened) {
      pendingViewOnceMessageId = null
    } else if (state == MediaLoadState.ERROR) {
      pendingViewOnceMessageId = null
      onShowMessageBanner("Tek görüntülük medya yüklenemedi.")
    } else {
      val bytes = mediaVault.get(targetId)
      if (bytes != null) {
        val viewerCopy = bytes.copyOf()
        pendingViewOnceMessageId = null
        activeViewer = ActiveMediaViewer(message = msg, bytes = viewerCopy, isViewOnce = true)
        onConsumeViewOnce(msg)
      }
    }
  }

  val documentPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    onSystemPickerActiveChange(false)
    if (uri != null) {
      onMediaSelected(uri)
    }
  }

  LaunchedEffect(displayedMessages.size, isSearchOpen) {
    if (!isSearchOpen && displayedMessages.isNotEmpty()) {
      listState.animateScrollToItem(displayedMessages.size - 1)
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding(),
      ) {
        TopAppBar(
          title = {
            // ONLY active user's own alias: "Shan -Aslı" or "Shan -Şevket"
            Text(
              text = "Shan -${session.selfAlias}",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("chat_header_title"),
            )
          },
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
          ),
          actions = {
            IconButton(
              onClick = { launchCallWithPermissions(false) },
              modifier = Modifier.testTag("audio_call_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = stringResource(id = R.string.cd_audio_call),
              )
            }
            IconButton(
              onClick = { launchCallWithPermissions(true) },
              modifier = Modifier.testTag("video_call_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = stringResource(id = R.string.cd_video_call),
              )
            }
            Box {
              IconButton(
                onClick = { showOverflowMenu = true },
                modifier = Modifier.testTag("more_menu_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.MoreVert,
                  contentDescription = stringResource(id = R.string.cd_more_options),
                )
              }
              DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { showOverflowMenu = false },
              ) {
                DropdownMenuItem(
                  text = { Text(stringResource(id = R.string.menu_search_messages)) },
                  leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    isSearchOpen = !isSearchOpen
                    if (!isSearchOpen) searchQuery = ""
                  },
                  modifier = Modifier.testTag("menu_search_chat"),
                )
                DropdownMenuItem(
                  text = { Text(stringResource(id = R.string.menu_chat_theme)) },
                  leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    showThemeSheet = true
                  },
                  modifier = Modifier.testTag("menu_chat_theme"),
                )
                DropdownMenuItem(
                  text = { Text(stringResource(id = R.string.menu_peer_nickname)) },
                  leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    showNicknameDialog = true
                  },
                  modifier = Modifier.testTag("menu_peer_nickname"),
                )
                DropdownMenuItem(
                  text = { Text(stringResource(id = R.string.menu_encryption_info)) },
                  leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    showEncryptionDialog = true
                  },
                )
                DropdownMenuItem(
                  text = {
                    Text(
                      text = stringResource(id = R.string.menu_clear_all_messages),
                      color = MaterialTheme.colorScheme.error,
                    )
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.DeleteSweep,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    showClearAllDialog = true
                  },
                  modifier = Modifier.testTag("menu_clear_all"),
                )
                HorizontalDivider()
                DropdownMenuItem(
                  text = { Text(stringResource(id = R.string.menu_lock_session)) },
                  leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onLockSession()
                  },
                )
              }
            }
          },
        )

        // Horizontal status row immediately below header: local peer display name + online/last seen/typing
        PeerStatusStrip(
          displayName = peerDisplayName,
          peerPresence = peerPresence,
          onEditNickname = { showNicknameDialog = true },
          modifier = Modifier.fillMaxWidth().testTag("peer_status_strip"),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding()
          .imePadding()
          .background(MaterialTheme.colorScheme.background),
    ) {
      if (!statusBanner.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = statusBanner,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }

      if (!mediaUploadProgress.isNullOrBlank()) {
        Column(modifier = Modifier.fillMaxWidth()) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          Text(
            text = mediaUploadProgress,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }
      }

      AnimatedVisibility(visible = !readReceiptBanner.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
          modifier = Modifier.fillMaxWidth().testTag("read_receipt_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DoneAll,
              contentDescription = null,
              tint = if (isDarkTheme) ShanTickReadDark else ShanTickReadLight,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = readReceiptBanner.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      AnimatedVisibility(visible = isSearchOpen) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text(stringResource(id = R.string.search_messages_placeholder)) },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  Text(
                    text = "${displayedMessages.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp),
                  )
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.weight(1f).testTag("chat_search_input"),
            )
            IconButton(
              onClick = {
                isSearchOpen = false
                searchQuery = ""
              },
              modifier = Modifier.testTag("close_search_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = stringResource(id = R.string.clear_all_cancel))
            }
          }
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        ChatWallpaperCanvas(
          wallpaperStyle = wallpaperStyle,
          isDarkTheme = isDarkTheme,
          modifier = Modifier.fillMaxSize(),
        )

        if (displayedMessages.isEmpty()) {
          Column(
            modifier = Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = if (isSearchOpen && searchQuery.isNotBlank()) Icons.Rounded.Search else Icons.Rounded.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
              modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text =
                if (isSearchOpen && searchQuery.isNotBlank()) "Eşleşen mesaj bulunamadı"
                else "Uçtan uca şifreli kanal",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                if (isSearchOpen && searchQuery.isNotBlank()) "Farklı bir kelime deneyin."
                else "Mesajlar ve medyalar 24 saat sonra otomatik silinir.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          val messagesById = remember(messages) { messages.associateBy { it.id } }
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(displayedMessages, key = { it.id }) { msg ->
              val isMine = msg.senderCode == session.userCode
              val replyMsg = msg.replyToId?.let { messagesById[it] }
              val mediaLoadState = mediaStates[msg.id] ?: MediaLoadState.NOT_LOADED
              val ramBytes = mediaVault.get(msg.id)

              if (msg.type != MessageType.TEXT && msg.type != MessageType.LOCATION &&
                !msg.isDeleted && !msg.isViewOnce &&
                ramBytes == null && mediaLoadState == MediaLoadState.NOT_LOADED
              ) {
                LaunchedEffect(msg.id) {
                  onRequestLoadMedia(msg)
                }
              }

              ChatMessageBubble(
                message = msg,
                isMine = isMine,
                isDarkTheme = isDarkTheme,
                peerCode = session.peerCode,
                peerDisplayName = peerDisplayName,
                replyMessage = replyMsg,
                mediaLoadState = mediaLoadState,
                ramBytes = ramBytes,
                onLongPress = { actionTargetMessage = msg },
                onStopLiveLocation = onStopLiveLocation,
                onClickMedia = {
                  if (msg.isViewOnce) {
                    if (!msg.isDeleted && !msg.isViewOnceOpened) {
                      if (isMine) {
                        onShowMessageBanner(viewOnceSenderBlockedMsg)
                      } else if (ramBytes != null) {
                        val viewerCopy = ramBytes.copyOf()
                        activeViewer = ActiveMediaViewer(
                          message = msg,
                          bytes = viewerCopy,
                          isViewOnce = true,
                        )
                        onConsumeViewOnce(msg)
                      } else {
                        pendingViewOnceMessageId = msg.id
                        onRequestLoadMedia(msg)
                      }
                    }
                  } else {
                    if (ramBytes != null) {
                      activeViewer = ActiveMediaViewer(
                        message = msg,
                        bytes = ramBytes,
                        isViewOnce = false,
                      )
                    } else {
                      onRequestLoadMedia(msg)
                    }
                  }
                },
                onClickReplyPreview = { targetId ->
                  val idx = displayedMessages.indexOfFirst { it.id == targetId }
                  if (idx >= 0) {
                    scope.launch { listState.animateScrollToItem(idx) }
                  }
                },
              )
            }
          }
        }

        androidx.compose.animation.AnimatedVisibility(
          visible = showScrollToBottom,
          modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
        ) {
          SmallFloatingActionButton(
            onClick = {
              if (displayedMessages.isNotEmpty()) {
                scope.launch { listState.animateScrollToItem(displayedMessages.size - 1) }
              }
            },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.testTag("scroll_to_bottom_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = stringResource(id = R.string.cd_scroll_bottom),
            )
          }
        }
      }

      // Live typing indicator right above composer
      AnimatedVisibility(visible = peerPresence.isTypingToMe) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier =
            Modifier
              .padding(horizontal = 16.dp, vertical = 4.dp)
              .testTag("composer_typing_indicator"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary),
            )
            Text(
              text = "$peerDisplayName yazıyor...",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      // Reply / Edit banner
      AnimatedVisibility(visible = replyTarget != null || editTarget != null) {
        val label = if (editTarget != null) "Mesajı düzenle" else "Yanıtlanıyor"
        val preview = (editTarget ?: replyTarget)?.let {
          when {
            it.isViewOnceOpened -> stringResource(id = R.string.view_once_opened)
            it.isDeleted -> "Silinmiş mesaj"
            it.isViewOnce && it.type == MessageType.VIDEO -> "Tek görüntülük video"
            it.isViewOnce -> "Tek görüntülük fotoğraf"
            it.type == MessageType.LOCATION ->
              if (it.locationPayload?.isLive == true) "Canlı konum" else "Konum"
            else -> it.text
          }
        }.orEmpty()

        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { if (editTarget != null) onCancelEdit() else onCancelReply() }) {
              Icon(Icons.Rounded.Close, contentDescription = "İptal")
            }
          }
        }
      }

      // Voice recording live banner above composer
      AnimatedVisibility(visible = isRecordingVoice) {
        Surface(
          color =
            if (voiceSlideCanceled) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("voice_recording_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444)),
              )
              Text(
                text = formatVoiceDuration(voiceRecordingSeconds),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color =
                  if (voiceSlideCanceled) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Text(
              text =
                if (voiceSlideCanceled) "Bırakınca iptal edilecek"
                else stringResource(id = R.string.voice_recording_hint),
              style = MaterialTheme.typography.labelMedium,
              color =
                if (voiceSlideCanceled) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      val launchCameraWithPermissions = {
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
        if (camOk) {
          showCameraCapture = true
        } else {
          onSystemPickerActiveChange(true)
          val perms = if (micOk) {
            arrayOf(Manifest.permission.CAMERA)
          } else {
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
          }
          cameraCapturePermissionLauncher.launch(perms)
        }
      }

      // WhatsApp-style bottom composer bar: [ Message input ... Attach Camera ] ( Mic / Send )
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        Surface(
          shape = RoundedCornerShape(26.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          tonalElevation = 1.dp,
          modifier =
            Modifier
              .weight(1f)
              .border(
                width = 0.7.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(26.dp),
              ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.Bottom,
          ) {
            TextField(
              value = composerText,
              onValueChange = onComposerTextChange,
              placeholder = {
                Text(
                  text = stringResource(id = R.string.composer_placeholder),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              maxLines = 4,
              colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
              ),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
              keyboardActions = KeyboardActions(onSend = { onSendMessage() }),
              modifier = Modifier.weight(1f).testTag("message_input"),
            )

            IconButton(
              onClick = { showAttachmentSheet = true },
              modifier = Modifier.padding(bottom = 4.dp).testTag("attach_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AttachFile,
                contentDescription = stringResource(id = R.string.cd_pick_file),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(visible = composerText.isBlank()) {
              IconButton(
                onClick = launchCameraWithPermissions,
                modifier = Modifier.padding(bottom = 4.dp).testTag("camera_capture_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PhotoCamera,
                  contentDescription = stringResource(id = R.string.cd_camera_capture),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (composerText.isNotBlank()) {
          IconButton(
            onClick = onSendMessage,
            modifier =
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .testTag("send_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = stringResource(id = R.string.cd_send_message),
              tint = MaterialTheme.colorScheme.onPrimary,
            )
          }
        } else {
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(
                    if (isRecordingVoice) Color(0xFFEF4444)
                    else MaterialTheme.colorScheme.primary,
                  )
                  .pointerInput(Unit) {
                    awaitEachGesture {
                      awaitFirstDown(requireUnconsumed = false)
                      val micOk = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                      ) == PackageManager.PERMISSION_GRANTED
                      if (!micOk) {
                        onSystemPickerActiveChange(true)
                        voiceMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@awaitEachGesture
                      }
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      if (!voiceRecorder.start()) {
                        onShowMessageBanner("Mikrofon başlatılamadı.")
                        return@awaitEachGesture
                      }
                      isRecordingVoice = true
                      voiceSlideCanceled = false
                      voiceDragOffsetX = 0f

                      var releasedNormally = false
                      try {
                        while (true) {
                          val event = awaitPointerEvent()
                          val change = event.changes.firstOrNull()
                          if (change == null || !change.pressed) {
                            releasedNormally = true
                            break
                          }
                          voiceDragOffsetX += (change.position.x - change.previousPosition.x)
                          if (voiceDragOffsetX < -110f) {
                            voiceSlideCanceled = true
                          }
                        }
                      } finally {
                        val wasCanceled = voiceSlideCanceled || !releasedNormally
                        isRecordingVoice = false
                        voiceSlideCanceled = false
                        voiceDragOffsetX = 0f

                        if (wasCanceled) {
                          voiceRecorder.cancel()
                        } else {
                          val result = voiceRecorder.stopAndReadBytes()
                          if (result != null) {
                            val (audioBytes, durSec) = result
                            onSendCapturedMedia(
                              audioBytes,
                              "sesli_mesaj_${System.currentTimeMillis()}.m4a",
                              "audio/mp4",
                              MessageType.AUDIO,
                              durSec,
                              false,
                            )
                          } else {
                            onShowMessageBanner(voiceTooShortMsg)
                          }
                        }
                      }
                    }
                  }
                  .testTag("voice_record_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = stringResource(id = R.string.cd_voice_record),
                tint =
                  if (isRecordingVoice) Color.White
                  else MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }
    }

  // Long-press action sheet on BOTH text bubbles and media cards
  val targetMsg = actionTargetMessage
  if (targetMsg != null) {
    ModalBottomSheet(onDismissRequest = { actionTargetMessage = null }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
      ) {
        if (!targetMsg.isDeleted) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            QUICK_EMOJIS.forEach { emoji ->
              val selected = targetMsg.reactions[session.userCode] == emoji
              Surface(
                shape = CircleShape,
                color =
                  if (selected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier =
                  Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                      onToggleReaction(targetMsg, emoji)
                      actionTargetMessage = null
                    },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(text = emoji, style = MaterialTheme.typography.titleLarge)
                }
              }
            }
          }
          HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
          ListItem(
            headlineContent = { Text(stringResource(id = R.string.action_reply)) },
            leadingContent = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
            modifier = Modifier.clickable {
              onStartReply(targetMsg)
              actionTargetMessage = null
            },
          )
          if (targetMsg.senderCode == session.userCode && targetMsg.type == MessageType.TEXT) {
            ListItem(
              headlineContent = { Text(stringResource(id = R.string.action_edit)) },
              leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
              modifier = Modifier.clickable {
                onStartEdit(targetMsg)
                actionTargetMessage = null
              },
            )
          }
        }
        ListItem(
          headlineContent = {
            Text(
              text = stringResource(id = R.string.action_delete),
              color = MaterialTheme.colorScheme.error,
            )
          },
          leadingContent = {
            Icon(
              imageVector = Icons.Rounded.Delete,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
            )
          },
          modifier = Modifier.clickable {
            onDeleteMessage(targetMsg)
            actionTargetMessage = null
          },
        )
      }
    }
  }

  // RAM-only Media Viewer Dialogs (also handles View-Once with immediate memory wipe on close)
  val currentViewer = activeViewer
  if (currentViewer != null) {
    val dismissViewer = {
      if (currentViewer.isViewOnce) {
        currentViewer.bytes.fill(0)
      }
      activeViewer = null
    }
    when (currentViewer.message.type) {
      MessageType.IMAGE -> InRamImageViewerDialog(
        bytes = currentViewer.bytes,
        title = currentViewer.message.mediaMeta?.fileName ?: "Görsel",
        isViewOnce = currentViewer.isViewOnce,
        onDismiss = dismissViewer,
      )
      MessageType.VIDEO -> InRamVideoViewerDialog(
        bytes = currentViewer.bytes,
        title = currentViewer.message.mediaMeta?.fileName ?: "Video",
        isViewOnce = currentViewer.isViewOnce,
        onDismiss = dismissViewer,
      )
      MessageType.FILE -> InRamFilePreviewDialog(
        message = currentViewer.message,
        bytes = currentViewer.bytes,
        onDismiss = dismissViewer,
      )
      MessageType.TEXT, MessageType.AUDIO, MessageType.LOCATION -> dismissViewer()
    }
  }

  if (showEncryptionDialog) {
    EncryptionInfoDialog(
      selfCode = session.userCode,
      peerCode = session.peerCode,
      fingerprint = session.safetyFingerprint(),
      isRealtimeConnected = isRealtimeConnected,
      isSupabaseConfigured = isSupabaseConfigured,
      onDismiss = { showEncryptionDialog = false },
    )
  }

  if (showAttachmentSheet) {
    ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color =
            if (attachViewOnceMode) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable { attachViewOnceMode = !attachViewOnceMode }
              .testTag("attachment_view_once_switch"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            ViewOnceCircleBadge(
              isOpened = false,
              tint =
                if (attachViewOnceMode) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.view_once_sheet_label),
                style = MaterialTheme.typography.titleSmall,
                color =
                  if (attachViewOnceMode) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(id = R.string.view_once_sheet_desc),
                style = MaterialTheme.typography.bodySmall,
                color =
                  if (attachViewOnceMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = attachViewOnceMode,
              onCheckedChange = { attachViewOnceMode = it },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          AttachmentOptionItem(
            icon = Icons.Rounded.Image,
            label = "Galeri",
            containerColor = Color(0xFF8B5CF6),
            onClick = {
              showAttachmentSheet = false
              onSystemPickerActiveChange(true)
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
              )
            },
            modifier = Modifier.testTag("pick_media_button"),
          )
          AttachmentOptionItem(
            icon = Icons.Rounded.PhotoCamera,
            label = "Kamera",
            containerColor = Color(0xFFEC4899),
            onClick = {
              showAttachmentSheet = false
              val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
              val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
              if (camOk) {
                showCameraCapture = true
              } else {
                onSystemPickerActiveChange(true)
                val perms = if (micOk) {
                  arrayOf(Manifest.permission.CAMERA)
                } else {
                  arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                }
                cameraCapturePermissionLauncher.launch(perms)
              }
            },
            modifier = Modifier.testTag("sheet_camera_button"),
          )
          AttachmentOptionItem(
            icon = Icons.Rounded.Description,
            label = "Belge",
            containerColor = Color(0xFF0EA5E9),
            onClick = {
              showAttachmentSheet = false
              onSystemPickerActiveChange(true)
              documentPickerLauncher.launch(arrayOf("*/*"))
            },
            modifier = Modifier.testTag("pick_file_button"),
          )
          AttachmentOptionItem(
            icon = Icons.Rounded.LocationOn,
            label = "Konum",
            containerColor = Color(0xFF10B981),
            onClick = {
              showAttachmentSheet = false
              if (ShanLocationManager.hasLocationPermission(context)) {
                showLocationSheet = true
              } else {
                onSystemPickerActiveChange(true)
                locationPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  ),
                )
              }
            },
            modifier = Modifier.testTag("pick_location_button"),
          )
        }
      }
    }
  }

  if (showLocationSheet) {
    LocationPickerSheet(
      isDarkTheme = isDarkTheme,
      onSendStaticLocation = { loc, addr ->
        showLocationSheet = false
        onSendStaticLocation(loc.latitude, loc.longitude, addr, loc.accuracyMeters)
      },
      onStartLiveLocation = { loc, addr, mins ->
        showLocationSheet = false
        onStartLiveLocation(loc.latitude, loc.longitude, addr, loc.accuracyMeters, mins)
      },
      onDismiss = { showLocationSheet = false },
    )
  }

  if (showThemeSheet) {
    ChatThemeCustomizationSheet(
      isDarkTheme = isDarkTheme,
      selectedTheme = chatTheme,
      selectedWallpaper = wallpaperStyle,
      onToggleDarkTheme = { desiredDark ->
        if (desiredDark != isDarkTheme) {
          onToggleTheme()
        }
      },
      onSelectTheme = onSelectChatTheme,
      onSelectWallpaper = onSelectWallpaperStyle,
      onDismiss = { showThemeSheet = false },
    )
  }

  if (showClearAllDialog) {
    AlertDialog(
      onDismissRequest = { showClearAllDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.DeleteSweep,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text(stringResource(id = R.string.clear_all_dialog_title)) },
      text = { Text(stringResource(id = R.string.clear_all_dialog_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showClearAllDialog = false
            onClearAllMessages()
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_clear_all_button"),
        ) {
          Text(stringResource(id = R.string.clear_all_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearAllDialog = false }) {
          Text(stringResource(id = R.string.clear_all_cancel))
        }
      },
    )
  }

  if (showNicknameDialog) {
    var nicknameDraft by remember(showNicknameDialog, peerNickname) {
      mutableStateOf(peerNickname)
    }
    AlertDialog(
      onDismissRequest = { showNicknameDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.Edit,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text(stringResource(id = R.string.nickname_dialog_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = stringResource(id = R.string.nickname_dialog_helper),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = nicknameDraft,
            onValueChange = { input ->
              if (input.length <= 28) {
                nicknameDraft = input
              }
            },
            placeholder = { Text(stringResource(id = R.string.nickname_dialog_hint)) },
            singleLine = true,
            trailingIcon = {
              if (nicknameDraft.isNotEmpty()) {
                IconButton(onClick = { nicknameDraft = "" }) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.clear_all_cancel),
                  )
                }
              }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
              onDone = {
                onSavePeerNickname(nicknameDraft)
                showNicknameDialog = false
              },
            ),
            modifier = Modifier.fillMaxWidth().testTag("peer_nickname_input"),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onSavePeerNickname(nicknameDraft)
            showNicknameDialog = false
          },
          modifier = Modifier.testTag("save_nickname_button"),
        ) {
          Text(stringResource(id = R.string.nickname_save))
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (peerNickname.isNotBlank() || nicknameDraft.isNotBlank()) {
            TextButton(
              onClick = {
                onSavePeerNickname("")
                showNicknameDialog = false
              },
              modifier = Modifier.testTag("reset_nickname_button"),
            ) {
              Text(stringResource(id = R.string.nickname_reset))
            }
          }
          TextButton(onClick = { showNicknameDialog = false }) {
            Text(stringResource(id = R.string.clear_all_cancel))
          }
        }
      },
    )
  }

    if (showCameraCapture) {
      val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
      BackHandler { showCameraCapture = false }
      CameraCaptureOverlay(
        hasAudioPermission = hasMic,
        initialViewOnce = attachViewOnceMode,
        onMediaCapturedAndSend = { bytes, fileName, mimeType, type, durationSec, isViewOnce ->
          showCameraCapture = false
          attachViewOnceMode = false
          onSendCapturedMedia(bytes, fileName, mimeType, type, durationSec, isViewOnce)
        },
        onDismiss = { showCameraCapture = false },
      )
    }

    if (pendingGalleryDraft != null) {
      BackHandler { onDiscardGalleryDraft() }
      GalleryMediaPreviewOverlay(
        draft = pendingGalleryDraft,
        onSend = { isViewOnce ->
          attachViewOnceMode = false
          onConfirmGalleryDraft(isViewOnce)
        },
        onCancel = onDiscardGalleryDraft,
      )
    }

    LoveHeartsOverlay(
      triggerId = loveHeartsTrigger,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun PeerStatusStrip(
  displayName: String,
  peerPresence: PeerPresence,
  onEditNickname: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusText = when {
    peerPresence.isTypingToMe -> stringResource(id = R.string.status_typing)
    peerPresence.isOnline -> stringResource(id = R.string.status_online)
    peerPresence.lastSeenAtMillis != null ->
      stringResource(id = R.string.status_last_seen, formatTime(peerPresence.lastSeenAtMillis))
    else -> stringResource(id = R.string.status_offline)
  }
  val dotColor = when {
    peerPresence.isTypingToMe || peerPresence.isOnline -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
  }

  Row(
    modifier =
      modifier
        .clickable(onClick = onEditNickname)
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = displayName,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.primary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Icon(
      imageVector = Icons.Rounded.Edit,
      contentDescription = stringResource(id = R.string.cd_edit_nickname),
      tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
      modifier = Modifier.size(13.dp),
    )
    Box(
      modifier =
        Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(dotColor),
    )
    Text(
      text = statusText,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.primary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
  message: ChatMessage,
  isMine: Boolean,
  isDarkTheme: Boolean = false,
  peerCode: String,
  peerDisplayName: String,
  replyMessage: ChatMessage?,
  mediaLoadState: MediaLoadState,
  ramBytes: ByteArray?,
  onLongPress: () -> Unit,
  onStopLiveLocation: (String) -> Unit = {},
  onClickMedia: () -> Unit,
  onClickReplyPreview: (String) -> Unit,
) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val bubbleColor =
    if (isMine) MaterialTheme.colorScheme.tertiary
    else MaterialTheme.colorScheme.secondaryContainer
  val align = if (isMine) Alignment.End else Alignment.Start

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = align,
  ) {
    Surface(
      shape =
        RoundedCornerShape(
          topStart = 18.dp,
          topEnd = 18.dp,
          bottomStart = if (isMine) 18.dp else 4.dp,
          bottomEnd = if (isMine) 4.dp else 18.dp,
        ),
      color = bubbleColor,
      tonalElevation = 1.dp,
      modifier =
        Modifier
          .widthIn(max = 300.dp)
          .clip(
            RoundedCornerShape(
              topStart = 18.dp,
              topEnd = 18.dp,
              bottomStart = if (isMine) 18.dp else 4.dp,
              bottomEnd = if (isMine) 4.dp else 18.dp,
            ),
          )
          .combinedClickable(
            onClick = {
              if (message.type != MessageType.TEXT && message.type != MessageType.LOCATION && !message.isDeleted) {
                onClickMedia()
              }
            },
            onLongClick = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onLongPress()
            },
          )
          .testTag("message_bubble_${message.id}"),
    ) {
      Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
        if (replyMessage != null && !message.isDeleted) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onClickReplyPreview(replyMessage.id) },
          ) {
            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
              Box(
                modifier =
                  Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = if (replyMessage.senderCode == peerCode) peerDisplayName else replyMessage.senderCode,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = when {
                    replyMessage.isViewOnceOpened -> stringResource(id = R.string.view_once_opened)
                    replyMessage.isDeleted -> "Silinmiş mesaj"
                    replyMessage.isViewOnce && replyMessage.type == MessageType.VIDEO -> "Tek görüntülük video"
                    replyMessage.isViewOnce -> "Tek görüntülük fotoğraf"
                    replyMessage.type == MessageType.LOCATION ->
                      if (replyMessage.locationPayload?.isLive == true) "Canlı konum" else "Konum"
                    else -> replyMessage.text
                  },
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        if (message.isViewOnceOpened) {
          ViewOnceOpenedCard(isVideo = message.type == MessageType.VIDEO)
        } else if (message.isDeleted) {
          Text(
            text = stringResource(id = R.string.message_deleted),
            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else if (message.isViewOnce && (message.type == MessageType.IMAGE || message.type == MessageType.VIDEO)) {
          ViewOnceSealedCard(
            isVideo = message.type == MessageType.VIDEO,
            isMine = isMine,
            loadState = mediaLoadState,
          )
        } else {
          when (message.type) {
            MessageType.TEXT -> {
              Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            MessageType.IMAGE -> {
              InRamImageCard(
                message = message,
                ramBytes = ramBytes,
                loadState = mediaLoadState,
              )
            }

            MessageType.VIDEO -> {
              MediaAttachmentCard(
                icon = Icons.Rounded.PlayCircle,
                title = message.mediaMeta?.fileName ?: "Video",
                subtitle = "${formatBytes(message.mediaMeta?.sizeBytes ?: 0L)} • RAM video",
                loadState = mediaLoadState,
                isReady = ramBytes != null,
              )
            }

            MessageType.AUDIO -> {
              VoiceMessageBubbleCard(
                message = message,
                ramBytes = ramBytes,
                loadState = mediaLoadState,
                onRetryLoad = onClickMedia,
              )
            }

            MessageType.FILE -> {
              MediaAttachmentCard(
                icon = Icons.Rounded.Description,
                title = message.mediaMeta?.fileName ?: message.text,
                subtitle = "${formatBytes(message.mediaMeta?.sizeBytes ?: 0L)} • RAM dosya",
                loadState = mediaLoadState,
                isReady = ramBytes != null,
              )
            }

            MessageType.LOCATION -> {
              val payload = message.locationPayload
              if (payload != null) {
                LocationMessageBubbleCard(
                  location = payload,
                  isMine = isMine,
                  isDarkTheme = isDarkTheme,
                  onOpenGoogleMaps = {
                    ShanLocationManager.openInGoogleMaps(
                      context = context,
                      latitude = payload.latitude,
                      longitude = payload.longitude,
                      label = payload.address,
                    )
                  },
                  onStopLiveSharing = { onStopLiveLocation(message.id) },
                )
              } else {
                Text(
                  text = message.text,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.align(Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (message.editedAtMillis != null && !message.isDeleted) {
            Text(
              text = stringResource(id = R.string.message_edited),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = formatTime(message.createdAtMillis),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isMine && (!message.isDeleted || message.isViewOnceOpened)) {
            val tickReadColor = if (isDarkTheme) ShanTickReadDark else ShanTickReadLight
            val mutedTickColor = MaterialTheme.colorScheme.onSurfaceVariant
            when {
              message.isLocalPending -> {
                Icon(
                  imageVector = Icons.Rounded.Schedule,
                  contentDescription = stringResource(id = R.string.cd_receipt_sending),
                  tint = mutedTickColor.copy(alpha = 0.72f),
                  modifier = Modifier.size(14.dp).testTag("message_tick_sending_${message.id}"),
                )
              }
              message.readAtMillis != null || message.isViewOnceOpened -> {
                Icon(
                  imageVector = Icons.Rounded.DoneAll,
                  contentDescription = stringResource(id = R.string.cd_receipt_read),
                  tint = tickReadColor,
                  modifier = Modifier.size(16.dp).testTag("message_tick_read_${message.id}"),
                )
              }
              message.deliveredAtMillis != null -> {
                Icon(
                  imageVector = Icons.Rounded.DoneAll,
                  contentDescription = stringResource(id = R.string.cd_receipt_delivered),
                  tint = mutedTickColor.copy(alpha = 0.9f),
                  modifier = Modifier.size(16.dp).testTag("message_tick_delivered_${message.id}"),
                )
              }
              else -> {
                Icon(
                  imageVector = Icons.Rounded.Done,
                  contentDescription = stringResource(id = R.string.cd_receipt_sent),
                  tint = mutedTickColor.copy(alpha = 0.75f),
                  modifier = Modifier.size(15.dp).testTag("message_tick_sent_${message.id}"),
                )
              }
            }
          }
        }
      }
    }

    if (message.reactions.isNotEmpty() && !message.isDeleted) {
      Row(
        modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        message.reactions.values.distinct().forEach { emoji ->
          val count = message.reactions.values.count { it == emoji }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.border(
              0.5.dp,
              MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
              RoundedCornerShape(10.dp),
            ),
          ) {
            Text(
              text = if (count > 1) "$emoji $count" else emoji,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InRamImageCard(
  message: ChatMessage,
  ramBytes: ByteArray?,
  loadState: MediaLoadState,
) {
  val bitmap = remember(ramBytes) {
    if (ramBytes != null) {
      BitmapFactory.decodeByteArray(ramBytes, 0, ramBytes.size)?.asImageBitmap()
    } else {
      null
    }
  }

  if (bitmap != null) {
    Image(
      bitmap = bitmap,
      contentDescription = message.mediaMeta?.fileName ?: "Şifreli fotoğraf",
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .fillMaxWidth()
          .height(190.dp)
          .clip(RoundedCornerShape(12.dp)),
    )
  } else {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(130.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
      contentAlignment = Alignment.Center,
    ) {
      when (loadState) {
        MediaLoadState.LOADING -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
        MediaLoadState.ERROR -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Rounded.Refresh, contentDescription = null)
          Text("RAM'e yüklemek için dokun", style = MaterialTheme.typography.labelSmall)
        }
        else -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
      }
    }
  }
}

@Composable
private fun MediaAttachmentCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  loadState: MediaLoadState,
  isReady: Boolean,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f))
        .padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!isReady && loadState == MediaLoadState.LOADING) {
      CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
    } else {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(30.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = if (loadState == MediaLoadState.ERROR) "Tekrar dene" else subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun AttachmentOptionItem(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  containerColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier.size(56.dp).clip(CircleShape).background(containerColor),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = Color.White,
        modifier = Modifier.size(26.dp),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun ViewOnceCircleBadge(
  isOpened: Boolean,
  tint: Color,
) {
  Box(
    modifier =
      Modifier
        .size(28.dp)
        .clip(CircleShape)
        .background(if (isOpened) Color.Transparent else tint.copy(alpha = 0.14f))
        .border(
          width = 1.6.dp,
          color = if (isOpened) tint.copy(alpha = 0.45f) else tint,
          shape = CircleShape,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = if (isOpened) "✓" else "1",
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = if (isOpened) tint.copy(alpha = 0.65f) else tint,
    )
  }
}

@Composable
private fun ViewOnceSealedCard(
  isVideo: Boolean,
  isMine: Boolean,
  loadState: MediaLoadState,
) {
  val accent = MaterialTheme.colorScheme.primary
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.38f))
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!isMine && loadState == MediaLoadState.LOADING) {
      CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.2.dp)
    } else {
      ViewOnceCircleBadge(isOpened = false, tint = accent)
    }
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.PhotoCamera,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = stringResource(id = if (isVideo) R.string.view_once_video else R.string.view_once_photo),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Text(
        text = when {
          isMine -> stringResource(id = R.string.view_once_sent)
          loadState == MediaLoadState.LOADING -> stringResource(id = R.string.view_once_loading)
          loadState == MediaLoadState.ERROR -> "Yüklenemedi • Tekrar dene"
          else -> stringResource(id = R.string.view_once_tap_to_view)
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ViewOnceOpenedCard(isVideo: Boolean) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    modifier =
      Modifier
        .clip(RoundedCornerShape(10.dp))
        .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ViewOnceCircleBadge(isOpened = true, tint = muted)
    Icon(
      imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.PhotoCamera,
      contentDescription = null,
      tint = muted.copy(alpha = 0.7f),
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = stringResource(id = R.string.view_once_opened),
      style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
      color = muted,
    )
  }
}

private fun formatTime(millis: Long): String {
  val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
  return sdf.format(Date(millis))
}
