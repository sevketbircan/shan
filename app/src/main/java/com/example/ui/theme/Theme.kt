package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class ChatThemePreset(
  val key: String,
  val labelTr: String,
  val swatchColor: Color,
) {
  EMERALD("emerald", "Zümrüt Yeşili", Color(0xFF10B981)),
  OCEAN("ocean", "Okyanus Mavisi", Color(0xFF0EA5E9)),
  AMETHYST("amethyst", "Ametist Moru", Color(0xFFA855F7)),
  AMBER("amber", "Altın Kehribar", Color(0xFFF59E0B)),
  ROSE("rose", "Yakut Gülü", Color(0xFFF43F5E)),
  GRAPHITE("graphite", "Gece Grafiti", Color(0xFF94A3B8)),
  ;

  companion object {
    fun fromKey(key: String?): ChatThemePreset =
      entries.firstOrNull { it.key == key } ?: EMERALD
  }
}

enum class ChatWallpaperStyle(
  val key: String,
  val labelTr: String,
) {
  CLEAN("clean", "Sade"),
  DOTS("dots", "Matris Nokta"),
  GRID("grid", "Kripto Izgara"),
  GLOW("glow", "Yumuşak Işıltı"),
  ;

  companion object {
    fun fromKey(key: String?): ChatWallpaperStyle =
      entries.firstOrNull { it.key == key } ?: CLEAN
  }
}

private val ShanDarkEmerald =
  darkColorScheme(
    primary = ShanEmeraldBright,
    onPrimary = ShanDeepNavy,
    primaryContainer = ShanEmeraldContainer,
    onPrimaryContainer = ShanDarkTextPrimary,
    secondary = ShanGoldAccent,
    onSecondary = ShanDeepNavy,
    secondaryContainer = ShanBubbleIncomingDark,
    onSecondaryContainer = ShanDarkTextPrimary,
    tertiary = ShanBubbleOutgoingDark,
    onTertiary = ShanDarkTextPrimary,
    background = ShanDeepNavy,
    onBackground = ShanDarkTextPrimary,
    surface = ShanDarkSurface,
    onSurface = ShanDarkTextPrimary,
    surfaceVariant = ShanDarkSurfaceHigh,
    onSurfaceVariant = ShanDarkTextSecondary,
    surfaceContainerLow = ShanDarkSurface,
    surfaceContainer = ShanDarkSurfaceHigh,
    surfaceContainerHigh = ShanDarkSurfaceHighest,
    outline = ShanDarkOutline,
    error = ShanErrorRed,
    onError = Color.White,
    errorContainer = ShanErrorContainerDark,
    onErrorContainer = Color(0xFFFCA5A5),
  )

private val ShanLightEmerald =
  lightColorScheme(
    primary = ShanEmeraldLight,
    onPrimary = Color.White,
    primaryContainer = ShanEmeraldContainerLight,
    onPrimaryContainer = ShanLightTextPrimary,
    secondary = ShanGoldAccent,
    onSecondary = Color.White,
    secondaryContainer = ShanBubbleIncomingLight,
    onSecondaryContainer = ShanLightTextPrimary,
    tertiary = ShanBubbleOutgoingLight,
    onTertiary = ShanLightTextPrimary,
    background = ShanLightBackground,
    onBackground = ShanLightTextPrimary,
    surface = ShanLightSurface,
    onSurface = ShanLightTextPrimary,
    surfaceVariant = ShanLightSurfaceHigh,
    onSurfaceVariant = ShanLightTextSecondary,
    surfaceContainerLow = ShanLightSurface,
    surfaceContainer = ShanLightSurfaceHigh,
    surfaceContainerHigh = ShanLightSurfaceHighest,
    outline = ShanLightOutline,
    error = ShanErrorRed,
    onError = Color.White,
    errorContainer = ShanErrorContainerLight,
    onErrorContainer = Color(0xFF991B1B),
  )

