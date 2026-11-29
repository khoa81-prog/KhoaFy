package com.khoa.khoafy.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoa.khoafy.R

val DefaultAccentGreen = Color(0xFF00BCD4)
val LosslessGold = Color(0xFFF5C542)

data class KhoaFyPalette(
    val bg: Color = Color(0xFF121212),
    val surface: Color = Color(0xFF181818),
    val surfaceLight: Color = Color(0xFF282828),
    val textPrimary: Color = Color(0xFFFFFFFF),
    val textSecondary: Color = Color(0xFFB3B3B3),
    val navBarBg: Color = Color(0xFF0E0E0E),
    val indicatorBg: Color = Color(0xFF282828),
    val primaryContainer: Color = Color(0xFF0E353B),
    val onPrimaryContainer: Color = Color(0xFFB8F3F8),
    val outline: Color = Color(0xFF3A3A3A)
)

enum class AppThemeColor(
    val id: String,
    val nameVi: String,
    val nameEn: String,
    val color: Color
) {
    GREEN("green", "Xanh lá", "Spotify Green", Color(0xFF1DB954)),
    BLUE("blue", "Xanh dương", "Ocean Blue", Color(0xFF2196F3)),
    CYAN("cyan", "Xanh ngọc", "Cyber Teal", Color(0xFF00BCD4)),
    ORANGE("orange", "Cam vàng", "Sunset Gold", Color(0xFFFF9800)),
    RED("red", "Đỏ ruby", "Crimson Red", Color(0xFFE53935)),
    PURPLE("purple", "Tím hoàng gia", "Royal Purple", Color(0xFFA855F7)),
    PINK("pink", "Hồng cánh sen", "Rose Pink", Color(0xFFEC4899));

    companion object {
        fun fromId(id: String): AppThemeColor = entries.firstOrNull { it.id == id } ?: CYAN
    }
}

val LocalAccentColor = staticCompositionLocalOf { DefaultAccentGreen }
val LocalUiStyle = staticCompositionLocalOf { "material_you" }
val LocalKhoaFyPalette = staticCompositionLocalOf { KhoaFyPalette() }

// Reactive colors used across the entire KhoaFy UI (automatically adapt to Classic, Liquid Glass, Material You & Cover Art!)
val SpotifyGreen: Color
    @Composable
    get() = LocalAccentColor.current

val SpotifyBg: Color
    @Composable
    get() = LocalKhoaFyPalette.current.bg

val SpotifySurface: Color
    @Composable
    get() = LocalKhoaFyPalette.current.surface

val SpotifySurfaceLight: Color
    @Composable
    get() = LocalKhoaFyPalette.current.surfaceLight

val SpotifyTextPrimary: Color
    @Composable
    get() = LocalKhoaFyPalette.current.textPrimary

val SpotifyTextSecondary: Color
    @Composable
    get() = LocalKhoaFyPalette.current.textSecondary

val activeUiStyle: String
    @Composable
    get() = LocalUiStyle.current

val isLiquidGlass: Boolean
    @Composable
    get() = LocalUiStyle.current == "liquid_glass"

val isMaterialYou: Boolean
    @Composable
    get() = LocalUiStyle.current == "material_you"

