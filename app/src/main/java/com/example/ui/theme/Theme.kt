package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WizardingColorScheme = darkColorScheme(
    primary = RelicGold,
    onPrimary = MidnightObsidian,
    primaryContainer = RelicGoldDeep,
    onPrimaryContainer = ParchmentWhite,
    secondary = GryffindorCrimson,
    onSecondary = ParchmentWhite,
    secondaryContainer = StoneSurfaceHigh,
    onSecondaryContainer = RelicGoldBright,
    tertiary = SlytherinEmerald,
    onTertiary = MidnightObsidian,
    background = MidnightObsidian,
    onBackground = ParchmentWhite,
    surface = CastleSlate,
    onSurface = ParchmentWhite,
    surfaceVariant = StoneSurface,
    onSurfaceVariant = MistGrey,
    outline = ShadowBorder,
    error = DangerRed,
    onError = ParchmentWhite
)

private val WizardingShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun DueloMagicoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WizardingColorScheme,
        typography = Typography,
        shapes = WizardingShapes,
        content = content
    )
}
