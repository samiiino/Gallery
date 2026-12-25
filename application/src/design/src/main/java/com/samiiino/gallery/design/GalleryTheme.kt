package com.samiiino.gallery.design

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class GalleryPalette { DYNAMIC, VIOLET, INDIGO, BLUE, OCEAN, TEAL, FOREST, LIME, AMBER, ORANGE, RED, ROSE }

enum class GalleryThemeMode { SYSTEM, LIGHT, DARK }

internal fun resolveDarkTheme(themeMode: GalleryThemeMode, systemDark: Boolean): Boolean = when (themeMode) {
    GalleryThemeMode.SYSTEM -> systemDark
    GalleryThemeMode.LIGHT -> false
    GalleryThemeMode.DARK -> true
}

internal fun resolveStaticPalette(palette: GalleryPalette, sdkInt: Int): GalleryPalette? = when {
    palette != GalleryPalette.DYNAMIC -> palette
    sdkInt >= Build.VERSION_CODES.S -> null
    else -> GalleryPalette.VIOLET
}

internal fun resolveNamedColorScheme(palette: GalleryPalette, dark: Boolean): ColorScheme =
    requireNotNull(ReviewedNamedColorSchemes[palette]) {
        "Dynamic does not have a static named scheme"
    }.resolve(dark)

@OptIn(ExperimentalTextApi::class)
private val Rubik = FontFamily(
    listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold,
    ).map { weight ->
        Font(R.font.rubik, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

private fun TextStyle.rubik(weight: FontWeight) = copy(fontFamily = Rubik, fontWeight = weight)

private val DefaultTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.rubik(FontWeight.Medium),
        displayMedium = base.displayMedium.rubik(FontWeight.Medium),
        displaySmall = base.displaySmall.rubik(FontWeight.Medium),
        headlineLarge = base.headlineLarge.rubik(FontWeight.Medium),
        headlineMedium = base.headlineMedium.rubik(FontWeight.Medium),
        headlineSmall = base.headlineSmall.rubik(FontWeight.Medium),
        titleLarge = base.titleLarge.rubik(FontWeight.Medium),
        titleMedium = base.titleMedium.rubik(FontWeight.Medium),
        titleSmall = base.titleSmall.rubik(FontWeight.Medium),
        bodyLarge = base.bodyLarge.rubik(FontWeight.Normal),
        bodyMedium = base.bodyMedium.rubik(FontWeight.Normal),
        bodySmall = base.bodySmall.rubik(FontWeight.Normal),
        labelLarge = base.labelLarge.rubik(FontWeight.Medium),
        labelMedium = base.labelMedium.rubik(FontWeight.Medium),
        labelSmall = base.labelSmall.rubik(FontWeight.Medium),
        displayLargeEmphasized = base.displayLargeEmphasized.rubik(FontWeight.SemiBold),
        displayMediumEmphasized = base.displayMediumEmphasized.rubik(FontWeight.SemiBold),
        displaySmallEmphasized = base.displaySmallEmphasized.rubik(FontWeight.SemiBold),
        headlineLargeEmphasized = base.headlineLargeEmphasized.rubik(FontWeight.SemiBold),
        headlineMediumEmphasized = base.headlineMediumEmphasized.rubik(FontWeight.SemiBold),
        headlineSmallEmphasized = base.headlineSmallEmphasized.rubik(FontWeight.SemiBold),
        titleLargeEmphasized = base.titleLargeEmphasized.rubik(FontWeight.SemiBold),
        titleMediumEmphasized = base.titleMediumEmphasized.rubik(FontWeight.SemiBold),
        titleSmallEmphasized = base.titleSmallEmphasized.rubik(FontWeight.SemiBold),
        bodyLargeEmphasized = base.bodyLargeEmphasized.rubik(FontWeight.Medium),
        bodyMediumEmphasized = base.bodyMediumEmphasized.rubik(FontWeight.Medium),
        bodySmallEmphasized = base.bodySmallEmphasized.rubik(FontWeight.Medium),
        labelLargeEmphasized = base.labelLargeEmphasized.rubik(FontWeight.SemiBold),
        labelMediumEmphasized = base.labelMediumEmphasized.rubik(FontWeight.SemiBold),
        labelSmallEmphasized = base.labelSmallEmphasized.rubik(FontWeight.SemiBold),
    )
}

