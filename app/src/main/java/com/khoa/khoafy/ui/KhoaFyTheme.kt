package com.khoa.khoafy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.khoa.khoafy.R

val SpotifyBg = Color(0xFF121212)
val SpotifySurface = Color(0xFF181818)
val SpotifySurfaceLight = Color(0xFF282828)
val DefaultAccentGreen = Color(0xFF1DB954)
val LosslessGold = Color(0xFFF5C542)
val SpotifyTextPrimary = Color(0xFFFFFFFF)
val SpotifyTextSecondary = Color(0xFFB3B3B3)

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
        fun fromId(id: String): AppThemeColor = entries.firstOrNull { it.id == id } ?: GREEN
    }
}

val LocalAccentColor = staticCompositionLocalOf { DefaultAccentGreen }
val LocalLiquidGlass = staticCompositionLocalOf { false }

// Reactive primary accent color used across the entire KhoaFy UI
val SpotifyGreen: Color
    @Composable
    get() = LocalAccentColor.current

val isLiquidGlass: Boolean
    @Composable
    get() = LocalLiquidGlass.current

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
                colors = listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        )
        .border(
            width = borderWidth,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.24f)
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
    liquidGlass: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = darkColorScheme(
        primary = accentColor,
        onPrimary = Color.Black,
        background = if (liquidGlass) Color(0xFF070A0D) else SpotifyBg,
        onBackground = SpotifyTextPrimary,
        surface = if (liquidGlass) Color(0xFF12161C) else SpotifySurface,
        onSurface = SpotifyTextPrimary,
        surfaceVariant = if (liquidGlass) Color(0xFF1E242D) else SpotifySurfaceLight,
        onSurfaceVariant = SpotifyTextSecondary
    )
    CompositionLocalProvider(
        LocalAccentColor provides accentColor,
        LocalLiquidGlass provides liquidGlass
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = KhoaFyTypography,
            content = content
        )
    }
}
