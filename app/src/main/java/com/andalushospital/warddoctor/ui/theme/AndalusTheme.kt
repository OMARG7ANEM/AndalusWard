package com.andalushospital.warddoctor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.andalushospital.warddoctor.data.model.AcuityLevel
import com.andalushospital.warddoctor.data.model.CareStatus
import com.andalushospital.warddoctor.data.model.Specialty
import com.andalushospital.warddoctor.data.model.ThemeModePref

// Clinical Teal & Slate Navy Material 3 Palette
private val LightColors = lightColorScheme(
    primary = Color(0xFF006A6A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCEAEA),
    onPrimaryContainer = Color(0xFF002020),
    secondary = Color(0xFF395B75),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E6F5),
    onSecondaryContainer = Color(0xFF0E293D),
    tertiary = Color(0xFF5348A8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE6E1FF),
    onTertiaryContainer = Color(0xFF1A1060),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF4F7F8),
    onBackground = Color(0xFF141C1E),
    surface = Color(0xFFFAFDFD),
    onSurface = Color(0xFF141C1E),
    surfaceVariant = Color(0xFFE2ECEE),
    onSurfaceVariant = Color(0xFF3F4C4F),
    outline = Color(0xFF6F7E82),
    outlineVariant = Color(0xFFCAD6D8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6F7),
    surfaceContainer = Color(0xFFEBF2F3),
    surfaceContainerHigh = Color(0xFFE4ECEE),
    surfaceContainerHighest = Color(0xFFDDE6E8)
)

// Night-Shift Optimized Dark Palette (low glare at 3 AM, crisp semantic accents)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF56D9D9),
    onPrimary = Color(0xFF003737),
    primaryContainer = Color(0xFF004F4F),
    onPrimaryContainer = Color(0xFFB5F4F4),
    secondary = Color(0xFF9AC5E8),
    onSecondary = Color(0xFF09314A),
    secondaryContainer = Color(0xFF214661),
    onSecondaryContainer = Color(0xFFD5E6F5),
    tertiary = Color(0xFFC5BDFF),
    onTertiary = Color(0xFF2B2078),
    tertiaryContainer = Color(0xFF3E348F),
    onTertiaryContainer = Color(0xFFE6E1FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1416),
    onBackground = Color(0xFFE0E7E9),
    surface = Color(0xFF11181A),
    onSurface = Color(0xFFE0E7E9),
    surfaceVariant = Color(0xFF233033),
    onSurfaceVariant = Color(0xFFB3C3C7),
    outline = Color(0xFF7D8E92),
    outlineVariant = Color(0xFF2E3C40),
    surfaceContainerLowest = Color(0xFF0A1012),
    surfaceContainerLow = Color(0xFF141D20),
    surfaceContainer = Color(0xFF192326),
    surfaceContainerHigh = Color(0xFF202B2F),
    surfaceContainerHighest = Color(0xFF273438)
)

object ClinicalPalette {
    val stableBg = Color(0xFFDCFCE7)
    val stableFg = Color(0xFF14532D)
    val watchBg = Color(0xFFFEF3C7)
    val watchFg = Color(0xFF92400E)
    val criticalBg = Color(0xFFFEE2E2)
    val criticalFg = Color(0xFF991B1B)
    val inOrBg = Color(0xFFF3E8FF)
    val inOrFg = Color(0xFF6B21A8)
    val postOpBg = Color(0xFFE0E7FF)
    val postOpFg = Color(0xFF3730A3)
    val postIcuBg = Color(0xFFFCE7F3)
    val postIcuFg = Color(0xFF9D174D)
    val dischargeBg = Color(0xFFE0F2FE)
    val dischargeFg = Color(0xFF075985)
    val allergyBg = Color(0xFFDC2626)
    val allergyFg = Color(0xFFFFFFFF)
    val bloodBg = Color(0xFFFFE4E6)
    val bloodFg = Color(0xFF9F1239)

    fun acuityColors(acuity: AcuityLevel): Pair<Color, Color> = when (acuity) {
        AcuityLevel.CRITICAL -> criticalBg to criticalFg
        AcuityLevel.WATCH -> watchBg to watchFg
        AcuityLevel.STABLE -> stableBg to stableFg
    }

    fun statusColors(status: CareStatus): Pair<Color, Color> = when (status) {
        CareStatus.IN_OR -> inOrBg to inOrFg
        CareStatus.POST_OP -> postOpBg to postOpFg
        CareStatus.PRE_OP -> watchBg to watchFg
        CareStatus.FROM_ER -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        CareStatus.POST_ICU -> postIcuBg to postIcuFg
        CareStatus.IN_ICU -> criticalBg to criticalFg
        CareStatus.DISCHARGE_PLANNED -> dischargeBg to dischargeFg
        else -> Color(0xFFE2E8F0) to Color(0xFF334155)
    }

    fun specialtyColors(specialty: Specialty): Pair<Color, Color> = when (specialty) {
        Specialty.INTERNAL_MEDICINE -> Color(0xFFDBEAFE) to Color(0xFF1E3A8A)
        Specialty.GENERAL_SURGERY -> Color(0xFFFFE4E6) to Color(0xFF9F1239)
        Specialty.POST_ICU -> Color(0xFFFCE7F3) to Color(0xFF831843)
        Specialty.UROLOGY -> Color(0xFFCFFAFE) to Color(0xFF155E75)
        Specialty.OB_GYN -> Color(0xFFF5D0FE) to Color(0xFF701A75)
        Specialty.ORTHOPEDICS -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        Specialty.CARDIOLOGY -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        Specialty.NEUROLOGY -> Color(0xFFEDE9FE) to Color(0xFF5B21B6)
        Specialty.PULMONOLOGY -> Color(0xFFE0F2FE) to Color(0xFF075985)
        Specialty.NEPHROLOGY -> Color(0xFFCCFBF1) to Color(0xFF115E59)
        Specialty.ENT -> Color(0xFFECFCCB) to Color(0xFF3F6212)
        Specialty.VASCULAR -> Color(0xFFFECDD3) to Color(0xFF881337)
        Specialty.ONCOLOGY -> Color(0xFFF3E8FF) to Color(0xFF6B21A8)
        Specialty.PEDIATRICS -> Color(0xFFFEF9C3) to Color(0xFF854D0E)
        Specialty.OTHER -> Color(0xFFE2E8F0) to Color(0xFF334155)
    }
}

private val WardTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun AndalusWardTheme(
    themeMode: ThemeModePref = ThemeModePref.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeModePref.SYSTEM -> isSystemInDarkTheme()
        ThemeModePref.LIGHT -> false
        ThemeModePref.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WardTypography,
        content = content
    )
}