private fun buildPresetDarkScheme(preset: ChatThemePreset): ColorScheme =
  when (preset) {
    ChatThemePreset.EMERALD -> ShanDarkEmerald
    ChatThemePreset.OCEAN ->
      darkColorScheme(
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF02131F),
        primaryContainer = Color(0xFF0C4A6E),
        onPrimaryContainer = Color(0xFFE0F2FE),
        secondary = Color(0xFF7DD3FC),
        onSecondary = Color(0xFF02131F),
        secondaryContainer = Color(0xFF102238),
        onSecondaryContainer = ShanDarkTextPrimary,
        tertiary = Color(0xFF0D3E5E),
        onTertiary = ShanDarkTextPrimary,
        background = Color(0xFF020B17),
        onBackground = ShanDarkTextPrimary,
        surface = Color(0xFF071526),
        onSurface = ShanDarkTextPrimary,
        surfaceVariant = Color(0xFF0F223A),
        onSurfaceVariant = Color(0xFF93B0CE),
        surfaceContainerLow = Color(0xFF071526),
        surfaceContainer = Color(0xFF0F223A),
        surfaceContainerHigh = Color(0xFF162F4F),
        outline = Color(0xFF234166),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerDark,
        onErrorContainer = Color(0xFFFCA5A5),
      )

    ChatThemePreset.AMETHYST ->
      darkColorScheme(
        primary = Color(0xFFC084FC),
        onPrimary = Color(0xFF1B0633),
        primaryContainer = Color(0xFF4C1D95),
        onPrimaryContainer = Color(0xFFF3E8FF),
        secondary = Color(0xFFE879F9),
        onSecondary = Color(0xFF1B0633),
        secondaryContainer = Color(0xFF1A122E),
        onSecondaryContainer = Color(0xFFF3ECFF),
        tertiary = Color(0xFF3A1B66),
        onTertiary = Color(0xFFF5EEFF),
        background = Color(0xFF080512),
        onBackground = Color(0xFFF3ECFF),
        surface = Color(0xFF110A22),
        onSurface = Color(0xFFF3ECFF),
        surfaceVariant = Color(0xFF1B1233),
        onSurfaceVariant = Color(0xFFB5A3D4),
        surfaceContainerLow = Color(0xFF110A22),
        surfaceContainer = Color(0xFF1B1233),
        surfaceContainerHigh = Color(0xFF281B4A),
        outline = Color(0xFF3D2A6B),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerDark,
        onErrorContainer = Color(0xFFFCA5A5),
      )

    ChatThemePreset.AMBER ->
      darkColorScheme(
        primary = Color(0xFFFBBF24),
        onPrimary = Color(0xFF241402),
        primaryContainer = Color(0xFF78350F),
        onPrimaryContainer = Color(0xFFFEF3C7),
        secondary = Color(0xFFF59E0B),
        onSecondary = Color(0xFF241402),
        secondaryContainer = Color(0xFF21180E),
        onSecondaryContainer = Color(0xFFFAF2E4),
        tertiary = Color(0xFF4A2E0B),
        onTertiary = Color(0xFFFEF6E7),
        background = Color(0xFF0D0803),
        onBackground = Color(0xFFFAF2E4),
        surface = Color(0xFF171007),
        onSurface = Color(0xFFFAF2E4),
        surfaceVariant = Color(0xFF24190C),
        onSurfaceVariant = Color(0xFFC9B493),
        surfaceContainerLow = Color(0xFF171007),
        surfaceContainer = Color(0xFF24190C),
        surfaceContainerHigh = Color(0xFF332412),
        outline = Color(0xFF4D371B),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerDark,
        onErrorContainer = Color(0xFFFCA5A5),
      )

    ChatThemePreset.ROSE ->
      darkColorScheme(
        primary = Color(0xFFFB7185),
        onPrimary = Color(0xFF2B050E),
        primaryContainer = Color(0xFF881337),
        onPrimaryContainer = Color(0xFFFFE4E6),
        secondary = Color(0xFFFDA4AF),
        onSecondary = Color(0xFF2B050E),
        secondaryContainer = Color(0xFF241118),
        onSecondaryContainer = Color(0xFFFCEEF2),
        tertiary = Color(0xFF52162A),
        onTertiary = Color(0xFFFDF0F3),
        background = Color(0xFF100509),
        onBackground = Color(0xFFFCEEF2),
        surface = Color(0xFF1A0910),
        onSurface = Color(0xFFFCEEF2),
        surfaceVariant = Color(0xFF28101A),
        onSurfaceVariant = Color(0xFFD1A3B2),
        surfaceContainerLow = Color(0xFF1A0910),
        surfaceContainer = Color(0xFF28101A),
        surfaceContainerHigh = Color(0xFF381825),
        outline = Color(0xFF542538),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerDark,
        onErrorContainer = Color(0xFFFCA5A5),
      )

    ChatThemePreset.GRAPHITE ->
      darkColorScheme(
        primary = Color(0xFFCBD5E1),
        onPrimary = Color(0xFF0B0F17),
        primaryContainer = Color(0xFF334155),
        onPrimaryContainer = Color(0xFFF1F5F9),
        secondary = Color(0xFF94A3B8),
        onSecondary = Color(0xFF0B0F17),
        secondaryContainer = Color(0xFF161B24),
        onSecondaryContainer = Color(0xFFEFF3F8),
        tertiary = Color(0xFF242C3A),
        onTertiary = Color(0xFFF1F5F9),
        background = Color(0xFF06080C),
        onBackground = Color(0xFFEFF3F8),
        surface = Color(0xFF0F131A),
        onSurface = Color(0xFFEFF3F8),
        surfaceVariant = Color(0xFF191F2B),
        onSurfaceVariant = Color(0xFF9BA7B8),
        surfaceContainerLow = Color(0xFF0F131A),
        surfaceContainer = Color(0xFF191F2B),
        surfaceContainerHigh = Color(0xFF252D3D),
        outline = Color(0xFF384459),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerDark,
        onErrorContainer = Color(0xFFFCA5A5),
      )
  }

