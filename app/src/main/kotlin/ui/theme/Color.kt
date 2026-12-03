package com.onlasdan.studio.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Lembaran Naik palette. One vermilion field fills both themes; what changes
// is the sheet that rises over it. Hex values come straight from the design
// spec sheet (design-demos/dir-3.html and dir-3-dark.html).
val LembaranField = Color(0xFFC8402A)
val LembaranFieldInk = Color(0xFFFFF6F1)
val LembaranFieldHairline = Color(0x47FFF6F1) // field ink at 28%

// Light sheet: white paper, sumi ink, quiet warm page behind the sheet.
val LembaranSheetLight = Color(0xFFFBF8F1)
val LembaranInkLight = Color(0xFF26221C)
val LembaranMutedLight = Color(0xFF6B655B)
val LembaranPageLight = Color(0xFFF1EBDD)
val LembaranLineLight = Color(0x2426221C) // ink at 14%
val LembaranHairLight = Color(0x4726221C) // ink at 28%

// Dark sheet: warm charcoal, washi text, near-black page behind the sheet.
val LembaranSheetDark = Color(0xFF221D19)
val LembaranWashiDark = Color(0xFFF2EBDC)
val LembaranMutedDark = Color(0xFFB0A696)
val LembaranPageDark = Color(0xFF171310)
val LembaranLineDark = Color(0x24F2EBDC) // washi at 14%
val LembaranHairDark = Color(0x47F2EBDC) // washi at 28%

// The three object colours used by the design's 56dp row thumbnails.
val LembaranThumbTxd = Color(0xFF2E5A7E)
val LembaranThumbDff = Color(0xFF5B7A4A)
val LembaranThumbDb = Color(0xFF6B5D4F)
val LembaranThumbImg = LembaranField

object SemanticColors {
    val Success = Color(0xFF5F8F6D)
    val Warning = Color(0xFFC6A15B)
    val Error = Color(0xFFD0624C)
    val OnStatus = LembaranFieldInk
    val SuccessContainer = Color(0x335F8F6D)
    val OnSuccessContainer = Color(0xFF4E7F5D)
    val WarningContainer = Color(0x33C6A15B)
    val OnWarningContainer = Color(0xFF8A641F)
}

val LembaranLightColorScheme = lightColorScheme(
    primary = LembaranField,
    onPrimary = LembaranFieldInk,
    primaryContainer = LembaranPageLight,
    onPrimaryContainer = LembaranInkLight,

    secondary = LembaranInkLight,
    onSecondary = LembaranSheetLight,
    secondaryContainer = LembaranPageLight,
    onSecondaryContainer = LembaranInkLight,

    tertiary = LembaranField,
    onTertiary = LembaranFieldInk,
    tertiaryContainer = LembaranPageLight,
    onTertiaryContainer = LembaranInkLight,

    background = LembaranPageLight,
    onBackground = LembaranInkLight,

    surface = LembaranSheetLight,
    onSurface = LembaranInkLight,

    surfaceVariant = LembaranPageLight,
    onSurfaceVariant = LembaranMutedLight,

    surfaceContainerLowest = LembaranPageLight,
    surfaceContainerLow = LembaranSheetLight,
    surfaceContainer = LembaranSheetLight,
    surfaceContainerHigh = LembaranPageLight,
    surfaceContainerHighest = LembaranPageLight,

    outline = LembaranHairLight,
    outlineVariant = LembaranLineLight,

    error = SemanticColors.Error,
    onError = LembaranFieldInk,
    errorContainer = Color(0x24D0624C),
    onErrorContainer = Color(0xFF8E2F20),

    inverseSurface = LembaranInkLight,
    inverseOnSurface = LembaranSheetLight,
    inversePrimary = LembaranFieldInk,

    scrim = Color(0xB3000000)
)

val LembaranDarkColorScheme = darkColorScheme(
    primary = LembaranField,
    onPrimary = LembaranFieldInk,
    primaryContainer = LembaranPageDark,
    onPrimaryContainer = LembaranWashiDark,

    secondary = LembaranWashiDark,
    onSecondary = LembaranSheetDark,
    secondaryContainer = LembaranPageDark,
    onSecondaryContainer = LembaranWashiDark,

    tertiary = LembaranField,
    onTertiary = LembaranFieldInk,
    tertiaryContainer = LembaranPageDark,
    onTertiaryContainer = LembaranWashiDark,

    background = LembaranPageDark,
    onBackground = LembaranWashiDark,

    surface = LembaranSheetDark,
    onSurface = LembaranWashiDark,

    surfaceVariant = LembaranPageDark,
    onSurfaceVariant = LembaranMutedDark,

    surfaceContainerLowest = LembaranPageDark,
    surfaceContainerLow = LembaranSheetDark,
    surfaceContainer = LembaranSheetDark,
    surfaceContainerHigh = LembaranPageDark,
    surfaceContainerHighest = LembaranPageDark,

    outline = LembaranHairDark,
    outlineVariant = LembaranLineDark,

    error = SemanticColors.Error,
    onError = LembaranFieldInk,
    errorContainer = Color(0x33D0624C),
    onErrorContainer = Color(0xFFF0BDB4),

    inverseSurface = LembaranWashiDark,
    inverseOnSurface = LembaranInkLight,
    inversePrimary = LembaranFieldInk,

    scrim = Color(0xCC000000)
)
