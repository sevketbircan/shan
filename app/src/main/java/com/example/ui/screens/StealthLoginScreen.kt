package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

@Composable
fun StealthLoginScreen(
  userCode: String,
  prefixSuggestions: List<String>,
  loginError: String?,
  isAuthenticating: Boolean,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  onUserCodeChange: (String) -> Unit,
  onSuggestionSelected: (String) -> Unit,
  onSubmitLogin: (CharArray) -> Unit,
  modifier: Modifier = Modifier,
) {
  var password by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current

  val neonGreen = if (isDarkTheme) Color(0xFF00E64D) else Color(0xFF059669)
  val cardBackground = if (isDarkTheme) Color(0xFF09181A) else MaterialTheme.colorScheme.surface
  val cardBorder = if (isDarkTheme) Color(0xFF1A3A2E) else MaterialTheme.colorScheme.outline
  val pillBackground = if (isDarkTheme) Color(0xFF0B1C22) else MaterialTheme.colorScheme.surfaceContainerHigh

  val triggerLogin = {
    if (userCode.isNotBlank() && password.isNotEmpty() && !isAuthenticating) {
      val chars = password.toCharArray()
      password = ""
      onSubmitLogin(chars)
    }
  }

  val bgBrush = if (isDarkTheme) {
    Brush.verticalGradient(
      colors = listOf(Color(0xFF071117), Color(0xFF040A10), Color(0xFF03070B)),
    )
  } else {
    Brush.verticalGradient(
      colors = listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surfaceContainerLow),
    )
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(bgBrush)
        .systemBarsPadding()
        .imePadding()
        .padding(horizontal = 24.dp),
  ) {
    // Top-right theme toggle button matching screenshot
    IconButton(
      onClick = onToggleTheme,
      modifier =
        Modifier
          .align(Alignment.TopEnd)
          .padding(top = 8.dp)
          .testTag("login_theme_toggle"),
    ) {
      Icon(
        imageVector = if (isDarkTheme) Icons.Rounded.WbSunny else Icons.Rounded.DarkMode,
        contentDescription =
          stringResource(
            id = if (isDarkTheme) R.string.menu_theme_light else R.string.menu_theme_dark,
          ),
        tint = neonGreen,
      )
    }

    Column(
      modifier =
        Modifier
          .align(Alignment.Center)
          .fillMaxWidth()
          .widthIn(max = 420.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Circular Shan emblem with green-gold gradient border ring
      Box(
        modifier =
          Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(
              Brush.sweepGradient(
                colors = listOf(Color(0xFF00E64D), Color(0xFFD6A87C), Color(0xFF00E64D)),
              ),
            )
            .padding(2.5.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.shan_icon_foreground),
          contentDescription = stringResource(id = R.string.cd_shan_emblem),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = stringResource(id = R.string.app_name),
        style = MaterialTheme.typography.headlineMedium.copy(
          fontSize = 28.sp,
          fontWeight = FontWeight.Bold,
        ),
        color = MaterialTheme.colorScheme.onBackground,
      )

      Spacer(modifier = Modifier.height(26.dp))

      // Translucent dark-green bordered login card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBackground,
        tonalElevation = 2.dp,
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, cardBorder, RoundedCornerShape(22.dp)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
        ) {
          OutlinedTextField(
            value = userCode,
            onValueChange = onUserCodeChange,
            placeholder = { Text(stringResource(id = R.string.login_code_label)) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedTextColor = neonGreen,
              unfocusedTextColor = neonGreen,
              cursorColor = neonGreen,
              focusedBorderColor = neonGreen,
              unfocusedBorderColor = cardBorder,
              focusedLeadingIconColor = neonGreen,
            ),
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
              ),
            keyboardActions = KeyboardActions(
              onNext = { focusManager.moveFocus(FocusDirection.Down) },
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("login_code_input"),
          )

          // Silent prefix autocomplete only when >= 2 characters have been typed
          AnimatedVisibility(visible = userCode.trim().length >= 2 && prefixSuggestions.isNotEmpty()) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              prefixSuggestions.forEach { suggestion ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  tonalElevation = 2.dp,
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(12.dp))
                      .clickable { onSuggestionSelected(suggestion) }
                      .testTag("prefix_suggestion_$suggestion"),
                ) {
                  Text(
                    text = suggestion,
                    style = MaterialTheme.typography.labelMedium,
                    color = neonGreen,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            placeholder = { Text(stringResource(id = R.string.login_password_label)) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedTextColor = neonGreen,
              unfocusedTextColor = neonGreen,
              cursorColor = neonGreen,
              focusedBorderColor = neonGreen,
              unfocusedBorderColor = cardBorder,
              focusedLeadingIconColor = neonGreen,
              focusedTrailingIconColor = neonGreen,
            ),
            visualTransformation =
              if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  imageVector =
                    if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = null,
                )
              }
            },
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
              ),
            keyboardActions = KeyboardActions(onDone = { triggerLogin() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
          )

          AnimatedVisibility(visible = !loginError.isNullOrBlank()) {
            Text(
              text = loginError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(top = 10.dp)
                  .testTag("login_error_text"),
            )
          }

          Spacer(modifier = Modifier.height(16.dp))

          Button(
            onClick = triggerLogin,
            enabled = userCode.isNotBlank() && password.isNotEmpty() && !isAuthenticating,
            colors = ButtonDefaults.buttonColors(
              containerColor = neonGreen,
              contentColor = Color(0xFF03190B),
              disabledContainerColor = neonGreen.copy(alpha = 0.55f),
              disabledContentColor = Color(0xFF03190B).copy(alpha = 0.7f),
            ),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("login_submit_button"),
          ) {
            if (isAuthenticating) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF03190B),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(id = R.string.login_submit),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Bottom security summary pill matching screenshot
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = pillBackground,
        modifier =
          Modifier
            .fillMaxWidth()
            .border(0.8.dp, cardBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = neonGreen,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "Şifre kaydedilmez • Ekran görüntüsü engelli • E2EE",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
