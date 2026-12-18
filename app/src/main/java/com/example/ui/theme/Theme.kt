package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = AbyssVoid,
    primaryContainer = DeepCobalt,
    onPrimaryContainer = IceWhite,
    secondary = ElectricBlue,
    onSecondary = IceWhite,
    secondaryContainer = SurfaceHighlight,
    onSecondaryContainer = ArcCyanSoft,
    tertiary = SpeakingViolet,
    onTertiary = AbyssVoid,
    background = AbyssVoid,
    onBackground = IceWhite,
    surface = MidnightNavy,
    onSurface = IceWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = MistBlue,
    surfaceContainerLowest = AbyssVoid,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceGlass,
    surfaceContainerHighest = SurfaceHighlight,
    outline = BorderSlate,
    outlineVariant = BorderCyanSubtle,
    error = ErrorCoral,
    onError = AbyssVoid,
)

private val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content,
    )
}
