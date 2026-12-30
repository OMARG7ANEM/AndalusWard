package com.andalushospital.warddoctor.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.ColorPalettePref
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.ThemeModePref

// ==================== 1. WARM PIXEL EXPRESSIVE PALETTE (PixelPlayer-inspired) ====================
private val WarmPixelDarkColors = darkColorScheme(
    primary = Color(0xFFF3BF98),
    onPrimary = Color(0xFF47290F),
    primaryContainer = Color(0xFF613F23),
    onPrimaryContainer = Color(0xFFFFDCC3),
    secondary = Color(0xFFDDC2AE),
    onSecondary = Color(0xFF3E2D20),
    secondaryContainer = Color(0xFF564335),
    onSecondaryContainer = Color(0xFFFBDEC9),
    tertiary = Color(0xFFD0C98E),
    onTertiary = Color(0xFF353107),
    tertiaryContainer = Color(0xFF4C481B),
    onTertiaryContainer = Color(0xFFEDE5A8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5B1A1F),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF15120F),
    onBackground = Color(0xFFECE1D8),
    surface = Color(0xFF15120F),
    onSurface = Color(0xFFECE1D8),
    surfaceVariant = Color(0xFF2B241E),
    onSurfaceVariant = Color(0xFFCBBDB1),
    outline = Color(0xFF96887D),
    outlineVariant = Color(0xFF3D342C),
    surfaceContainerLowest = Color(0xFF100D0B),
    surfaceContainerLow = Color(0xFF1C1814),
    surfaceContainer = Color(0xFF231E19),
    surfaceContainerHigh = Color(0xFF2D2721),
    surfaceContainerHighest = Color(0xFF37302A)
)

private val WarmPixelLightColors = lightColorScheme(
    primary = Color(0xFF7B5232),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC3),
    onPrimaryContainer = Color(0xFF2E1500),
    secondary = Color(0xFF6E5B4C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF8DFCC),
    onSecondaryContainer = Color(0xFF26190E),
    tertiary = Color(0xFF615E2B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE8E3A3),
    onTertiaryContainer = Color(0xFF1D1B00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF9F4EF),
    onBackground = Color(0xFF1F1B17),
    surface = Color(0xFFF9F4EF),
    onSurface = Color(0xFF1F1B17),
    surfaceVariant = Color(0xFFEDE2D8),
    onSurfaceVariant = Color(0xFF4F453D),
    outline = Color(0xFF81756C),
    outlineVariant = Color(0xFFD6C8BC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4EDE7),
    surfaceContainer = Color(0xFFEEE6DE),
    surfaceContainerHigh = Color(0xFFE7DDD4),
    surfaceContainerHighest = Color(0xFFE0D5CA)
)

// ==================== 2. CLINICAL TEAL EXPRESSIVE PALETTE ====================
private val ClinicalTealLightColors = lightColorScheme(
    primary = Color(0xFF0B6B6B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCBEFED),
    onPrimaryContainer = Color(0xFF002020),
    secondary = Color(0xFF46616A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E9F0),
    onSecondaryContainer = Color(0xFF0B232B),
    tertiary = Color(0xFF545299),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE5E2FF),
    onTertiaryContainer = Color(0xFF161354),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF2F6F7),
    onBackground = Color(0xFF141C1E),
    surface = Color(0xFFF2F6F7),
    onSurface = Color(0xFF141C1E),
    surfaceVariant = Color(0xFFDDE7E9),
    onSurfaceVariant = Color(0xFF414E51),
    outline = Color(0xFF717F82),
    outlineVariant = Color(0xFFC2D0D3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEBF2F4),
    surfaceContainer = Color(0xFFE4ECEE),
    surfaceContainerHigh = Color(0xFFDCE6E8),
    surfaceContainerHighest = Color(0xFFD4DFE2)
)

