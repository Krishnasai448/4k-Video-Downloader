package com.linkload.downloader.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LinkLoadDarkColorScheme = darkColorScheme(
    primary = LinkLoadAccent,
    onPrimary = LinkLoadTextPrimary,
    primaryContainer = LinkLoadAccentContainer,
    onPrimaryContainer = LinkLoadAccentBright,
    secondary = LinkLoadSuccess,
    onSecondary = LinkLoadBackground,
    secondaryContainer = LinkLoadSuccessContainer,
    onSecondaryContainer = LinkLoadSuccess,
    tertiary = LinkLoadInfo,
    onTertiary = LinkLoadBackground,
    tertiaryContainer = LinkLoadInfoContainer,
    onTertiaryContainer = LinkLoadInfo,
    background = LinkLoadBackground,
    onBackground = LinkLoadTextPrimary,
    surface = LinkLoadSurface,
    onSurface = LinkLoadTextPrimary,
    surfaceVariant = LinkLoadSurfaceHigh,
    onSurfaceVariant = LinkLoadTextSecondary,
    surfaceContainerLowest = LinkLoadBackground,
    surfaceContainerLow = LinkLoadSurface,
    surfaceContainer = LinkLoadSurfaceHigh,
    surfaceContainerHigh = LinkLoadSurfaceElevated,
    surfaceContainerHighest = LinkLoadBorder,
    outline = LinkLoadBorder,
    outlineVariant = LinkLoadBorderSubtle,
    error = LinkLoadError,
    onError = LinkLoadTextPrimary,
    errorContainer = LinkLoadErrorContainer,
    onErrorContainer = LinkLoadError,
)

val LinkLoadShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LinkLoadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LinkLoadDarkColorScheme,
        typography = LinkLoadTypography,
        shapes = LinkLoadShapes,
        content = content,
    )
}
