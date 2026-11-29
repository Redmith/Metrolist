/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.utils.Logger
import kotlinx.serialization.Serializable

/**
 * A full Material 3 color scheme stored as hex roles. Unlike a seed color,
 * which generates a palette, this is used verbatim: [CustomTheme.toColorScheme]
 * builds the scheme directly from the roles.
 */
@Serializable
data class CustomThemeRoles(
    val primary: String,
    val onPrimary: String,
    val primaryContainer: String,
    val onPrimaryContainer: String,
    val secondary: String,
    val onSecondary: String,
    val secondaryContainer: String,
    val onSecondaryContainer: String,
    val tertiary: String,
    val onTertiary: String,
    val tertiaryContainer: String,
    val onTertiaryContainer: String,
    val surface: String,
    val onSurface: String,
    val surfaceVariant: String,
    val onSurfaceVariant: String,
    val background: String,
    val onBackground: String,
    val error: String,
    val onError: String,
    val outline: String,
)

@Serializable
data class CustomTheme(
    val name: String,
    val light: CustomThemeRoles,
    val dark: CustomThemeRoles,
) {
    /** Builds the scheme for [isDark], falling back to the default palette when any role is unparsable or illegible. */
    fun toColorScheme(isDark: Boolean): ColorScheme {
        val roles = if (isDark) dark else light
        val fallback = themeColorScheme(DefaultThemeColor, isDark, ThemePaletteStyle.TONAL_SPOT)
        val scheme =
            if (isDark) {
                darkColorScheme(
                    primary = roles.primary.colorOr(fallback.primary),
                    onPrimary = roles.onPrimary.colorOr(fallback.onPrimary),
                    primaryContainer = roles.primaryContainer.colorOr(fallback.primaryContainer),
                    onPrimaryContainer = roles.onPrimaryContainer.colorOr(fallback.onPrimaryContainer),
                    secondary = roles.secondary.colorOr(fallback.secondary),
                    onSecondary = roles.onSecondary.colorOr(fallback.onSecondary),
                    secondaryContainer = roles.secondaryContainer.colorOr(fallback.secondaryContainer),
                    onSecondaryContainer = roles.onSecondaryContainer.colorOr(fallback.onSecondaryContainer),
                    tertiary = roles.tertiary.colorOr(fallback.tertiary),
                    onTertiary = roles.onTertiary.colorOr(fallback.onTertiary),
                    tertiaryContainer = roles.tertiaryContainer.colorOr(fallback.tertiaryContainer),
                    onTertiaryContainer = roles.onTertiaryContainer.colorOr(fallback.onTertiaryContainer),
                    surface = roles.surface.colorOr(fallback.surface),
                    onSurface = roles.onSurface.colorOr(fallback.onSurface),
                    surfaceVariant = roles.surfaceVariant.colorOr(fallback.surfaceVariant),
                    onSurfaceVariant = roles.onSurfaceVariant.colorOr(fallback.onSurfaceVariant),
                    background = roles.background.colorOr(fallback.background),
                    onBackground = roles.onBackground.colorOr(fallback.onBackground),
                    error = roles.error.colorOr(fallback.error),
                    onError = roles.onError.colorOr(fallback.onError),
                    outline = roles.outline.colorOr(fallback.outline),
                )
            } else {
                lightColorScheme(
                    primary = roles.primary.colorOr(fallback.primary),
                    onPrimary = roles.onPrimary.colorOr(fallback.onPrimary),
                    primaryContainer = roles.primaryContainer.colorOr(fallback.primaryContainer),
                    onPrimaryContainer = roles.onPrimaryContainer.colorOr(fallback.onPrimaryContainer),
                    secondary = roles.secondary.colorOr(fallback.secondary),
                    onSecondary = roles.onSecondary.colorOr(fallback.onSecondary),
                    secondaryContainer = roles.secondaryContainer.colorOr(fallback.secondaryContainer),
                    onSecondaryContainer = roles.onSecondaryContainer.colorOr(fallback.onSecondaryContainer),
                    tertiary = roles.tertiary.colorOr(fallback.tertiary),
                    onTertiary = roles.onTertiary.colorOr(fallback.onTertiary),
                    tertiaryContainer = roles.tertiaryContainer.colorOr(fallback.tertiaryContainer),
                    onTertiaryContainer = roles.onTertiaryContainer.colorOr(fallback.onTertiaryContainer),
                    surface = roles.surface.colorOr(fallback.surface),
                    onSurface = roles.onSurface.colorOr(fallback.onSurface),
                    surfaceVariant = roles.surfaceVariant.colorOr(fallback.surfaceVariant),
                    onSurfaceVariant = roles.onSurfaceVariant.colorOr(fallback.onSurfaceVariant),
                    background = roles.background.colorOr(fallback.background),
                    onBackground = roles.onBackground.colorOr(fallback.onBackground),
                    error = roles.error.colorOr(fallback.error),
                    onError = roles.onError.colorOr(fallback.onError),
                    outline = roles.outline.colorOr(fallback.outline),
                )
            }
        if (scheme.isLegible(isDark)) return scheme
        Logger.w("Theme", "Custom theme \"$name\" is illegible; using the default palette")
        return fallback
    }
}

/**
 * A saved palette: the current seed color, palette style and theme mode under
 * a name. Applying one restores those three settings. Enum names are stored
 * as strings because [com.metrolist.shared.settings.ThemeMode] and
 * [com.metrolist.shared.settings.ThemePaletteStyle] are not serializable.
 */
@Serializable
data class SavedThemePalette(
    val name: String,
    val seedColor: Long,
    val paletteStyle: String,
    val themeMode: String,
)

private fun String.colorOr(fallback: Color): Color = parseHexColor() ?: fallback

private fun String.parseHexColor(): Color? {
    val hex = removePrefix("#")
    val value = hex.toLongOrNull(16) ?: return null
    return when (hex.length) {
        6 -> Color(0xFF000000L or value)
        8 -> Color(value)
        else -> null
    }
}