private val ClinicalTealDarkColors = darkColorScheme(
    primary = Color(0xFF7CD9D6),
    onPrimary = Color(0xFF003736),
    primaryContainer = Color(0xFF184F4E),
    onPrimaryContainer = Color(0xFFC4F3F1),
    secondary = Color(0xFFB0CAD2),
    onSecondary = Color(0xFF1B333B),
    secondaryContainer = Color(0xFF2B444D),
    onSecondaryContainer = Color(0xFFD7EBF2),
    tertiary = Color(0xFFC8C4FF),
    onTertiary = Color(0xFF2A266A),
    tertiaryContainer = Color(0xFF3E3B82),
    onTertiaryContainer = Color(0xFFE6E3FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5A1A20),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1416),
    onBackground = Color(0xFFE1E8EA),
    surface = Color(0xFF0F1416),
    onSurface = Color(0xFFE1E8EA),
    surfaceVariant = Color(0xFF222D30),
    onSurfaceVariant = Color(0xFFB5C4C8),
    outline = Color(0xFF7E8E92),
    outlineVariant = Color(0xFF2E3C40),
    surfaceContainerLowest = Color(0xFF0A0F11),
    surfaceContainerLow = Color(0xFF151C1F),
    surfaceContainer = Color(0xFF1B2427),
    surfaceContainerHigh = Color(0xFF232D31),
    surfaceContainerHighest = Color(0xFF2B373B)
)

// ==================== 3. THEME-AWARE SEMANTIC CLINICAL COLORS (DARK & LIGHT HARMONIOUS!) ====================
@Immutable
data class ClinicalColors(
    val isDark: Boolean,
    val stableBg: Color,
    val stableFg: Color,
    val watchBg: Color,
    val watchFg: Color,
    val criticalBg: Color,
    val criticalFg: Color,
    val criticalSurface: Color,
    val criticalAccent: Color,
    val inOrBg: Color,
    val inOrFg: Color,
    val postOpBg: Color,
    val postOpFg: Color,
    val postIcuBg: Color,
    val postIcuFg: Color,
    val dischargeBg: Color,
    val dischargeFg: Color,
    val allergyBg: Color,
    val allergyFg: Color,
    val bloodBg: Color,
    val bloodFg: Color,
    val fromErBg: Color,
    val fromErFg: Color,
    val neutralPillBg: Color,
    val neutralPillFg: Color
)

private val LightClinicalColors = ClinicalColors(
    isDark = false,
    stableBg = Color(0xFFDCF6E7),
    stableFg = Color(0xFF125432),
    watchBg = Color(0xFFFEF0C7),
    watchFg = Color(0xFF8A4B08),
    criticalBg = Color(0xFFFDE2E2),
    criticalFg = Color(0xFF9B1C1C),
    criticalSurface = Color(0xFFFFF4F4),
    criticalAccent = Color(0xFFD92D20),
    inOrBg = Color(0xFFEEE4FF),
    inOrFg = Color(0xFF5B21B6),
    postOpBg = Color(0xFFE3E8FF),
    postOpFg = Color(0xFF312E81),
    postIcuBg = Color(0xFFFCE4F0),
    postIcuFg = Color(0xFF911B55),
    dischargeBg = Color(0xFFDFF2FE),
    dischargeFg = Color(0xFF0C5278),
    allergyBg = Color(0xFFC81E1E),
    allergyFg = Color(0xFFFFFFFF),
    bloodBg = Color(0xFFFEE2E8),
    bloodFg = Color(0xFF9B153B),
    fromErBg = Color(0xFFFFEAD5),
    fromErFg = Color(0xFF9C3712),
    neutralPillBg = Color(0xFFE4EAEE),
    neutralPillFg = Color(0xFF37474F)
)

private val DarkClinicalColors = ClinicalColors(
    isDark = true,
    stableBg = Color(0xFF163325),
    stableFg = Color(0xFF87E5B5),
    watchBg = Color(0xFF3A2D15),
    watchFg = Color(0xFFF8CF72),
    criticalBg = Color(0xFF441D22),
    criticalFg = Color(0xFFFFB3AD),
    criticalSurface = Color(0xFF28171A),
    criticalAccent = Color(0xFFFF6B6B),
    inOrBg = Color(0xFF2E2247),
    inOrFg = Color(0xFFD5BEFF),
    postOpBg = Color(0xFF1F2B4D),
    postOpFg = Color(0xFFB5C8FF),
    postIcuBg = Color(0xFF3D1E32),
    postIcuFg = Color(0xFFFBB4DA),
    dischargeBg = Color(0xFF153042),
    dischargeFg = Color(0xFF91D6FF),
    allergyBg = Color(0xFF7A1E24),
    allergyFg = Color(0xFFFFDAD6),
    bloodBg = Color(0xFF451C27),
    bloodFg = Color(0xFFFFB3C4),
    fromErBg = Color(0xFF3E2616),
    fromErFg = Color(0xFFFFBE8A),
    neutralPillBg = Color(0xFF2D2B2A),
    neutralPillFg = Color(0xFFD0CBC6)
)

