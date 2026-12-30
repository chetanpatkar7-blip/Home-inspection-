package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FieldCheckLightColors = lightColorScheme(
    primary = SlateNavy800,
    onPrimary = Color.White,
    primaryContainer = SlateNavy100,
    onPrimaryContainer = SlateNavy900,
    secondary = SafetyAmber600,
    onSecondary = Color.White,
    secondaryContainer = SafetyAmber100,
    onSecondaryContainer = SafetyAmber700,
    tertiary = PassTeal,
    onTertiary = Color.White,
    tertiaryContainer = PassTealBg,
    onTertiaryContainer = PassTeal,
    error = HazardCrimson,
    onError = Color.White,
    errorContainer = HazardCrimsonBg,
    onErrorContainer = HazardCrimson,
    background = PaperBgLight,
    onBackground = InkDark,
    surface = SurfaceWhite,
    onSurface = InkDark,
    surfaceVariant = SurfaceSubtleLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = SurfaceSubtleLight,
    surfaceContainerHigh = SurfaceVariantLight,
    surfaceContainerHighest = Color(0xFFD9E1EA),
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

private val FieldCheckDarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = SlateNavy900,
    primaryContainer = SlateNavy700,
    onPrimaryContainer = SlateNavy50,
    secondary = SafetyAmber500,
    onSecondary = SlateNavy900,
    secondaryContainer = Color(0xFF4B2B08),
    onSecondaryContainer = SafetyAmber100,
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = PassTealBg,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = HazardCrimsonBg,
    background = BlueprintBgDark,
    onBackground = InkLight,
    surface = BlueprintSurfaceDark,
    onSurface = InkLight,
    surfaceVariant = BlueprintSurfaceHighDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color(0xFF080E14),
    surfaceContainerLow = BlueprintSurfaceDark,
    surfaceContainer = Color(0xFF162534),
    surfaceContainerHigh = BlueprintSurfaceHighDark,
    surfaceContainerHighest = Color(0xFF23384C),
    outline = BlueprintOutlineDark,
    outlineVariant = BlueprintOutlineVariantDark,
)

val FieldCheckShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun FieldCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FieldCheckDarkColors else FieldCheckLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = FieldCheckShapes,
        content = content,
    )
}
