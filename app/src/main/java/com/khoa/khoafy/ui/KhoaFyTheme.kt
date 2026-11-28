package com.khoa.khoafy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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

// Reactive primary accent color used across the entire KhoaFy UI
val SpotifyGreen: Color
    @Composable
    get() = LocalAccentColor.current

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
    content: @Composable () -> Unit
) {
    val colors = darkColorScheme(
        primary = accentColor,
        onPrimary = Color.Black,
        background = SpotifyBg,
        onBackground = SpotifyTextPrimary,
        surface = SpotifySurface,
        onSurface = SpotifyTextPrimary,
        surfaceVariant = SpotifySurfaceLight,
        onSurfaceVariant = SpotifyTextSecondary
    )
    CompositionLocalProvider(LocalAccentColor provides accentColor) {
        MaterialTheme(
            colorScheme = colors,
            typography = KhoaFyTypography,
            content = content
        )
    }
}
