package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ChatThemePreset
import com.example.ui.theme.ChatWallpaperStyle

@Composable
fun ChatWallpaperCanvas(
  wallpaperStyle: ChatWallpaperStyle,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val bgColor = MaterialTheme.colorScheme.background

  Box(modifier = modifier.background(bgColor)) {
    if (wallpaperStyle != ChatWallpaperStyle.CLEAN) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        when (wallpaperStyle) {
          ChatWallpaperStyle.CLEAN -> Unit
          ChatWallpaperStyle.DOTS -> {
            val spacing = 28.dp.toPx()
            val radius = 1.4.dp.toPx()
            val dotTint = accentColor.copy(alpha = if (isDarkTheme) 0.14f else 0.12f)
            var y = spacing * 0.5f
            while (y < size.height) {
              var x = spacing * 0.5f
              while (x < size.width) {
                drawCircle(color = dotTint, radius = radius, center = Offset(x, y))
                x += spacing
              }
              y += spacing
            }
          }

          ChatWallpaperStyle.GRID -> {
            val spacing = 36.dp.toPx()
            val lineTint = accentColor.copy(alpha = if (isDarkTheme) 0.08f else 0.07f)
            var x = 0f
            while (x < size.width) {
              drawLine(
                color = lineTint,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
              )
              x += spacing
            }
            var y = 0f
            while (y < size.height) {
              drawLine(
                color = lineTint,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
              )
              y += spacing
            }
          }

          ChatWallpaperStyle.GLOW -> {
            val topGlow = accentColor.copy(alpha = if (isDarkTheme) 0.14f else 0.09f)
            val bottomGlow = accentColor.copy(alpha = if (isDarkTheme) 0.09f else 0.05f)
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(topGlow, Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.15f),
                radius = size.maxDimension * 0.65f,
              ),
            )
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(bottomGlow, Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.82f),
                radius = size.maxDimension * 0.6f,
              ),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatThemeCustomizationSheet(
  isDarkTheme: Boolean,
  selectedTheme: ChatThemePreset,
  selectedWallpaper: ChatWallpaperStyle,
  onToggleDarkTheme: (Boolean) -> Unit,
  onSelectTheme: (ChatThemePreset) -> Unit,
  onSelectWallpaper: (ChatWallpaperStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Palette,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(id = R.string.theme_sheet_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }

      // Live preview card
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.background,
        modifier =
          Modifier
            .fillMaxWidth()
            .height(118.dp)
            .border(
              1.dp,
              MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
              RoundedCornerShape(18.dp),
            ),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          ChatWallpaperCanvas(
            wallpaperStyle = selectedWallpaper,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxSize(),
          )
          Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.align(Alignment.Start),
            ) {
              Text(
                text = "Uçtan uca şifreli kanal aktif",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
            Surface(
              shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp),
              color = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.align(Alignment.End),
            ) {
              Text(
                text = selectedTheme.labelTr,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }
        }
      }

      // Light / Dark appearance mode
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(id = R.string.theme_mode_label),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilterChip(
            selected = isDarkTheme,
            onClick = { if (!isDarkTheme) onToggleDarkTheme(true) },
            label = { Text(stringResource(id = R.string.menu_theme_dark)) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.DarkMode,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.weight(1f).testTag("theme_mode_dark_chip"),
          )
          FilterChip(
            selected = !isDarkTheme,
            onClick = { if (isDarkTheme) onToggleDarkTheme(false) },
            label = { Text(stringResource(id = R.string.menu_theme_light)) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.LightMode,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.weight(1f).testTag("theme_mode_light_chip"),
          )
        }
      }

      // Color palette selector
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(id = R.string.theme_palette_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = selectedTheme.labelTr,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          ChatThemePreset.entries.forEach { preset ->
            val isSelected = preset == selectedTheme
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color =
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    shape = CircleShape,
                  )
                  .padding(4.dp)
                  .clip(CircleShape)
                  .background(preset.swatchColor)
                  .clickable { onSelectTheme(preset) }
                  .testTag("theme_swatch_${preset.key}"),
              contentAlignment = Alignment.Center,
            ) {
              if (isSelected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = preset.labelTr,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }

      // Wallpaper pattern selector
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(id = R.string.theme_wallpaper_label),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ChatWallpaperStyle.entries.forEach { style ->
            val isSelected = style == selectedWallpaper
            FilterChip(
              selected = isSelected,
              onClick = { onSelectWallpaper(style) },
              label = { Text(style.labelTr) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("wallpaper_chip_${style.key}"),
            )
          }
        }
      }
    }
  }
}