val LocalClinicalColors = staticCompositionLocalOf { LightClinicalColors }

/**
 * Theme-aware Clinical Semantic Palette.
 * Automatically adapts between low-glare dark tonal containers and airy light containers
 * across every screen in the app — zero jarring light-mode pastel blocks in dark mode!
 */
object ClinicalPalette {
    val isDark: Boolean @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.isDark
    val stableBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.stableBg
    val stableFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.stableFg
    val watchBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.watchBg
    val watchFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.watchFg
    val criticalBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.criticalBg
    val criticalFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.criticalFg
    val criticalSurface: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.criticalSurface
    val criticalAccent: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.criticalAccent
    val inOrBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.inOrBg
    val inOrFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.inOrFg
    val postOpBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.postOpBg
    val postOpFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.postOpFg
    val postIcuBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.postIcuBg
    val postIcuFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.postIcuFg
    val dischargeBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.dischargeBg
    val dischargeFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.dischargeFg
    val allergyBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.allergyBg
    val allergyFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.allergyFg
    val bloodBg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.bloodBg
    val bloodFg: Color @Composable @ReadOnlyComposable get() = LocalClinicalColors.current.bloodFg

    @Composable
    @ReadOnlyComposable
    fun acuityColors(acuity: AcuityLevel): Pair<Color, Color> {
        val c = LocalClinicalColors.current
        return when (acuity) {
            AcuityLevel.CRITICAL -> c.criticalBg to c.criticalFg
            AcuityLevel.WATCH -> c.watchBg to c.watchFg
            AcuityLevel.STABLE -> c.stableBg to c.stableFg
        }
    }

    @Composable
    @ReadOnlyComposable
    fun statusColors(status: CareStatus): Pair<Color, Color> {
        val c = LocalClinicalColors.current
        return when (status) {
            CareStatus.IN_OR -> c.inOrBg to c.inOrFg
            CareStatus.POST_OP -> c.postOpBg to c.postOpFg
            CareStatus.PRE_OP -> c.watchBg to c.watchFg
            CareStatus.FROM_ER -> c.fromErBg to c.fromErFg
            CareStatus.POST_ICU -> c.postIcuBg to c.postIcuFg
            CareStatus.IN_ICU -> c.criticalBg to c.criticalFg
            CareStatus.DISCHARGE_PLANNED -> c.dischargeBg to c.dischargeFg
            else -> c.neutralPillBg to c.neutralPillFg
        }
    }