private fun TextStyle.unspaced() = copy(letterSpacing = 0.sp)

private val ArabicTypography = DefaultTypography.let { base ->
    base.copy(
        displayLarge = base.displayLarge.unspaced(),
        displayMedium = base.displayMedium.unspaced(),
        displaySmall = base.displaySmall.unspaced(),
        headlineLarge = base.headlineLarge.unspaced(),
        headlineMedium = base.headlineMedium.unspaced(),
        headlineSmall = base.headlineSmall.unspaced(),
        titleLarge = base.titleLarge.unspaced(),
        titleMedium = base.titleMedium.unspaced(),
        titleSmall = base.titleSmall.unspaced(),
        bodyLarge = base.bodyLarge.unspaced(),
        bodyMedium = base.bodyMedium.unspaced(),
        bodySmall = base.bodySmall.unspaced(),
        labelLarge = base.labelLarge.unspaced(),
        labelMedium = base.labelMedium.unspaced(),
        labelSmall = base.labelSmall.unspaced(),
        displayLargeEmphasized = base.displayLargeEmphasized.unspaced(),
        displayMediumEmphasized = base.displayMediumEmphasized.unspaced(),
        displaySmallEmphasized = base.displaySmallEmphasized.unspaced(),
        headlineLargeEmphasized = base.headlineLargeEmphasized.unspaced(),
        headlineMediumEmphasized = base.headlineMediumEmphasized.unspaced(),
        headlineSmallEmphasized = base.headlineSmallEmphasized.unspaced(),
        titleLargeEmphasized = base.titleLargeEmphasized.unspaced(),
        titleMediumEmphasized = base.titleMediumEmphasized.unspaced(),
        titleSmallEmphasized = base.titleSmallEmphasized.unspaced(),
        bodyLargeEmphasized = base.bodyLargeEmphasized.unspaced(),
        bodyMediumEmphasized = base.bodyMediumEmphasized.unspaced(),
        bodySmallEmphasized = base.bodySmallEmphasized.unspaced(),
        labelLargeEmphasized = base.labelLargeEmphasized.unspaced(),
        labelMediumEmphasized = base.labelMediumEmphasized.unspaced(),
        labelSmallEmphasized = base.labelSmallEmphasized.unspaced(),
    )
}

internal fun resolveTypography(language: String): Typography =
    if (language == "ar") ArabicTypography else DefaultTypography

internal val GalleryDisplayFont: FontFamily get() = Rubik

internal val GalleryExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun GalleryTheme(
    themeMode: GalleryThemeMode = GalleryThemeMode.SYSTEM,
    palette: GalleryPalette = GalleryPalette.DYNAMIC,
    content: @Composable () -> Unit,
) {
    val dark = resolveDarkTheme(themeMode, isSystemInDarkTheme())
    val scheme = resolveColorScheme(palette, dark)
    val colors = if (dark && GalleryDisplayOptions.pureBlack) scheme.pureBlack() else scheme
    val typography = resolveTypography(LocalConfiguration.current.locales.takeIf { !it.isEmpty }?.get(0)?.language ?: "en")
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        shapes = GalleryExpressiveShapes,
        typography = typography,
        content = content,
    )
}

/** Display choices that apply to every screen, kept current by the app module. */
object GalleryDisplayOptions {
    var pureBlack by mutableStateOf(false)
}

private fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080808),
    surfaceContainer = Color(0xFF0E0E0E),
)

@Composable
private fun resolveColorScheme(palette: GalleryPalette, dark: Boolean): ColorScheme {
    return when (val staticPalette = resolveStaticPalette(palette, Build.VERSION.SDK_INT)) {
        null -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                error("Android dynamic color requires API 31")
            }
            val context = LocalContext.current
            remember(context, dark) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
        }
        else -> resolveNamedColorScheme(staticPalette, dark)
    }
}
