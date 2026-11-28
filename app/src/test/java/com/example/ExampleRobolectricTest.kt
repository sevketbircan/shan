package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.auth.ActiveSession
import com.example.crypto.Base64Codec
import com.example.crypto.P256Ec
import com.example.data.InMemoryMediaVault
import com.example.data.PeerPresence
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.StealthLoginScreen
import com.example.ui.theme.ShanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Shan", context.getString(R.string.app_name))
  }

  @Test
  fun `stealth login hides suggestions below two characters`() {
    var currentCode = ""
    composeTestRule.setContent {
      ShanTheme {
        StealthLoginScreen(
          userCode = currentCode,
          prefixSuggestions = emptyList(),
          loginError = null,
          isAuthenticating = false,
          isDarkTheme = true,
          onToggleTheme = {},
          onUserCodeChange = { currentCode = it },
          onSuggestionSelected = {},
          onSubmitLogin = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("20ss504").assertDoesNotExist()
    composeTestRule.onNodeWithText("20bs230").assertDoesNotExist()
    composeTestRule.onNodeWithTag("login_code_input").performTextInput("2")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("20ss504").assertDoesNotExist()
  }

  @Test
  fun `chat header displays only active user alias and peer strip shows only peer code`() {
    val kpA = P256Ec.generateEphemeralKeyPair()
    val kpB = P256Ec.generateEphemeralKeyPair()
    val session = ActiveSession(
      userCode = "20ss504",
      selfAlias = "Aslı",
      peerCode = "20bs230",
      identityKeyPair = kpA,
      fallbackPeerPublicKeyBytes = Base64Codec.decode(Base64Codec.encode(kpB.publicKeyBytes)),
    )

    composeTestRule.setContent {
      ShanTheme {
        ChatScreen(
          session = session,
          messages = emptyList(),
          peerPresence = PeerPresence(peerCode = "20bs230", isOnline = true, isTypingToMe = true),
          composerText = "",
          replyTarget = null,
          editTarget = null,
          mediaStates = emptyMap(),
          mediaVault = InMemoryMediaVault(),
          mediaUploadProgress = null,
          statusBanner = null,
          isDarkTheme = true,
          isRealtimeConnected = true,
          isSupabaseConfigured = true,
          onComposerTextChange = {},
          onSendMessage = {},
          onCancelReply = {},
          onCancelEdit = {},
          onStartReply = {},
          onStartEdit = {},
          onDeleteMessage = {},
          onToggleReaction = { _, _ -> },
          onRequestLoadMedia = {},
          onMediaSelected = {},
          onSystemPickerActiveChange = {},
          onStartCall = {},
          onToggleTheme = {},
          onClearAllMessages = {},
          onLockSession = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Shan -Aslı").assertIsDisplayed()
    composeTestRule.onNodeWithText("20bs230").assertIsDisplayed()
    composeTestRule.onNodeWithTag("composer_typing_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithText("Şevket").assertDoesNotExist()
  }
}