private fun buildPresetLightScheme(preset: ChatThemePreset): ColorScheme =
  when (preset) {
    ChatThemePreset.EMERALD -> ShanLightEmerald
    ChatThemePreset.OCEAN ->
      lightColorScheme(
        primary = Color(0xFF0284C7),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0F2FE),
        onPrimaryContainer = ShanLightTextPrimary,
        secondary = Color(0xFF0EA5E9),
        onSecondary = Color.White,
        secondaryContainer = Color.White,
        onSecondaryContainer = ShanLightTextPrimary,
        tertiary = Color(0xFFD6EFFE),
        onTertiary = ShanLightTextPrimary,
        background = Color(0xFFF0F7FF),
        onBackground = ShanLightTextPrimary,
        surface = Color.White,
        onSurface = ShanLightTextPrimary,
        surfaceVariant = Color(0xFFE3EEF9),
        onSurfaceVariant = Color(0xFF47607C),
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFE3EEF9),
        surfaceContainerHigh = Color(0xFFD6E5F5),
        outline = Color(0xFFBDD1E8),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerLight,
        onErrorContainer = Color(0xFF991B1B),
      )

    ChatThemePreset.AMETHYST ->
      lightColorScheme(
        primary = Color(0xFF7E22CE),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF3E8FF),
        onPrimaryContainer = Color(0xFF1E0B36),
        secondary = Color(0xFFA855F7),
        onSecondary = Color.White,
        secondaryContainer = Color.White,
        onSecondaryContainer = Color(0xFF1E0B36),
        tertiary = Color(0xFFEDE0FF),
        onTertiary = Color(0xFF1E0B36),
        background = Color(0xFFF9F5FF),
        onBackground = Color(0xFF1E0B36),
        surface = Color.White,
        onSurface = Color(0xFF1E0B36),
        surfaceVariant = Color(0xFFEFE6FA),
        onSurfaceVariant = Color(0xFF5E4A78),
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFEFE6FA),
        surfaceContainerHigh = Color(0xFFE3D5F5),
        outline = Color(0xFFCBB6E8),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerLight,
        onErrorContainer = Color(0xFF991B1B),
      )

    ChatThemePreset.AMBER ->
      lightColorScheme(
        primary = Color(0xFFB45309),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFEF3C7),
        onPrimaryContainer = Color(0xFF261704),
        secondary = Color(0xFFD97706),
        onSecondary = Color.White,
        secondaryContainer = Color.White,
        onSecondaryContainer = Color(0xFF261704),
        tertiary = Color(0xFFFEF0C7),
        onTertiary = Color(0xFF261704),
        background = Color(0xFFFFFBF2),
        onBackground = Color(0xFF261704),
        surface = Color.White,
        onSurface = Color(0xFF261704),
        surfaceVariant = Color(0xFFF7EEDB),
        onSurfaceVariant = Color(0xFF735B3A),
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFF7EEDB),
        surfaceContainerHigh = Color(0xFFEDE0C5),
        outline = Color(0xFFDEC9A4),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerLight,
        onErrorContainer = Color(0xFF991B1B),
      )

    ChatThemePreset.ROSE ->
      lightColorScheme(
        primary = Color(0xFFBE123C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE4E6),
        onPrimaryContainer = Color(0xFF290912),
        secondary = Color(0xFFE11D48),
        onSecondary = Color.White,
        secondaryContainer = Color.White,
        onSecondaryContainer = Color(0xFF290912),
        tertiary = Color(0xFFFFDCE2),
        onTertiary = Color(0xFF290912),
        background = Color(0xFFFFF5F7),
        onBackground = Color(0xFF290912),
        surface = Color.White,
        onSurface = Color(0xFF290912),
        surfaceVariant = Color(0xFFFAE6EA),
        onSurfaceVariant = Color(0xFF784A57),
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFFAE6EA),
        surfaceContainerHigh = Color(0xFFF2D5DC),
        outline = Color(0xFFE3B6C1),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerLight,
        onErrorContainer = Color(0xFF991B1B),
      )

    ChatThemePreset.GRAPHITE ->
      lightColorScheme(
        primary = Color(0xFF334155),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2E8F0),
        onPrimaryContainer = Color(0xFF0F172A),
        secondary = Color(0xFF64748B),
        onSecondary = Color.White,
        secondaryContainer = Color.White,
        onSecondaryContainer = Color(0xFF0F172A),
        tertiary = Color(0xFFE3E8F0),
        onTertiary = Color(0xFF0F172A),
        background = Color(0xFFF4F6F9),
        onBackground = Color(0xFF0F172A),
        surface = Color.White,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE8EDF3),
        onSurfaceVariant = Color(0xFF475569),
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFE8EDF3),
        surfaceContainerHigh = Color(0xFFDCE3EC),
        outline = Color(0xFFC2CCD9),
        error = ShanErrorRed,
        onError = Color.White,
        errorContainer = ShanErrorContainerLight,
        onErrorContainer = Color(0xFF991B1B),
      )
  }

@Composable
fun ShanTheme(
  darkTheme: Boolean = true,
  chatTheme: ChatThemePreset = ChatThemePreset.EMERALD,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    if (darkTheme) buildPresetDarkScheme(chatTheme) else buildPresetLightScheme(chatTheme)
  MaterialTheme(
    colorScheme = colorScheme,
    typography = ShanTypography,
    content = content,
  )
}