    @Composable
    @ReadOnlyComposable
    fun specialtyColors(specialty: Specialty): Pair<Color, Color> {
        val dark = LocalClinicalColors.current.isDark
        return if (dark) {
            when (specialty) {
                Specialty.INTERNAL_MEDICINE -> Color(0xFF1A2D46) to Color(0xFF9AC7FF)
                Specialty.GENERAL_SURGERY -> Color(0xFF431D27) to Color(0xFFFFB2C2)
                Specialty.POST_ICU -> Color(0xFF3E1E32) to Color(0xFFFBB4DA)
                Specialty.UROLOGY -> Color(0xFF15343D) to Color(0xFF88E0F2)
                Specialty.OB_GYN -> Color(0xFF3B1F43) to Color(0xFFE9B6F8)
                Specialty.ORTHOPEDICS -> Color(0xFF3E2716) to Color(0xFFFFC18E)
                Specialty.CARDIOLOGY -> Color(0xFF431E22) to Color(0xFFFFB3AD)
                Specialty.NEUROLOGY -> Color(0xFF2B214A) to Color(0xFFCEBEFF)
                Specialty.PULMONOLOGY -> Color(0xFF163144) to Color(0xFF92D6FF)
                Specialty.NEPHROLOGY -> Color(0xFF143632) to Color(0xFF82E6D7)
                Specialty.ENT -> Color(0xFF273416) to Color(0xFFC2E88D)
                Specialty.VASCULAR -> Color(0xFF431B26) to Color(0xFFFFB0C4)
                Specialty.ONCOLOGY -> Color(0xFF302046) to Color(0xFFD8BFFF)
                Specialty.PEDIATRICS -> Color(0xFF393115) to Color(0xFFF8DF7C)
                Specialty.OTHER -> Color(0xFF2C2A29) to Color(0xFFD4CFC9)
            }
        } else {
            when (specialty) {
                Specialty.INTERNAL_MEDICINE -> Color(0xFFDFECFF) to Color(0xFF1B3A7A)
                Specialty.GENERAL_SURGERY -> Color(0xFFFEE4E8) to Color(0xFF961439)
                Specialty.POST_ICU -> Color(0xFFFCE4F1) to Color(0xFF851746)
                Specialty.UROLOGY -> Color(0xFFD4F6FA) to Color(0xFF125A70)
                Specialty.OB_GYN -> Color(0xFFF6D9FE) to Color(0xFF6E1A75)
                Specialty.ORTHOPEDICS -> Color(0xFFFFECD9) to Color(0xFF943612)
                Specialty.CARDIOLOGY -> Color(0xFFFDE3E3) to Color(0xFF981B1B)
                Specialty.NEUROLOGY -> Color(0xFFEDE7FE) to Color(0xFF5620AE)
                Specialty.PULMONOLOGY -> Color(0xFFDEF1FE) to Color(0xFF0A557D)
                Specialty.NEPHROLOGY -> Color(0xFFD0FBF0) to Color(0xFF0F5C55)
                Specialty.ENT -> Color(0xFFECFAD0) to Color(0xFF3D5E12)
                Specialty.VASCULAR -> Color(0xFFFED9E0) to Color(0xFF881337)
                Specialty.ONCOLOGY -> Color(0xFFF2E6FF) to Color(0xFF6720A3)
                Specialty.PEDIATRICS -> Color(0xFFFEF6C8) to Color(0xFF7D4B0C)
                Specialty.OTHER -> Color(0xFFE5EAEE) to Color(0xFF354350)
            }
        }
    }
}

// ==================== 4. MATERIAL 3 EXPRESSIVE SHAPES (PixelPlayer pattern) ====================
val AndalusShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val SheetTopShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val CardExpressiveShape = RoundedCornerShape(22.dp)

/**
 * PixelPlayer / Material 3 Expressive segmented group shape:
 * Outer corners = 24.dp, inner adjacent corners = 10.dp.
 */
fun segmentedItemShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 10.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

// ==================== 5. EXPRESSIVE TYPOGRAPHY (AUTO MIXED ARABIC + ENGLISH BIDI) ====================
private val WardTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    headlineSmall = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Normal, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    labelLarge = TextStyle(fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    labelMedium = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, textDirection = androidx.compose.ui.text.style.TextDirection.Content)
)

@Composable
fun AndalusWardTheme(
    themeMode: ThemeModePref = ThemeModePref.SYSTEM,
    colorPalette: ColorPalettePref = ColorPalettePref.DYNAMIC,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeModePref.SYSTEM -> isSystemInDarkTheme()
        ThemeModePref.LIGHT -> false
        ThemeModePref.DARK -> true
    }

    val context = LocalContext.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when {
        colorPalette == ColorPalettePref.DYNAMIC && supportsDynamic -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        colorPalette == ColorPalettePref.WARM_ESPRESSO -> {
            if (darkTheme) WarmPixelDarkColors else WarmPixelLightColors
        }
        else -> {
            if (darkTheme) ClinicalTealDarkColors else ClinicalTealLightColors
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val clinicalColors = if (darkTheme) DarkClinicalColors else LightClinicalColors

    CompositionLocalProvider(LocalClinicalColors provides clinicalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WardTypography,
            shapes = AndalusShapes,
            content = content
        )
    }
}
