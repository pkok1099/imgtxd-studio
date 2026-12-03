package com.onlasdan.studio.ui.theme

import android.app.Activity
import android.view.WindowInsetsController
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.onlasdan.studio.util.AppSettings
import com.onlasdan.studio.util.ThemeMode

/**
 * Lembaran Naik is one theme with two color schemes. The vermilion field and
 * the white hero number are shared; only the sheet changes. The selected mode
 * is read from the same DataStore that Settings writes to, so switching Terang
 * or Gelap recomposes the whole app immediately without a restart.
 *
 * Dynamic color (Material You) is ON by default: the scheme is derived from
 * the wallpaper, so the field, dock and accents follow the user's colours.
 * Turning it off in Settings restores the fixed Lembaran Naik vermilion.
 * minSdk is 31, so dynamicColorScheme is available on every supported device.
 *
 * The window behind the Compose content is synced to the same scheme.
 * themes.xml pins windowBackground, statusBarColor and navigationBarColor to
 * the static vermilion field; when dynamic color is on, a page-change fade
 * would otherwise reveal that orange behind the fading content, and the
 * bars would stay orange while the app is blue.
 *
 * The switch is not a hard cut: every color in the scheme animates toward
 * its target, so the sheet cross-fades between terang and gelap, and between
 * dynamic and fixed.
 */
@Composable
fun ImgToolTheme(
    themeMode: ThemeMode? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val storedMode by AppSettings.getThemeModeFlow(context)
        .collectAsState(initial = AppSettings.cachedThemeMode)
    val dynamicColor by AppSettings.getDynamicColorFlow(context)
        .collectAsState(initial = AppSettings.cachedDynamicColor)
    val resolvedMode = themeMode ?: storedMode
    val targetScheme = when {
        dynamicColor && resolvedMode == ThemeMode.LIGHT -> dynamicLightColorScheme(context)
        dynamicColor -> dynamicDarkColorScheme(context)
        resolvedMode == ThemeMode.LIGHT -> LembaranLightColorScheme
        else -> LembaranDarkColorScheme
    }
    val animatedScheme = animatedColorScheme(targetScheme)
    SideEffect {
        val activity = context as? Activity ?: return@SideEffect
        val window = activity.window
        window.statusBarColor = animatedScheme.primary.toArgb()
        window.navigationBarColor = animatedScheme.surface.toArgb()
        window.decorView.setBackgroundColor(animatedScheme.background.toArgb())
        val insetsController = window.insetsController
        if (insetsController != null) {
            val lightStatus = animatedScheme.primary.luminance() > 0.5f
            val lightNav = animatedScheme.surface.luminance() > 0.5f
            val appearance = (if (lightStatus) WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS else 0) or
                (if (lightNav) WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS else 0)
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            insetsController.setSystemBarsAppearance(appearance, mask)
        }
    }

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = ArchiveTypography,
        shapes = AppShapes,
        content = content
    )
}

/**
 * Animates a whole color scheme toward its target, one color at a time.
 * Every color uses the theme's standard 220ms ease, so Terang/Gelap
 * cross-fades instead of snapping.
 */
@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme {
    val spec: AnimationSpec<Color> = Motion.standardSpec()
    val primary by animateColorFixed(target.primary, spec, label = "primary")
    val onPrimary by animateColorFixed(target.onPrimary, spec, label = "onPrimary")
    val primaryContainer by animateColorFixed(target.primaryContainer, spec, label = "primaryContainer")
    val onPrimaryContainer by animateColorFixed(target.onPrimaryContainer, spec, label = "onPrimaryContainer")
    val secondary by animateColorFixed(target.secondary, spec, label = "secondary")
    val onSecondary by animateColorFixed(target.onSecondary, spec, label = "onSecondary")
    val secondaryContainer by animateColorFixed(target.secondaryContainer, spec, label = "secondaryContainer")
    val onSecondaryContainer by animateColorFixed(target.onSecondaryContainer, spec, label = "onSecondaryContainer")
    val tertiary by animateColorFixed(target.tertiary, spec, label = "tertiary")
    val onTertiary by animateColorFixed(target.onTertiary, spec, label = "onTertiary")
    val tertiaryContainer by animateColorFixed(target.tertiaryContainer, spec, label = "tertiaryContainer")
    val onTertiaryContainer by animateColorFixed(target.onTertiaryContainer, spec, label = "onTertiaryContainer")
    val error by animateColorFixed(target.error, spec, label = "error")
    val onError by animateColorFixed(target.onError, spec, label = "onError")
    val errorContainer by animateColorFixed(target.errorContainer, spec, label = "errorContainer")
    val onErrorContainer by animateColorFixed(target.onErrorContainer, spec, label = "onErrorContainer")
    val background by animateColorFixed(target.background, spec, label = "background")
    val onBackground by animateColorFixed(target.onBackground, spec, label = "onBackground")
    val surface by animateColorFixed(target.surface, spec, label = "surface")
    val onSurface by animateColorFixed(target.onSurface, spec, label = "onSurface")
    val surfaceVariant by animateColorFixed(target.surfaceVariant, spec, label = "surfaceVariant")
    val onSurfaceVariant by animateColorFixed(target.onSurfaceVariant, spec, label = "onSurfaceVariant")
    val surfaceTint by animateColorFixed(target.surfaceTint, spec, label = "surfaceTint")
    val inverseSurface by animateColorFixed(target.inverseSurface, spec, label = "inverseSurface")
    val inverseOnSurface by animateColorFixed(target.inverseOnSurface, spec, label = "inverseOnSurface")
    val inversePrimary by animateColorFixed(target.inversePrimary, spec, label = "inversePrimary")
    val surfaceDim by animateColorFixed(target.surfaceDim, spec, label = "surfaceDim")
    val surfaceBright by animateColorFixed(target.surfaceBright, spec, label = "surfaceBright")
    val surfaceContainerLowest by animateColorFixed(target.surfaceContainerLowest, spec, label = "surfaceContainerLowest")
    val surfaceContainerLow by animateColorFixed(target.surfaceContainerLow, spec, label = "surfaceContainerLow")
    val surfaceContainer by animateColorFixed(target.surfaceContainer, spec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorFixed(target.surfaceContainerHigh, spec, label = "surfaceContainerHigh")
    val surfaceContainerHighest by animateColorFixed(target.surfaceContainerHighest, spec, label = "surfaceContainerHighest")
    val outline by animateColorFixed(target.outline, spec, label = "outline")
    val outlineVariant by animateColorFixed(target.outlineVariant, spec, label = "outlineVariant")
    val scrim by animateColorFixed(target.scrim, spec, label = "scrim")
    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        surfaceDim = surfaceDim,
        surfaceBright = surfaceBright,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim
    )
}