/**
 * Apple iOS 26-inspired Liquid Glass surface:
 * layered translucent base + specular top-to-bottom sheen + luminous rim border.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape,
    tintColor: Color = Color(0xFF14181F),
    tintWeight: Float = 0.0f,
    accentGlow: Color = Color.Transparent,
    baseAlpha: Float = 0.72f,
    borderWidth: Dp = 1.dp
): Modifier {
    val blendedBase = if (tintWeight > 0f && accentGlow != Color.Transparent) {
        lerp(tintColor, accentGlow, tintWeight)
    } else {
        tintColor
    }
    return this
        .clip(shape)
        .background(blendedBase.copy(alpha = baseAlpha))
        .background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.25f),
                    0.38f to Color.White.copy(alpha = 0.06f),
                    0.65f to Color.White.copy(alpha = 0.02f),
                    1.0f to Color.White.copy(alpha = 0.11f)
                )
            )
        )
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.10f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.05f)
                )
            )
        )
        .border(
            width = borderWidth,
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.56f),
                    0.45f to Color.White.copy(alpha = 0.14f),
                    1.0f to Color.White.copy(alpha = 0.30f)
                )
            ),
            shape = shape
        )
}

val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold)
)

private val KhoaFyTypography = Typography(
    displayLarge = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    bodySmall = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelMedium = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Medium, fontSize = 11.sp)
)

@Composable
fun KhoaFyTheme(
    accentColor: Color = DefaultAccentGreen,
    themeId: String = "cover_art",
    uiStyle: String = "material_you",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val smoothSeed by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 750),
        label = "khoafy_seed_color"
    )

    val useDynamicWallpaper = (uiStyle == "material_you" && themeId == "dynamic" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    val isCoverArtTheme = (themeId == "cover_art")

    val (colorScheme, resolvedAccent, palette) = when {
        useDynamicWallpaper -> {
            val dyn = dynamicDarkColorScheme(context)
            val pal = KhoaFyPalette(
                bg = dyn.background,
                surface = dyn.surfaceContainer,
                surfaceLight = dyn.surfaceContainerHigh,
                textPrimary = dyn.onBackground,
                textSecondary = dyn.onSurfaceVariant,
                navBarBg = dyn.surfaceContainerLow,
                indicatorBg = dyn.secondaryContainer,
                primaryContainer = dyn.primaryContainer,
                onPrimaryContainer = dyn.onPrimaryContainer,
                outline = dyn.outline
            )
            Triple(dyn, dyn.primary, pal)
        }
        uiStyle == "material_you" -> {
            // Synthesized Material 3 Tonal Dark Palette harmonized gently with cover art or selected seed
            val pastelPrimary = if (isCoverArtTheme) lerp(smoothSeed, Color.White, 0.24f) else lerp(smoothSeed, Color.White, 0.34f)
            val tonalBg = lerp(Color(0xFF0E1116), smoothSeed, if (isCoverArtTheme) 0.10f else 0.06f)
            val tonalSurface = lerp(Color(0xFF171B22), smoothSeed, if (isCoverArtTheme) 0.16f else 0.11f)
            val tonalSurfaceHigh = lerp(Color(0xFF212731), smoothSeed, if (isCoverArtTheme) 0.22f else 0.16f)
            val tonalNav = lerp(Color(0xFF13171E), smoothSeed, if (isCoverArtTheme) 0.14f else 0.10f)
            val tonalIndicator = lerp(Color(0xFF202632), smoothSeed, 0.30f)
            val tonalPrimaryCont = lerp(Color(0xFF1B222D), smoothSeed, 0.40f)
            val tonalOnPrimaryCont = lerp(smoothSeed, Color.White, 0.82f)
            val tonalOutline = lerp(Color(0xFF424856), smoothSeed, 0.24f)
            val tonalOnBg = lerp(Color.White, smoothSeed, 0.05f)
            val tonalSecondaryText = lerp(Color(0xFFC2C6D1), smoothSeed, 0.16f)

            val scheme = darkColorScheme(
                primary = pastelPrimary,
                onPrimary = lerp(Color.Black, smoothSeed, 0.15f),
                primaryContainer = tonalPrimaryCont,
                onPrimaryContainer = tonalOnPrimaryCont,
                secondary = lerp(smoothSeed, Color(0xFFBDC7DC), 0.45f),
                secondaryContainer = tonalIndicator,
                onSecondaryContainer = tonalOnPrimaryCont,
                background = tonalBg,
                onBackground = tonalOnBg,
                surface = tonalSurface,
                onSurface = tonalOnBg,
                surfaceVariant = tonalSurfaceHigh,
                onSurfaceVariant = tonalSecondaryText,
                outline = tonalOutline
            )
            val pal = KhoaFyPalette(
                bg = tonalBg,
                surface = tonalSurface,
                surfaceLight = tonalSurfaceHigh,
                textPrimary = tonalOnBg,
                textSecondary = tonalSecondaryText,
                navBarBg = tonalNav,
                indicatorBg = tonalIndicator,
                primaryContainer = tonalPrimaryCont,
                onPrimaryContainer = tonalOnPrimaryCont,
                outline = tonalOutline
            )
            Triple(scheme, pastelPrimary, pal)
        }
        uiStyle == "liquid_glass" -> {
            val glassBg = if (isCoverArtTheme) lerp(Color(0xFF070A0D), smoothSeed, 0.09f) else Color(0xFF070A0D)
            val glassSurf = if (isCoverArtTheme) lerp(Color(0xFF11161D), smoothSeed, 0.13f) else Color(0xFF12161C)
            val glassSurfLight = if (isCoverArtTheme) lerp(Color(0xFF1C232D), smoothSeed, 0.18f) else Color(0xFF1E242D)
            val glassAccent = if (isCoverArtTheme) lerp(smoothSeed, Color.White, 0.18f) else smoothSeed
            val scheme = darkColorScheme(
                primary = glassAccent,
                onPrimary = Color.Black,
                background = glassBg,
                onBackground = Color.White,
                surface = glassSurf,
                onSurface = Color.White,
                surfaceVariant = glassSurfLight,
                onSurfaceVariant = Color(0xFFB8BDC7)
            )
            val pal = KhoaFyPalette(
                bg = glassBg,
                surface = glassSurf,
                surfaceLight = glassSurfLight,
                textPrimary = Color.White,
                textSecondary = Color(0xFFB8BDC7),
                navBarBg = lerp(Color(0xFF0A0E14), smoothSeed, if (isCoverArtTheme) 0.10f else 0.0f),
                indicatorBg = glassAccent.copy(alpha = 0.22f),
                primaryContainer = lerp(Color(0xFF141E26), smoothSeed, 0.32f),
                onPrimaryContainer = lerp(smoothSeed, Color.White, 0.80f)
            )
            Triple(scheme, glassAccent, pal)
        }
        else -> {
            val cBg = if (isCoverArtTheme) lerp(Color(0xFF101114), smoothSeed, 0.08f) else Color(0xFF121212)
            val cSurf = if (isCoverArtTheme) lerp(Color(0xFF18191D), smoothSeed, 0.12f) else Color(0xFF181818)
            val cSurfLight = if (isCoverArtTheme) lerp(Color(0xFF26282E), smoothSeed, 0.16f) else Color(0xFF282828)
            val cAccent = if (isCoverArtTheme) lerp(smoothSeed, Color.White, 0.16f) else smoothSeed
            val scheme = darkColorScheme(
                primary = cAccent,
                onPrimary = Color.Black,
                background = cBg,
                onBackground = Color.White,
                surface = cSurf,
                onSurface = Color.White,
                surfaceVariant = cSurfLight,
                onSurfaceVariant = Color(0xFFB6BAC2)
            )
            val pal = KhoaFyPalette(
                bg = cBg,
                surface = cSurf,
                surfaceLight = cSurfLight,
                textPrimary = Color.White,
                textSecondary = Color(0xFFB6BAC2),
                navBarBg = if (isCoverArtTheme) lerp(Color(0xFF0D0E11), smoothSeed, 0.09f) else Color(0xFF0E0E0E),
                indicatorBg = cSurfLight,
                primaryContainer = lerp(Color(0xFF1B2420), smoothSeed, 0.34f),
                onPrimaryContainer = lerp(smoothSeed, Color.White, 0.82f)
            )
            Triple(scheme, cAccent, pal)
        }
    }

    CompositionLocalProvider(
        LocalAccentColor provides resolvedAccent,
        LocalUiStyle provides uiStyle,
        LocalKhoaFyPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KhoaFyTypography,
            content = content
        )
    }
}
