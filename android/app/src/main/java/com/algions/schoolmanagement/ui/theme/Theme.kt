package com.algions.schoolmanagement.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape

private val AlgionsLightColorScheme = lightColorScheme(
    primary = AlgionsColors.Primary,
    onPrimary = AlgionsColors.OnPrimary,
    primaryContainer = AlgionsColors.PrimarySoft,
    onPrimaryContainer = AlgionsColors.Primary,
    secondary = AlgionsColors.TextSecondary,
    onSecondary = AlgionsColors.OnPrimary,
    secondaryContainer = AlgionsColors.SurfaceSubtle,
    onSecondaryContainer = AlgionsColors.TextPrimary,
    background = AlgionsColors.Background,
    onBackground = AlgionsColors.TextPrimary,
    surface = AlgionsColors.Surface,
    onSurface = AlgionsColors.TextPrimary,
    surfaceVariant = AlgionsColors.SurfaceSubtle,
    onSurfaceVariant = AlgionsColors.TextSecondary,
    outline = AlgionsColors.Outline,
    outlineVariant = AlgionsColors.Outline,
    error = AlgionsColors.Error,
    onError = AlgionsColors.OnPrimary,
    errorContainer = AlgionsColors.ErrorSoft,
    onErrorContainer = AlgionsColors.Error,
)

private val AlgionsShapes = Shapes(
    extraSmall = RoundedCornerShape(AlgionsRadius.xs),
    small = RoundedCornerShape(AlgionsRadius.sm),
    medium = RoundedCornerShape(AlgionsRadius.lg),
    large = RoundedCornerShape(AlgionsRadius.dialog),
)

@Composable
fun AlgionsSchoolManagementTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AlgionsLightColorScheme,
        typography = Typography,
        shapes = AlgionsShapes,
        content = content,
    )
}
