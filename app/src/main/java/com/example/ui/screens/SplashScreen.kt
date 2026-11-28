package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.ShanDeepNavy
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  onContinue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(Unit) {
    delay(1_400)
    onContinue()
  }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(ShanDeepNavy)
        .testTag("shan_splash_screen")
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onContinue,
        ),
    contentAlignment = Alignment.Center,
  ) {
    val isPortrait = maxHeight >= maxWidth
    Image(
      painter = painterResource(id = R.drawable.shan_splash_vertical),
      contentDescription = stringResource(id = R.string.cd_splash_art),
      contentScale = if (isPortrait) ContentScale.Crop else ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )
  }
}
