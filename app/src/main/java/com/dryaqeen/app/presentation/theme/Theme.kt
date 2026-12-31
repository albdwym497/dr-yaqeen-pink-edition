package com.dryaqeen.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.dryaqeen.app.domain.model.ThemeMode

private val LightPinkColorScheme = lightColorScheme(
    primary = DeepRose,
    onPrimary = Color.White,
    primaryContainer = LightPink,
    onPrimaryContainer = DarkPlum,
    secondary = DustyRose,
    onSecondary = Color.White,
    secondaryContainer = SoftRoseTint,
    onSecondaryContainer = DarkPlum,
    tertiary = RoseGold,
    onTertiary = DarkPlum,
    tertiaryContainer = Color(0xFFFAEEF1),
    onTertiaryContainer = DarkPlum,
    background = UltimateBg,
    onBackground = DarkPlum,
    surface = LightPink,
    onSurface = DarkPlum,
    surfaceVariant = PureBlushSurface,
    onSurfaceVariant = MutedRoseGray,
    outline = PaleRose,
    outlineVariant = Color(0xFFF6DFE9),
    error = BerryError,
    onError = Color.White,
    errorContainer = RoseErrorBg,
    onErrorContainer = DarkPlum,
)

private val WarmRosePaperColorScheme = lightColorScheme(
    primary = DustyRose,
    onPrimary = Color.White,
    primaryContainer = WarmRosePaperCard,
    onPrimaryContainer = WarmRosePaperInk,
    secondary = RoseGold,
    onSecondary = WarmRosePaperInk,
    secondaryContainer = Color(0xFFF4DFE7),
    onSecondaryContainer = WarmRosePaperInk,
    tertiary = DeepRose,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF8E7ED),
    onTertiaryContainer = WarmRosePaperInk,
    background = WarmRosePaperBg,
    onBackground = WarmRosePaperInk,
    surface = WarmRosePaperSurface,
    onSurface = WarmRosePaperInk,
    surfaceVariant = WarmRosePaperCard,
    onSurfaceVariant = MutedRoseGray,
    outline = WarmRosePaperBorder,
    outlineVariant = Color(0xFFF0D7E1),
    error = BerryError,
    onError = Color.White,
)

private val DarkPinkColorScheme = darkColorScheme(
    primary = DarkPinkPrimary,
    onPrimary = DarkPinkBg,
    primaryContainer = Color(0xFF533142),
    onPrimaryContainer = DarkPinkText,
    secondary = DarkPinkButton,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF472A39),
    onSecondaryContainer = DarkPinkText,
    tertiary = RoseGold,
    onTertiary = DarkPinkBg,
    tertiaryContainer = Color(0xFF422A36),
    onTertiaryContainer = DarkPinkText,
    background = DarkPinkBg,
    onBackground = DarkPinkText,
    surface = DarkPinkCard,
    onSurface = DarkPinkText,
    surfaceVariant = DarkPinkElevated,
    onSurfaceVariant = DarkPinkMuted,
    outline = DarkPinkBorder,
    outlineVariant = Color(0xFF4B3240),
    error = Color(0xFFF28AA8),
    onError = Color(0xFF3E0F21),
    errorContainer = Color(0xFF5C2638),
    onErrorContainer = DarkPinkText,
)

private val DrYaqeenTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

@Composable
fun DrYaqeenTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    motionQuality: com.dryaqeen.app.domain.model.MotionQuality = com.dryaqeen.app.domain.model.MotionQuality.FULL_3D,
    content: @Composable () -> Unit,
) {
    val colors = when (themeMode) {
        ThemeMode.LIGHT -> LightPinkColorScheme
        ThemeMode.SMART_DARK -> DarkPinkColorScheme
        ThemeMode.WARM_PAPER -> WarmRosePaperColorScheme
    }

    // Keep Arabic RTL as primary layout direction; English medical terms use Unicode LRI isolates.
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalMotionQuality provides motionQuality,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = DrYaqeenTypography,
            content = content,
        )
    }
}
