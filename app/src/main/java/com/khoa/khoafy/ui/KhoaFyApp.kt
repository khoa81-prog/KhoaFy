@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.khoa.khoafy.ui

import android.app.Activity
import android.os.Build
import android.content.Intent
import android.speech.RecognizerIntent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.sin
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.path

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.mediarouter.app.MediaRouteButton
import android.graphics.Bitmap
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.google.android.gms.cast.framework.CastButtonFactory
import com.khoa.khoafy.data.*
import com.khoa.khoafy.player.AudioCacheManager
import com.khoa.khoafy.player.PlaybackUiState
import com.khoa.khoafy.player.PlayerStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class NavTab(val label: String) {
    HOME("Trang chủ"),
    SEARCH("Tìm kiếm"),
    LIBRARY("Thư viện"),
    AURRAL("Aurral")
}

enum class HomeFilter(val label: String) {
    ALL("Tất cả"),
    DAILY_MIX("Your mixes"),
    RECENT("Gần đây"),
    MOST_PLAYED("Nghe nhiều"),
    SELF_HOSTED("Tự host"),
    FAVORITES("Yêu thích"),
    ARTISTS("Nghệ sĩ")
}


private val LocalOnSongLongPress = staticCompositionLocalOf<((Song) -> Unit)?> { null }

// YTM-style "Play Next" icon: L-shaped arrow curving UP-RIGHT on the left + 3 horizontal lines on the right
private val PlayNextQueueIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "PlayNextQueue",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Vertical stem going up and turning right into top-left arrow
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.5f, 18.5f)
            lineTo(4.5f, 7.5f)
            lineTo(9.5f, 7.5f)
        }
        // Arrowhead pointing right at top
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7.2f, 5.2f)
            lineTo(9.8f, 7.5f)
            lineTo(7.2f, 9.8f)
        }
        // 3 horizontal queue lines on the right
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(13.0f, 7.5f)
            lineTo(20.5f, 7.5f)
            moveTo(9.5f, 12.5f)
            lineTo(20.5f, 12.5f)
            moveTo(9.5f, 17.5f)
            lineTo(20.5f, 17.5f)
        }
    }.build()
}

// YTM-style "Add to Queue" icon: L-shaped arrow curving DOWN-RIGHT on the left + 3 horizontal lines on the right
private val AddToQueueBottomIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "AddToQueueBottom",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Vertical stem going down and turning right into bottom-left arrow
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.5f, 5.5f)
            lineTo(4.5f, 16.5f)
            lineTo(9.5f, 16.5f)
        }
        // Arrowhead pointing right at bottom
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7.2f, 14.2f)
            lineTo(9.8f, 16.5f)
            lineTo(7.2f, 18.8f)
        }
        // 3 horizontal queue lines on the right
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(9.5f, 6.5f)
            lineTo(20.5f, 6.5f)
            moveTo(9.5f, 11.5f)
            lineTo(20.5f, 11.5f)
            moveTo(13.0f, 16.5f)
            lineTo(20.5f, 16.5f)
        }
    }.build()
}


// Compact crisp source badge button (50% size) placed at bottom-right of Cover Art,
// replacing the old 'i' button while preserving 100% of Album Info + Song Radio tap behavior.
private val HddBadgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HddBadge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Hard drive body
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(5.5f, 4.5f)
            lineTo(18.5f, 4.5f)
            lineTo(18.5f, 19.5f)
            lineTo(5.5f, 19.5f)
            close()
        }
        // Platter circle
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.7f
        ) {
            moveTo(12f, 7.2f)
            arcTo(3.6f, 3.6f, 0f, true, true, 11.99f, 7.2f)
            close()
        }
        // Spindle dot & status bar at bottom
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(12f, 10.7f)
            lineTo(12f, 10.9f)
            moveTo(8.5f, 17.0f)
            lineTo(15.5f, 17.0f)
        }
    }.build()
}

private val YtmBadgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "YtmBadge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Outer white ring (YouTube Music style)
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.7f
        ) {
            moveTo(12f, 5.2f)
            arcTo(6.8f, 6.8f, 0f, true, true, 11.99f, 5.2f)
            close()
        }
        // Center white play triangle
        path(fill = SolidColor(Color.White)) {
            moveTo(10.0f, 8.8f)
            lineTo(15.6f, 12.0f)
            lineTo(10.0f, 15.2f)
            close()
        }
    }.build()
}

private val YtBadgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "YtBadge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Play triangle for standard YouTube
        path(fill = SolidColor(Color.White)) {
            moveTo(9.4f, 7.8f)
            lineTo(16.6f, 12.0f)
            lineTo(9.4f, 16.2f)
            close()
        }
    }.build()
}

@Composable
private fun SourceInfoBadgeButton(
    song: Song,
    size: Dp,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val lowId = song.id.trim().lowercase()
    val lowCov = song.coverArtId?.trim()?.lowercase().orEmpty()
    val lowGenre = song.genre.trim().lowercase()
    val lowPath = song.path.trim().lowercase()
    val isOnline = !lowId.startsWith("hdd") && !lowCov.startsWith("hdd") && song.isOnlineSource
    val isYt = isOnline && (
        lowGenre == "youtube" ||
            lowId.startsWith("yt_") ||
            (lowPath.contains("youtube/") && !lowPath.contains("youtube music"))
        )
    val isYtm = isOnline && !isYt

    val bgCol = when {
        isYtm -> Color(0xFFE5192D).copy(alpha = 0.90f)
        isYt -> Color(0xFFFF0000).copy(alpha = 0.88f)
        else -> Color(0xFF0F8B6D).copy(alpha = 0.90f)
    }
    val badgeShape = if (isYt) RoundedCornerShape(7.dp) else CircleShape
    val iconVec = when {
        isYtm -> YtmBadgeIcon
        isYt -> YtBadgeIcon
        else -> HddBadgeIcon
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(badgeShape)
            .background(bgCol)
            .border(1.dp, Color.White.copy(alpha = 0.55f), badgeShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconVec,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.68f)
        )
    }
}

enum class LibraryFilter(val label: String) {
    PLAYLISTS("Playlist"),
    HDD_LOSSLESS("Chất lượng cao"),
    LIKED("Đã thích"),
    DOWNLOADED("Đã tải"),
    ARTISTS("Nghệ sĩ"),
    ALBUMS("Album")
}

@Composable
fun CoverArtBox(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackIcon: ImageVector = Icons.Rounded.MusicNote,
    fallbackGradient: List<Color> = listOf(Color(0xFF2E3B33), Color(0xFF1A1A1A)),
    fallbackQuery: String? = null
) {
    val context = LocalContext.current
    val effectiveQuery = remember(fallbackQuery, contentDescription) {
        val raw = fallbackQuery?.takeIf { it.isNotBlank() }
            ?: contentDescription?.takeIf {
                it.isNotBlank() && !it.equals("Cover", true) && !it.equals("Album", true)
            }
        raw?.trim().orEmpty()
    }
    var primaryFailed by remember(url) { mutableStateOf(url.isNullOrBlank()) }
    var autoArtUrl by remember(url, effectiveQuery) {
        mutableStateOf(
            if (url.isNullOrBlank()) MissingArtworkResolver.peekCached(context, effectiveQuery) else null
        )
    }

    LaunchedEffect(primaryFailed, effectiveQuery) {
        if (primaryFailed && autoArtUrl == null && effectiveQuery.isNotBlank()) {
            autoArtUrl = MissingArtworkResolver.resolve(context, effectiveQuery)
        }
    }

    val activeUrl = if (!primaryFailed && !url.isNullOrBlank()) url else autoArtUrl

    if (activeUrl.isNullOrBlank()) {
        Box(
            modifier = modifier.background(Brush.linearGradient(fallbackGradient)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                fallbackIcon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxSize(0.42f)
            )
        }
    } else {
        val request = remember(activeUrl) {
            ImageRequest.Builder(context)
                .data(activeUrl)
                .crossfade(false)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(SpotifySurfaceLight),
            onError = {
                if (!primaryFailed) {
                    primaryFailed = true
                }
            },
            error = {
                Box(
                    modifier = Modifier.fillMaxSize().background(Brush.linearGradient(fallbackGradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        fallbackIcon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxSize(0.42f)
                    )
                }
            }
        )
    }
}

// Sleek Spotify-style Progress Seek Bar (crisp white dot + thin rounded track)
@Composable
fun WaveformSeekBar(
    value: Float,
    songId: String,
    isPlaying: Boolean,
    accentColor: Color,
    glassMode: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    val barCount = 56
    val barHeights = remember(songId) {
        val seed = songId.hashCode().toLong()
        List(barCount) { idx ->
            val pos = idx.toFloat() / (barCount - 1).coerceAtLeast(1)
            val env = (0.34f + 0.66f * sin(pos * Math.PI).toFloat()).coerceIn(0.30f, 1f)
            val h = abs(((seed * 1103515245L + idx * 1234567L) xor (idx * 2654435761L)) % 1000L).toFloat() / 1000f
            val wave = 0.24f + 0.76f * (0.52f * h + 0.48f * abs(sin(idx * 0.58f + (seed % 19))).toFloat())
            (wave * env).coerceIn(0.18f, 1.0f)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "waveform_phase")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase_val"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(frac)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onValueChangeFinished() },
                    onDragCancel = { onValueChangeFinished() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(frac)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val step = w / barCount
            val barWidth = (step * 0.54f).coerceAtLeast(2.4f)
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
            val activeX = clamped * w

            for (i in 0 until barCount) {
                val cx = i * step + step * 0.5f
                val left = cx - barWidth / 2f
                val isPlayed = cx <= activeX
                // Subtle Apple Music-style living pulse near active playhead while playing
                val distToHead = abs(cx - activeX) / (w * 0.14f).coerceAtLeast(1f)
                val pulseFactor = if (isPlaying && distToHead < 1.0f) {
                    1.0f + (1.0f - distToHead) * 0.24f * sin(animPhase + i * 0.75f).toFloat()
                } else {
                    1.0f
                }
                val barH = (h * 0.86f * barHeights[i] * pulseFactor).coerceIn(barWidth, h * 0.94f)
                val top = (h - barH) / 2f

                val color = when {
                    isPlayed && glassMode -> lerp(Color.White, accentColor, 0.50f)
                    isPlayed -> accentColor
                    glassMode -> Color.White.copy(alpha = 0.28f)
                    else -> Color.White.copy(alpha = 0.24f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = radius
                )
            }

            // Crisp luminous playhead cursor
            val headW = (barWidth * 1.15f).coerceAtLeast(3.4f)
            val headX = activeX.coerceIn(headW / 2f, w - headW / 2f)
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(headX - headW / 2f, h * 0.04f),
                size = Size(headW, h * 0.92f),
                cornerRadius = CornerRadius(headW / 2f, headW / 2f)
            )
        }
    }
}

@Composable
fun SpotifySeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(frac)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onValueChangeFinished() },
                    onDragCancel = { onValueChangeFinished() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(frac)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val totalWidth = maxWidth
        // Inactive track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.25f))
        )
        // Active track
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SpotifyTextPrimary)
        )
        // Circular thumb
        val thumbSize = 13.dp
        val thumbOffset = ((totalWidth - thumbSize) * clamped).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(SpotifyTextPrimary)
        )
    }
}

@Composable
fun GoogleCastRouteButton(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.size(40.dp),
        factory = { ctx ->
            MediaRouteButton(ctx).apply {
                try {
                    CastButtonFactory.setUpMediaRouteButton(ctx, this)
                } catch (_: Throwable) {
                }
            }
        }
    )
}

@Composable
fun SpeakerPickerDialog(
    state: PlaybackUiState,
    player: PlayerStateHolder,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) {
        player.scanDlnaDevices()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Phát qua loa mạng", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GoogleCastRouteButton()
                    IconButton(onClick = { player.scanDlnaDevices() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Quét lại", tint = SpotifyGreen)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (state.castDeviceName == null) SpotifyGreen.copy(alpha = 0.2f) else SpotifySurfaceLight)
                        .clickable {
                            player.disconnectRemotePlayback()
                            onDismiss()
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (state.castDeviceName == null) SpotifyGreen else SpotifyTextPrimary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Thiết bị này (Trực tiếp)",
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.castDeviceName == null) SpotifyGreen else SpotifyTextPrimary
                        )
                        Text("Loa điện thoại / Màn hình xe", fontSize = 12.sp, color = SpotifyTextSecondary)
                    }
                }

                if (state.activeDlnaDevice != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpotifySurfaceLight)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "Âm lượng loa: ${state.dlnaVolume}%",
                            fontSize = 13.sp,
                            color = SpotifyGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = state.dlnaVolume.toFloat(),
                            onValueChange = { player.setDlnaVolume(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = SpotifyGreen,
                                activeTrackColor = SpotifyGreen
                            )
                        )
                    }
                }

                Text(
                    "Loa UPnP / DLNA (Edifier MS50A...)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SpotifyTextSecondary
                )

                if (state.isScanningDlna) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SpotifyGreen, strokeWidth = 2.dp)
                        Text("Đang quét loa UPnP / DLNA...", fontSize = 13.sp, color = SpotifyTextSecondary)
                    }
                }

                if (!state.isScanningDlna && state.dlnaDevices.isEmpty()) {
                    Text(
                        "Chưa tìm thấy loa UPnP/DLNA. Hãy đảm bảo cùng Wi-Fi với loa (tắt VPN nếu đang bật) rồi bấm Quét lại.",
                        fontSize = 12.sp,
                        color = SpotifyTextSecondary
                    )
                }

                state.dlnaDevices.forEach { dev ->
                    val isSelected = state.activeDlnaDevice?.id == dev.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) SpotifyGreen.copy(alpha = 0.2f) else SpotifySurfaceLight)
                            .clickable {
                                player.selectDlnaDevice(dev)
                                onDismiss()
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Speaker,
                            contentDescription = null,
                            tint = if (isSelected) SpotifyGreen else SpotifyTextPrimary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                dev.name,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) SpotifyGreen else SpotifyTextPrimary
                            )
                            if (dev.model.isNotBlank()) {
                                Text(dev.model, fontSize = 12.sp, color = SpotifyTextSecondary)
                            }
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = SpotifyGreen)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = SpotifyGreen)
            }
        }
    )
}

@Composable
fun SleepTimerDialog(
    remainingSec: Int,
    onSelectMinutes: (Int) -> Unit,
    onAfterCurrentTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Text("Hẹn giờ tắt nhạc", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (remainingSec != 0) {
                    Text(
                        if (remainingSec == -1) "Đang bật: Tắt sau khi hết bài hiện tại"
                        else "Đang đếm ngược: ${remainingSec / 60} phút ${remainingSec % 60} giây",
                        color = SpotifyGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                options.forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpotifySurfaceLight)
                            .clickable {
                                onSelectMinutes(mins)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = SpotifyTextSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("$mins phút", color = SpotifyTextPrimary, fontWeight = FontWeight.Medium)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SpotifySurfaceLight)
                        .clickable {
                            onAfterCurrentTrack()
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SpotifyTextSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Khi hết bài hiện tại", color = SpotifyTextPrimary, fontWeight = FontWeight.Medium)
                }
                if (remainingSec != 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF3A1E1E))
                            .clickable {
                                onCancel()
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Hủy hẹn giờ", color = Color(0xFFFF6B6B), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = SpotifyGreen)
            }
        }
    )
}

@Composable
fun ImportPlaylistDialog(
    client: SubsonicClient,
    onImported: () -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    var playlistUrl by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<ImportProgress?>(null) }
    var result by remember { mutableStateOf<ImportResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text(str.importDialogTitle, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    str.importDialogDesc,
                    color = SpotifyTextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = playlistUrl,
                    onValueChange = { playlistUrl = it },
                    label = { Text(str.importUrlLabel) },
                    placeholder = { Text("https://open.spotify.com/playlist/...") },
                    enabled = !isImporting,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text(str.importNameLabel) },
                    enabled = !isImporting,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isImporting && progress != null) {
                    val p = progress!!
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            p.stage,
                            color = SpotifyGreen,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (p.total > 0) {
                            LinearProgressIndicator(
                                progress = { (p.current.toFloat() / p.total.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = SpotifyGreen,
                                trackColor = SpotifySurfaceLight
                            )
                            Text(
                                str.importProgressMatched(p.matched, p.total),
                                color = SpotifyTextSecondary,
                                fontSize = 11.sp
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                color = SpotifyGreen,
                                trackColor = SpotifySurfaceLight
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                }

                if (result != null) {
                    val r = result!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpotifyGreen.copy(alpha = 0.14f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            str.importSuccessFrom(r.source),
                            color = SpotifyGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            str.importMatchedSummary(r.playlistName, r.matchedCount, r.totalFound),
                            color = SpotifyTextPrimary,
                            fontSize = 12.sp
                        )
                        if (r.unmatchedSample.isNotEmpty()) {
                            Text(
                                "${str.importNotFoundPrefix} ${r.unmatchedSample.joinToString(", ")}",
                                color = SpotifyTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (result != null) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(str.importDoneBtn, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        errorMsg = null
                        result = null
                        isImporting = true
                        scope.launch {
                            val res = PlaylistImporter.importFromUrl(
                                rawUrl = playlistUrl,
                                customName = customName,
                                client = client,
                                onProgress = { prog -> progress = prog }
                            )
                            isImporting = false
                            if (res.isSuccess) {
                                result = res.getOrNull()
                                onImported()
                            } else {
                                errorMsg = res.exceptionOrNull()?.message ?: "Nhập playlist thất bại."
                            }
                        }
                    },
                    enabled = !isImporting && playlistUrl.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(if (isImporting) str.importRunningBtn else str.importStartBtn, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!isImporting && result == null) {
                TextButton(onClick = onDismiss) {
                    Text("Hủy", color = SpotifyTextSecondary)
                }
            }
        }
    )
}

@Composable
private fun homeSectionDisplayName(sectionId: String): String {
    val str = LocalStrings.current
    return when (sectionId) {
        HomeSectionIds.QUICK_GRID -> str.homeSecQuickGrid
        HomeSectionIds.RECENTLY_PLAYED -> str.recentlyPlayed
        HomeSectionIds.DAILY_MIX -> str.dailyMixHeader
        HomeSectionIds.RECENT_ALBUMS -> str.recentAlbums
        HomeSectionIds.MOST_PLAYED -> str.mostPlayed
        HomeSectionIds.SELF_HOSTED -> str.selfHostedMusic
        HomeSectionIds.ARTISTS -> str.favoriteArtists
        HomeSectionIds.FAVORITE_SONGS -> str.favoriteSongs
        HomeSectionIds.YOUR_PLAYLISTS -> str.yourPlaylists
        HomeSectionIds.NEWEST_ALBUMS -> str.newlyAddedAlbums
        HomeSectionIds.QUICK_PICKS -> str.quickPicks
        else -> sectionId
    }
}

@Composable
fun HomeLayoutDialog(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var order by remember(settings.homeSectionOrder) { mutableStateOf(settings.homeSectionOrder) }
    var hidden by remember(settings.hiddenHomeSections) { mutableStateOf(settings.hiddenHomeSections) }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }

    fun applyChange(newOrder: List<String>, newHidden: Set<String>) {
        order = newOrder
        hidden = newHidden
        onUpdateSettings(settings.copy(homeSectionOrder = newOrder, hiddenHomeSections = newHidden))
    }

    val latestOrder by rememberUpdatedState(order)
    val latestHidden by rememberUpdatedState(hidden)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Column {
                Text(str.homeLayoutTitle, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(str.homeLayoutDialogDesc, color = SpotifyTextSecondary, fontSize = 12.sp)
            }
        },
        text = {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    offset.y.toInt() in item.offset..(item.offset + item.size)
                                }
                                if (hit != null && hit.index in latestOrder.indices) {
                                    draggingIndex = hit.index
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val curIdx = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                dragOffsetY += dragAmount.y

                                val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == curIdx }
                                val stepPx = (itemInfo?.size ?: 130).toFloat().coerceAtLeast(76f)

                                if (dragOffsetY > stepPx * 0.65f && curIdx < latestOrder.lastIndex) {
                                    val mutable = latestOrder.toMutableList()
                                    val moved = mutable.removeAt(curIdx)
                                    mutable.add(curIdx + 1, moved)
                                    applyChange(mutable, latestHidden)
                                    draggingIndex = curIdx + 1
                                    dragOffsetY -= stepPx
                                } else if (dragOffsetY < -stepPx * 0.65f && curIdx > 0) {
                                    val mutable = latestOrder.toMutableList()
                                    val moved = mutable.removeAt(curIdx)
                                    mutable.add(curIdx - 1, moved)
                                    applyChange(mutable, latestHidden)
                                    draggingIndex = curIdx - 1
                                    dragOffsetY += stepPx
                                }
                            },
                            onDragEnd = {
                                draggingIndex = null
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggingIndex = null
                                dragOffsetY = 0f
                            }
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(order, key = { _, id -> id }) { idx, secId ->
                    val isVisible = secId !in hidden
                    val isDragging = draggingIndex == idx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.03f else 1f
                                scaleY = if (isDragging) 1.03f else 1f
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDragging) Color(0xFF333333) else SpotifySurfaceLight)
                            .then(
                                if (isDragging) {
                                    Modifier.border(1.5.dp, SpotifyGreen, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.DragHandle,
                            contentDescription = null,
                            tint = if (isDragging) SpotifyGreen else Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                homeSectionDisplayName(secId),
                                color = if (isVisible) SpotifyTextPrimary else SpotifyTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = isVisible,
                            onCheckedChange = { checked ->
                                val nextHidden = if (checked) hidden - secId else hidden + secId
                                applyChange(order, nextHidden)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = SpotifyGreen
                            )
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    applyChange(HomeSectionIds.DEFAULT_ORDER, emptySet())
                }
            ) {
                Text(str.resetDefaultBtn, color = SpotifyTextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(str.closeLabel, color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private data class EqPresetSpec(
    val id: String,
    val label: String,
    val bandsDb: List<Int>
)

private val EqPresets = listOf(
    EqPresetSpec("flat", "Flat", listOf(0, 0, 0, 0, 0)),
    EqPresetSpec("bolero", "Bolero / Vocal", listOf(2, 1, 3, 2, 1)),
    EqPresetSpec("bass", "Bass Boost", listOf(7, 4, 0, 1, 2)),
    EqPresetSpec("car", "Car / Alpine", listOf(5, 2, -1, 3, 4)),
    EqPresetSpec("acoustic", "Acoustic", listOf(3, 2, 1, 3, 2)),
    EqPresetSpec("pop", "Pop", listOf(-1, 2, 4, 2, -1)),
    EqPresetSpec("rock", "Rock", listOf(5, 3, -1, 3, 5)),
    EqPresetSpec("jazz", "Jazz", listOf(3, 2, -1, 2, 4))
)

private val EqBandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")

@Composable
fun EqualizerDialog(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    var enabled by remember(settings.eqEnabled) { mutableStateOf(settings.eqEnabled) }
    var preset by remember(settings.eqPreset) { mutableStateOf(settings.eqPreset) }
    var bands by remember(settings.eqBandsDb) {
        mutableStateOf(if (settings.eqBandsDb.size == 5) settings.eqBandsDb else listOf(0, 0, 0, 0, 0))
    }

    fun pushUpdate(newEn: Boolean, newPreset: String, newBands: List<Int>) {
        enabled = newEn
        preset = newPreset
        bands = newBands
        onUpdateSettings(settings.copy(eqEnabled = newEn, eqPreset = newPreset, eqBandsDb = newBands))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(str.eqDialogTitle, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SpotifySurfaceLight)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(str.eqEnableSwitch, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Switch(
                        checked = enabled,
                        onCheckedChange = { pushUpdate(it, preset, bands) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = SpotifyGreen)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EqPresets) { p ->
                        val selected = preset == p.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) SpotifyGreen else SpotifySurfaceLight)
                                .clickable { pushUpdate(true, p.id, p.bandsDb) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                p.label,
                                color = if (selected) Color.Black else SpotifyTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EqBandLabels.forEachIndexed { idx, freq ->
                        val dbVal = bands.getOrElse(idx) { 0 }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                freq,
                                color = SpotifyTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(48.dp)
                            )
                            Slider(
                                value = dbVal.toFloat(),
                                onValueChange = { v ->
                                    val updated = bands.toMutableList()
                                    updated[idx] = v.toInt().coerceIn(-12, 12)
                                    pushUpdate(true, "custom", updated)
                                },
                                valueRange = -12f..12f,
                                steps = 23,
                                enabled = enabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = SpotifyGreen,
                                    activeTrackColor = SpotifyGreen,
                                    inactiveTrackColor = SpotifySurfaceLight
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                if (dbVal > 0) "+${dbVal}dB" else "${dbVal}dB",
                                color = if (enabled) SpotifyTextPrimary else SpotifyTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(42.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { pushUpdate(enabled, "flat", listOf(0, 0, 0, 0, 0)) }) {
                Text(str.eqResetFlat, color = SpotifyTextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(str.closeLabel, color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun SettingsScreen(
    client: SubsonicClient,
    state: PlaybackUiState,
    player: PlayerStateHolder,
    prefs: PrefsStore,
    onOpenSleepTimer: () -> Unit,
    onPlaylistsUpdated: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    val str = LocalStrings.current
    val scope = rememberCoroutineScope()
    var pingStatus by remember { mutableStateOf<String?>(null) }
    var cacheClearedMsg by remember { mutableStateOf<String?>(null) }
    var showImportPlaylist by remember { mutableStateOf(false) }

    if (showImportPlaylist) {
        ImportPlaylistDialog(
            client = client,
            onImported = onPlaylistsUpdated,
            onDismiss = { showImportPlaylist = false }
        )
    }

    var showHomeLayout by remember { mutableStateOf(false) }

    if (showHomeLayout) {
        HomeLayoutDialog(
            settings = state.settings,
            onUpdateSettings = { updated -> player.updateSettings(updated) },
            onDismiss = { showHomeLayout = false }
        )
    }

    var showEqualizer by remember { mutableStateOf(false) }

    if (showEqualizer) {
        EqualizerDialog(
            settings = state.settings,
            onUpdateSettings = { updated -> player.updateSettings(updated) },
            onDismiss = { showEqualizer = false }
        )
    }

    val bitrateOptions = listOf(
        0 to str.qualityOriginal,
        320 to str.qualityVeryHigh,
        256 to str.qualityHigh,
        192 to str.qualityStandard,
        128 to str.qualityDataSaver
    )

    val glassMode = isLiquidGlass
    val settingsBg = if (glassMode) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lerp(Color(0xFF070A0D), SpotifyGreen, 0.24f),
                0.28f to Color(0xFF080B0F),
                1.0f to Color(0xFF05070A)
            )
        )
    } else {
        Brush.verticalGradient(listOf(SpotifyBg, SpotifyBg))
    }

    val settingsCardMod: @Composable () -> Modifier = {
        if (glassMode) {
            Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tintColor = Color(0xFF10161F),
                    tintWeight = 0.08f,
                    accentGlow = SpotifyGreen,
                    baseAlpha = 0.62f,
                    borderWidth = 0.95.dp
                )
        } else {
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SpotifySurface)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(settingsBg)) {
        if (glassMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .liquidGlassSurface(shape = CircleShape, tintColor = Color(0xFF10161E), baseAlpha = 0.60f, borderWidth = 0.9.dp)
                ) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = SpotifyTextPrimary)
                }
                Text(
                    str.settingsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotifyTextPrimary
                )
            }
        } else {
            TopAppBar(
                title = { Text(str.settingsTitle, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SpotifyBg,
                    titleContentColor = SpotifyTextPrimary,
                    navigationIconContentColor = SpotifyTextPrimary
                )
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Server Info Card
            item {
                Text(str.sectionServer, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(client.config.url, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("${str.accountLabel} ${client.config.username}", color = SpotifyTextSecondary, fontSize = 13.sp)
                    if (pingStatus != null) {
                        Text(
                            pingStatus!!,
                            color = if (pingStatus!!.startsWith("OK")) SpotifyGreen else Color(0xFFFF6B6B),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                        OutlinedButton(
                            onClick = {
                                pingStatus = str.testingConnection
                                scope.launch {
                                    val t0 = System.currentTimeMillis()
                                    val res = client.ping()
                                    val dt = System.currentTimeMillis() - t0
                                    pingStatus = if (res.isSuccess) "OK • Kết nối ổn định (${dt} ms)"
                                    else "Lỗi: ${res.exceptionOrNull()?.message}"
                                }
                            },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, SpotifyGreen)
                        ) {
                            Text(str.testConnection, color = SpotifyGreen, fontSize = 13.sp)
                        }
                        Button(
                            onClick = onLogout,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A1E1E))
                        ) {
                            Text(str.logoutLabel, color = Color(0xFFFF6B6B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 2.dp))
                    var syncStatus by remember { mutableStateOf<String?>(null) }
                    var syncingSettings by remember { mutableStateOf(false) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !syncingSettings,
                            onClick = {
                                syncingSettings = true
                                syncStatus = null
                                scope.launch {
                                    val res = player.backupSettingsToServer(client)
                                    syncingSettings = false
                                    syncStatus = if (res.isSuccess) str.syncSettingsSavedMsg
                                    else "Lỗi: ${res.exceptionOrNull()?.message ?: "Không lưu được"}"
                                }
                            },
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str.syncSettingsSaveBtn, color = SpotifyTextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            enabled = !syncingSettings,
                            onClick = {
                                syncingSettings = true
                                syncStatus = null
                                scope.launch {
                                    val res = player.restoreSettingsFromServer(client, onlyIfFreshInstall = false)
                                    syncingSettings = false
                                    syncStatus = when {
                                        res.isFailure -> "Lỗi: ${res.exceptionOrNull()?.message ?: "Không tải được"}"
                                        res.getOrNull() == true -> str.syncSettingsRestoredMsg
                                        else -> str.syncSettingsEmptyMsg
                                    }
                                }
                            },
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str.syncSettingsRestoreBtn, color = SpotifyTextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (syncStatus != null) {
                        Text(
                            syncStatus!!,
                            color = if (syncStatus!!.startsWith("Lỗi")) Color(0xFFFF8A80) else SpotifyGreen,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 1.2 Language Selector (Tiếng Việt / English)
            item {
                Text(str.sectionLanguage, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = settingsCardMod()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("vi" to str.languageVi, "en" to str.languageEn).forEach { (code, label) ->
                        val selected = state.settings.language == code
                        val langBtnMod = if (glassMode) {
                            if (selected) {
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                                    .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                            } else {
                                Modifier
                                    .weight(1f)
                                    .liquidGlassSurface(shape = RoundedCornerShape(14.dp), tintColor = Color(0xFF141B23), baseAlpha = 0.52f, borderWidth = 0.85.dp)
                            }
                        } else {
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SpotifyGreen else SpotifySurfaceLight)
                        }
                        Box(
                            modifier = langBtnMod
                                .clickable {
                                    player.updateSettings(state.settings.copy(language = code))
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (selected) Color.Black else SpotifyTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            // 1.25 Theme & Accent Color Picker
            item {
                Text(str.sectionTheme, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isEnLang = state.settings.language == "en"
                    Text(
                        if (isEnLang) "UI Style" else "Phong cách giao diện",
                        color = SpotifyTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val paletteNow = LocalKhoaFyPalette.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val styles = listOf(
                            "classic" to (if (isEnLang) "Classic" else "Cổ điển"),
                            "liquid_glass" to "Liquid Glass",
                            "material_you" to "Material You"
                        )
                        styles.forEach { (styleId, lbl) ->
                            val isSel = state.settings.uiStyle == styleId
                            val boxMod = when (styleId) {
                                "liquid_glass" -> Modifier
                                    .weight(1f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(14.dp),
                                        tintColor = if (isSel) Color(0xFF10201C) else Color(0xFF14181F),
                                        tintWeight = if (isSel) 0.35f else 0.05f,
                                        accentGlow = SpotifyGreen,
                                        baseAlpha = if (isSel) 0.85f else 0.55f,
                                        borderWidth = if (isSel) 1.4.dp else 0.9.dp
                                    )
                                "material_you" -> Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) paletteNow.primaryContainer else SpotifySurfaceLight)
                                    .border(
                                        width = if (isSel) 1.4.dp else 0.8.dp,
                                        color = if (isSel) SpotifyGreen else paletteNow.outline.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                else -> Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) SpotifyGreen else SpotifySurfaceLight)
                            }
                            Box(
                                modifier = boxMod
                                    .clickable {
                                        player.updateSettings(
                                            state.settings.copy(
                                                uiStyle = styleId,
                                                liquidGlass = (styleId == "liquid_glass")
                                            )
                                        )
                                    }
                                    .padding(vertical = 11.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    lbl,
                                    color = when {
                                        isSel && styleId == "classic" -> Color.Black
                                        isSel && styleId == "material_you" -> paletteNow.onPrimaryContainer
                                        isSel && styleId == "liquid_glass" -> SpotifyGreen
                                        else -> SpotifyTextPrimary
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    run {
                        val isCoverArt = state.settings.themeId == "cover_art"
                        Spacer(Modifier.height(6.dp))
                        val coverCardMod = when {
                            glassMode -> Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = if (isCoverArt) Color(0xFF10201C) else Color(0xFF14181F),
                                    tintWeight = if (isCoverArt) 0.34f else 0.06f,
                                    accentGlow = SpotifyGreen,
                                    baseAlpha = if (isCoverArt) 0.80f else 0.54f,
                                    borderWidth = if (isCoverArt) 1.3.dp else 0.85.dp
                                )
                            else -> Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isCoverArt) paletteNow.primaryContainer else SpotifySurfaceLight)
                                .border(
                                    width = if (isCoverArt) 1.2.dp else 0.8.dp,
                                    color = if (isCoverArt) SpotifyGreen else paletteNow.outline.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                        }
                        Row(
                            modifier = coverCardMod
                                .clickable {
                                    player.updateSettings(state.settings.copy(themeId = if (isCoverArt) "cyan" else "cover_art"))
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isEnLang) "Auto Color from Cover Art ✨" else "Tự đổi màu theo Ảnh bìa bài hát ✨",
                                    color = if (isCoverArt && !glassMode) paletteNow.onPrimaryContainer else if (isCoverArt) SpotifyGreen else SpotifyTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    if (isEnLang) "Soft, eye-friendly theme adapting smoothly to every track" else "Lấy tông nền ảnh bìa dịu mắt, đổi màu mượt theo từng bài hát",
                                    color = SpotifyTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (isCoverArt) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    if (state.settings.uiStyle == "material_you" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val isDyn = state.settings.themeId == "dynamic"
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDyn) paletteNow.primaryContainer else SpotifySurfaceLight)
                                .border(
                                    width = if (isDyn) 1.2.dp else 0.8.dp,
                                    color = if (isDyn) SpotifyGreen else paletteNow.outline.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    player.updateSettings(state.settings.copy(themeId = if (isDyn) "cyan" else "dynamic"))
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isEnLang) "Dynamic Wallpaper Color" else "Tự động theo màu Hình nền (Dynamic)",
                                    color = if (isDyn) paletteNow.onPrimaryContainer else SpotifyTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    if (isEnLang) "Android 12+ Material You system palette" else "Tự lấy bảng màu Material You từ hình nền điện thoại",
                                    color = SpotifyTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (isDyn) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isEnLang) "Seek Bar Style" else "Kiểu thanh tua nhạc (Seek Bar)",
                        color = SpotifyTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val seekStyles = listOf(
                            false to (if (isEnLang) "Classic Line" else "Thanh thẳng"),
                            true to (if (isEnLang) "Waveform 〰️" else "Dạng sóng 〰️")
                        )
                        seekStyles.forEach { (isWave, lbl) ->
                            val isSel = state.settings.waveformSeekBar == isWave
                            val seekBtnMod = if (glassMode) {
                                if (isSel) {
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                                        .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                        .weight(1f)
                                        .liquidGlassSurface(shape = RoundedCornerShape(14.dp), tintColor = Color(0xFF141B23), baseAlpha = 0.52f, borderWidth = 0.85.dp)
                                }
                            } else {
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) SpotifyGreen else SpotifySurfaceLight)
                            }
                            Box(
                                modifier = seekBtnMod
                                    .clickable {
                                        player.updateSettings(state.settings.copy(waveformSeekBar = isWave))
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    lbl,
                                    color = if (isSel) Color.Black else SpotifyTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    val activeTheme = AppThemeColor.fromId(state.settings.themeId)
                    Text(
                        when {
                            state.settings.themeId == "cover_art" ->
                                if (isEnLang) "Auto from Cover Art (Soft)" else "Tự động theo Ảnh bìa bài hát (Dịu mắt)"
                            state.settings.themeId == "dynamic" && state.settings.uiStyle == "material_you" ->
                                if (isEnLang) "Wallpaper Dynamic" else "Màu theo hình nền (Dynamic)"
                            isEnLang -> activeTheme.nameEn
                            else -> activeTheme.nameVi
                        },
                        color = SpotifyTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(AppThemeColor.entries) { t ->
                            val selected = state.settings.themeId == t.id
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(t.color)
                                    .then(
                                        if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                                        else Modifier
                                    )
                                    .clickable {
                                        player.updateSettings(state.settings.copy(themeId = t.id))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = t.nameEn,
                                        tint = Color.Black,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1.3 Customize Home Layout
            item {
                Text(str.sectionHomeLayout, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = settingsCardMod()
                        .clickable { showHomeLayout = true }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpotifyGreen.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            str.homeLayoutTitle,
                            color = SpotifyTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            str.homeLayoutSubtitle,
                            color = SpotifyTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SpotifyTextSecondary)
                }
            }

            // 1.5 Import Playlist from Spotify / YouTube Music
            item {
                Text(str.sectionImportPlaylist, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = settingsCardMod()
                        .clickable { showImportPlaylist = true }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpotifyGreen.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            str.importTitle,
                            color = SpotifyTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            str.importSubtitle,
                            color = SpotifyTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SpotifyTextSecondary)
                }
            }

            // 2. Streaming Quality (YouTube Music-style: Separate Wi-Fi & Mobile Network Dropdowns)
            item {
                var wifiExpanded by remember { mutableStateOf(false) }
                var mobileExpanded by remember { mutableStateOf(false) }
                val wifiOptions = listOf(
                    0 to str.qualityOriginal,
                    -1 to str.qualityAutomatic,
                    320 to str.qualityVeryHigh,
                    256 to str.qualityHigh,
                    192 to str.qualityStandard,
                    128 to str.qualityDataSaver
                )
                val mobileOptions = listOf(
                    -1 to str.qualityAutomatic,
                    0 to str.qualityOriginal,
                    320 to str.qualityVeryHigh,
                    256 to str.qualityHigh,
                    192 to str.qualityStandard,
                    128 to str.qualityDataSaver
                )
                val curWifiLabel = wifiOptions.firstOrNull { it.first == state.settings.wifiBitRateKbps }?.second
                    ?: str.qualityOriginal
                val curMobileLabel = mobileOptions.firstOrNull { it.first == state.settings.mobileBitRateKbps }?.second
                    ?: str.qualityAutomatic

                Text(str.sectionAudioQuality, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mobile Network Quality
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SpotifyGreen.copy(alpha = 0.12f))
                                .clickable {
                                    mobileExpanded = !mobileExpanded
                                    if (mobileExpanded) wifiExpanded = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(str.qualityOnMobileTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(curMobileLabel, color = SpotifyGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                            Icon(
                                if (mobileExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = SpotifyGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (mobileExpanded) {
                            mobileOptions.forEach { (kbps, label) ->
                                val selected = state.settings.mobileBitRateKbps == kbps
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) SpotifyGreen.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable {
                                            player.updateSettings(state.settings.copy(mobileBitRateKbps = kbps))
                                            mobileExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        label,
                                        color = if (selected) SpotifyGreen else SpotifyTextPrimary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // Wi-Fi Quality
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SpotifyGreen.copy(alpha = 0.12f))
                                .clickable {
                                    wifiExpanded = !wifiExpanded
                                    if (wifiExpanded) mobileExpanded = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(str.qualityOnWifiTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(curWifiLabel, color = SpotifyGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                            Icon(
                                if (wifiExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = SpotifyGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (wifiExpanded) {
                            wifiOptions.forEach { (kbps, label) ->
                                val selected = state.settings.wifiBitRateKbps == kbps
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) SpotifyGreen.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable {
                                            player.updateSettings(
                                                state.settings.copy(
                                                    wifiBitRateKbps = kbps,
                                                    maxBitRateKbps = kbps.coerceAtLeast(0)
                                                )
                                            )
                                            wifiExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        label,
                                        color = if (selected) SpotifyGreen else SpotifyTextPrimary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2.5 Audio Effects: Volume Normalization + 5-Band Equalizer
            item {
                Text(str.sectionAudioEffects, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.volumeNormTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(str.volumeNormDesc, color = SpotifyTextSecondary, fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = state.settings.volumeNormalization,
                            onCheckedChange = { checked ->
                                player.updateSettings(state.settings.copy(volumeNormalization = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = SpotifyGreen
                            )
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    val presetLabel = EqPresets.firstOrNull { it.id == state.settings.eqPreset }?.label ?: "Custom"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEqualizer = true }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SpotifyGreen.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.eqTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                if (state.settings.eqEnabled) str.eqSubtitleOn(presetLabel) else str.eqSubtitleOff,
                                color = if (state.settings.eqEnabled) SpotifyGreen else SpotifyTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SpotifyTextSecondary)
                    }
                }
            }

            // 3. Playback & Car Convenience
            item {
                Text(str.sectionConvenience, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.keepScreenOnTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(str.keepScreenOnDesc, color = SpotifyTextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = state.settings.keepScreenOn,
                            onCheckedChange = { checked ->
                                player.updateSettings(state.settings.copy(keepScreenOn = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = SpotifyGreen
                            )
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.autoPlayRadioTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(str.autoPlayRadioDesc, color = SpotifyTextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = state.settings.autoPlaySimilar,
                            onCheckedChange = { checked ->
                                player.updateSettings(state.settings.copy(autoPlaySimilar = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = SpotifyGreen
                            )
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        var crossfadeExpanded by remember { mutableStateOf(false) }
                        val cfOpts = listOf(0 to str.crossfadeOffGapless, 2 to "2s", 4 to "4s", 6 to "6s", 8 to "8s")
                        val curCfLabel = cfOpts.firstOrNull { it.first == state.settings.crossfadeSeconds }?.second
                            ?: str.crossfadeOffGapless
                        Text(str.crossfadeTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(str.crossfadeSubtitle, color = SpotifyTextSecondary, fontSize = 12.sp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SpotifySurfaceLight.copy(alpha = 0.55f))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SpotifyGreen.copy(alpha = 0.14f))
                                    .clickable { crossfadeExpanded = !crossfadeExpanded }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    curCfLabel,
                                    color = SpotifyGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    if (crossfadeExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = SpotifyGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (crossfadeExpanded) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 2.dp))
                                cfOpts.forEach { (sec, lbl) ->
                                    val sel = state.settings.crossfadeSeconds == sec
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) SpotifyGreen.copy(alpha = 0.16f) else Color.Transparent)
                                            .clickable {
                                                crossfadeExpanded = false
                                                if (!sel) {
                                                    player.updateSettings(state.settings.copy(crossfadeSeconds = sec))
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            lbl,
                                            color = if (sel) SpotifyGreen else SpotifyTextPrimary,
                                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 14.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (sel) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.syncQueueNowBtn, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(str.resumeFromOtherDevice, color = SpotifyTextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = state.settings.syncPlayQueue,
                            onCheckedChange = { checked ->
                                player.updateSettings(state.settings.copy(syncPlayQueue = checked))
                                if (checked) {
                                    player.syncPlayQueueToServer()
                                    player.fetchRemotePlayQueue(client)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = SpotifyGreen
                            )
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.lrcLibTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(str.lrcLibSubtitle, color = SpotifyTextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = state.settings.enableLrcLib,
                            onCheckedChange = { checked ->
                                player.updateSettings(state.settings.copy(enableLrcLib = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = SpotifyGreen
                            )
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSleepTimer() }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(str.sleepTimerTitle, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                when {
                                    state.sleepTimerRemainingSec == -1 -> str.sleepTimerEndTrack
                                    state.sleepTimerRemainingSec > 0 -> str.sleepTimerRemaining(state.sleepTimerRemainingSec / 60, state.sleepTimerRemainingSec % 60)
                                    else -> str.sleepTimerOff
                                },
                                color = if (state.sleepTimerRemainingSec != 0) SpotifyGreen else SpotifyTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SpotifyTextSecondary)
                    }
                }
            }

            // 4. Storage & Cache (Tempus-style Audio Disk Cache + Gapless Info)
            item {
                val ctx = LocalContext.current
                var audioCacheMb by remember {
                    mutableStateOf(AudioCacheManager.getCacheSizeBytes(ctx) / (1024.0 * 1024.0))
                }
                Text(str.sectionCache, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            str.cacheFeaturesActive,
                            color = SpotifyGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    val cacheScope = rememberCoroutineScope()
                    var cacheLimitExpanded by remember { mutableStateOf(false) }
                    val cacheOpts = listOf(
                        256 to "256 MB",
                        512 to "512 MB",
                        1024 to "1 GB",
                        1536 to "1.5 GB",
                        2048 to "2 GB",
                        3072 to "3 GB"
                    )
                    val maxCacheLabel = cacheOpts.firstOrNull { it.first == state.settings.audioCacheMaxMb }?.second ?: "1.5 GB"
                    Text(
                        str.audioCacheUsed(String.format("%.1f", audioCacheMb), maxCacheLabel),
                        color = SpotifyTextSecondary,
                        fontSize = 13.sp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            str.audioCacheLimitTitle,
                            color = SpotifyTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SpotifySurfaceLight.copy(alpha = 0.55f))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SpotifyGreen.copy(alpha = 0.14f))
                                    .clickable { cacheLimitExpanded = !cacheLimitExpanded }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    maxCacheLabel,
                                    color = SpotifyGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    if (cacheLimitExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = SpotifyGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (cacheLimitExpanded) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 2.dp))
                                cacheOpts.forEach { (mbVal, lbl) ->
                                    val sel = state.settings.audioCacheMaxMb == mbVal
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) SpotifyGreen.copy(alpha = 0.16f) else Color.Transparent)
                                            .clickable {
                                                cacheLimitExpanded = false
                                                if (!sel) {
                                                    player.updateSettings(state.settings.copy(audioCacheMaxMb = mbVal))
                                                    cacheScope.launch {
                                                        withContext(Dispatchers.IO) {
                                                            AudioCacheManager.updateMaxCacheSizeMb(ctx, mbVal)
                                                        }
                                                        audioCacheMb = AudioCacheManager.getCacheSizeBytes(ctx) / (1024.0 * 1024.0)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            lbl,
                                            color = if (sel) SpotifyGreen else SpotifyTextPrimary,
                                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 14.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (sel) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (cacheClearedMsg != null) {
                        Text(cacheClearedMsg!!, color = SpotifyGreen, fontSize = 13.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                AudioCacheManager.clearAudioCache(ctx)
                                player.clearDownloadedFlags()
                                client.clearArtCache()
                                client.clearLyricsCache()
                                prefs.clearHddCache()
                                audioCacheMb = AudioCacheManager.getCacheSizeBytes(ctx) / (1024.0 * 1024.0)
                                cacheClearedMsg = str.cacheClearedText
                            },
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(str.clearAudioCacheBtn, color = SpotifyTextPrimary, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                player.clearLocalHistory()
                                prefs.clearSearchHistory()
                                cacheClearedMsg = str.historyClearedText
                            },
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(str.clearHistoryBtn, color = SpotifyTextPrimary, fontSize = 13.sp)
                        }
                    }
                    if (state.settings.hiddenPlaylistIds.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                player.updateSettings(state.settings.copy(hiddenPlaylistIds = emptySet()))
                                onPlaylistsUpdated()
                                cacheClearedMsg = str.hiddenPlaylistsRestoredMsg
                            },
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                str.restoreHiddenPlaylistsBtn(state.settings.hiddenPlaylistIds.size),
                                color = SpotifyGreen,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // 4.5 Check for Updates via GitHub Releases
            item {
                val ctx = LocalContext.current
                val currentVer = remember { AppUpdater.getCurrentVersionName(ctx) }
                var checkingUpdate by remember { mutableStateOf(false) }
                var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
                var updateError by remember { mutableStateOf<String?>(null) }
                var isDownloadingApk by remember { mutableStateOf(false) }
                var downloadPct by remember { mutableStateOf(0) }

                Text(str.sectionUpdate, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = settingsCardMod()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "KhoaFy v$currentVer",
                                color = SpotifyTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                "GitHub • khoa81-prog/KhoaFy",
                                color = SpotifyTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                checkingUpdate = true
                                updateError = null
                                scope.launch {
                                    val res = AppUpdater.checkLatestRelease(ctx)
                                    checkingUpdate = false
                                    if (res.isSuccess) {
                                        updateInfo = res.getOrNull()
                                    } else {
                                        updateError = res.exceptionOrNull()?.message ?: "Unknown error"
                                    }
                                }
                            },
                            enabled = !checkingUpdate && !isDownloadingApk,
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str.checkUpdateBtn, color = SpotifyGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (checkingUpdate) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = SpotifyGreen, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(str.checkingUpdate, color = SpotifyTextSecondary, fontSize = 12.sp)
                        }
                    }

                    if (updateError != null) {
                        Text("${str.updateErrorPrefix} $updateError", color = Color(0xFFFF6B6B), fontSize = 12.sp)
                    }

                    val info = updateInfo
                    if (info != null) {
                        if (info.hasUpdate && info.apkDownloadUrl != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SpotifyGreen.copy(alpha = 0.14f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    str.newVersionFound(info.latestVersion),
                                    color = SpotifyGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                if (info.releaseNotes.isNotBlank()) {
                                    Text(
                                        info.releaseNotes,
                                        color = SpotifyTextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isDownloadingApk) {
                                    Text(str.downloadingApkProgress(downloadPct), color = SpotifyTextPrimary, fontSize = 12.sp)
                                    LinearProgressIndicator(
                                        progress = { downloadPct / 100f },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                        color = SpotifyGreen,
                                        trackColor = SpotifySurfaceLight
                                    )
                                } else {
                                    Button(
                                        onClick = {
                                            isDownloadingApk = true
                                            downloadPct = 0
                                            updateError = null
                                            scope.launch {
                                                val dlRes = AppUpdater.downloadAndInstallApk(
                                                    context = ctx,
                                                    apkUrl = info.apkDownloadUrl,
                                                    onProgress = { pct -> downloadPct = pct }
                                                )
                                                isDownloadingApk = false
                                                if (dlRes.isFailure) {
                                                    updateError = dlRes.exceptionOrNull()?.message
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str.downloadAndInstallBtn, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str.upToDateMsg(info.currentVersion), color = SpotifyGreen, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // 5. About
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("KhoaFy v1.8.7", color = SpotifyTextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(str.aboutSubtitle, color = SpotifyTextSecondary.copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun QueueListContent(
    client: SubsonicClient,
    state: PlaybackUiState,
    onJump: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDeleteAndRefill: (Int) -> Unit,
    onMoreClick: ((Int, Song) -> Unit)? = null,
    modifier: Modifier = Modifier,
    accentColor: Color = SpotifySurfaceLight
) {
    val str = LocalStrings.current
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }

    val latestQueue by rememberUpdatedState(state.queue)
    val latestOnMove by rememberUpdatedState(onMove)

    val playedRowBg = Color(0xFF0A0A0A)
    val baseRowBg = remember(accentColor) { lerp(Color(0xFF141414), accentColor, 0.28f) }
    val activeRowBg = remember(accentColor) { lerp(Color(0xFF1B1B1B), accentColor, 0.50f) }
    val dragRowBg = remember(accentColor) { lerp(Color(0xFF242424), accentColor, 0.65f) }

    // Auto-scroll so the currently playing track stays pinned at the top whenever track changes
    LaunchedEffect(state.currentIndex, state.queue.size) {
        if (draggingIndex == null && state.currentIndex in state.queue.indices) {
            listState.animateScrollToItem(state.currentIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                        offset.y.toInt() in item.offset..(item.offset + item.size)
                    }
                    if (hit != null && hit.index in latestQueue.indices) {
                        draggingIndex = hit.index
                        dragOffsetY = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
                onDrag = { change, dragAmount ->
                    val curIdx = draggingIndex ?: return@detectDragGesturesAfterLongPress
                    change.consume()
                    dragOffsetY += dragAmount.y

                    val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == curIdx }
                    val stepPx = (itemInfo?.size ?: 140).toFloat().coerceAtLeast(80f)

                    if (dragOffsetY > stepPx * 0.65f && curIdx < latestQueue.lastIndex) {
                        latestOnMove(curIdx, curIdx + 1)
                        draggingIndex = curIdx + 1
                        dragOffsetY -= stepPx
                    } else if (dragOffsetY < -stepPx * 0.65f && curIdx > 0) {
                        latestOnMove(curIdx, curIdx - 1)
                        draggingIndex = curIdx - 1
                        dragOffsetY += stepPx
                    }
                },
                onDragEnd = {
                    draggingIndex = null
                    dragOffsetY = 0f
                },
                onDragCancel = {
                    draggingIndex = null
                    dragOffsetY = 0f
                }
            )
        },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(state.queue, key = { idx, s -> "${s.id}_$idx" }) { idx, song ->
            val isDragging = draggingIndex == idx
            val dismissState = rememberSwipeToDismissBoxState(
                confirmValueChange = { value ->
                    if (draggingIndex == null && (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd)) {
                        onDeleteAndRefill(idx)
                        true
                    } else {
                        false
                    }
                }
            )

            val isPlayed = state.currentIndex >= 0 && idx < state.currentIndex
            val rowBg = when {
                isDragging -> dragRowBg
                idx == state.currentIndex -> activeRowBg
                isPlayed -> playedRowBg
                else -> baseRowBg
            }

            SwipeToDismissBox(
                state = dismissState,
                enableDismissFromStartToEnd = draggingIndex == null,
                enableDismissFromEndToStart = draggingIndex == null,
                modifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        scaleX = if (isDragging) 1.03f else 1f
                        scaleY = if (isDragging) 1.03f else 1f
                    },
                backgroundContent = {
                    val direction = dismissState.dismissDirection
                    if (direction != SwipeToDismissBoxValue.Settled) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFB71C1C))
                                .padding(horizontal = 18.dp),
                            contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                Alignment.CenterStart
                            } else {
                                Alignment.CenterEnd
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = str.deleteLabel,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(str.deleteLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    } else {
                        Spacer(Modifier.fillMaxSize())
                    }
                },
                content = {
                    val glassQueue = isLiquidGlass
                    val rowShape = RoundedCornerShape(if (glassQueue) 14.dp else 10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (glassQueue && !isPlayed) {
                                    Modifier.liquidGlassSurface(
                                        shape = rowShape,
                                        tintColor = rowBg,
                                        tintWeight = if (idx == state.currentIndex) 0.22f else 0.0f,
                                        accentGlow = SpotifyGreen,
                                        baseAlpha = if (idx == state.currentIndex) 0.80f else 0.56f,
                                        borderWidth = if (isDragging) 1.5.dp else if (idx == state.currentIndex) 1.2.dp else 0.8.dp
                                    )
                                } else {
                                    Modifier
                                        .clip(rowShape)
                                        .background(rowBg)
                                        .then(
                                            if (isDragging) {
                                                Modifier.border(1.5.dp, SpotifyGreen, rowShape)
                                            } else if (idx == state.currentIndex) {
                                                Modifier.border(1.dp, SpotifyGreen.copy(alpha = 0.45f), rowShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                }
                            )
                            .clickable(enabled = draggingIndex == null) { onJump(idx) }
                            .padding(start = 8.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))) {
                            CoverArtBox(
                                url = client.getCoverArtUrl(song.coverArtId, 200),
                                contentDescription = song.title,
                                modifier = Modifier.fillMaxSize(),
                                fallbackQuery = "${song.artist}|||${song.title}"
                            )
                            if (isPlayed && !isDragging) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.62f))
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                color = when {
                                    idx == state.currentIndex -> SpotifyGreen
                                    isPlayed && !isDragging -> SpotifyTextSecondary.copy(alpha = 0.45f)
                                    else -> SpotifyTextPrimary
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artist,
                                color = if (isPlayed && !isDragging) {
                                    SpotifyTextSecondary.copy(alpha = 0.32f)
                                } else {
                                    SpotifyTextSecondary
                                },
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onMoreClick != null) {
                            IconButton(
                                onClick = { onMoreClick(idx, song) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "Tùy chọn",
                                    tint = if (isPlayed) Color.White.copy(alpha = 0.25f) else SpotifyTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Icon(
                            Icons.Rounded.DragHandle,
                            contentDescription = null,
                            tint = when {
                                isDragging -> SpotifyGreen
                                isPlayed -> Color.White.copy(alpha = 0.16f)
                                else -> Color.White.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun QueueDialog(
    client: SubsonicClient,
    state: PlaybackUiState,
    onJump: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDeleteAndRefill: (Int) -> Unit,
    onMoreClick: ((Int, Song) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Column {
                Text(str.queueTitle(state.queue.size), style = MaterialTheme.typography.titleLarge)
                Text(str.queueHint, color = SpotifyTextSecondary, fontSize = 11.sp)
            }
        },
        text = {
            QueueListContent(
                client = client,
                state = state,
                onJump = { idx ->
                    onJump(idx)
                    onDismiss()
                },
                onMove = onMove,
                onDeleteAndRefill = onDeleteAndRefill,
                onMoreClick = onMoreClick,
                modifier = Modifier.heightIn(max = 440.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(str.closeLabel, color = SpotifyGreen)
            }
        }
    )
}

@Composable
fun KhoaFyApp(
    prefs: PrefsStore,
    player: PlayerStateHolder,
    openNowPlayingSignal: Int = 0,
    onKeepScreenOnChanged: (Boolean) -> Unit
) {
    var config by remember { mutableStateOf(prefs.loadConfig()) }
    val playbackState by player.state.collectAsState()

    LaunchedEffect(playbackState.settings.keepScreenOn) {
        onKeepScreenOnChanged(playbackState.settings.keepScreenOn)
    }

    var coverDynamicColor by remember { mutableStateOf(DefaultAccentGreen) }
    LaunchedEffect(playbackState.currentBitmap, playbackState.settings.themeId) {
        val bmp = playbackState.currentBitmap
        if (playbackState.settings.themeId == "cover_art" && bmp != null) {
            coverDynamicColor = withContext(Dispatchers.Default) {
                extractGentleCoverColor(bmp)
            }
        }
    }

    val strings = if (playbackState.settings.language == "en") EnglishStrings else VietnameseStrings
    val activeAccent = if (playbackState.settings.themeId == "cover_art") {
        coverDynamicColor
    } else {
        AppThemeColor.fromId(playbackState.settings.themeId).color
    }
    var visibleRemoteVolHud by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(playbackState.remoteVolumeHudSeq) {
        if (playbackState.remoteVolumeHudSeq > 0 && playbackState.remoteVolumeHud != null) {
            visibleRemoteVolHud = playbackState.remoteVolumeHud
            delay(1800)
            visibleRemoteVolHud = null
        }
    }

    KhoaFyTheme(accentColor = activeAccent, themeId = playbackState.settings.themeId, uiStyle = playbackState.settings.uiStyle) {
    CompositionLocalProvider(LocalStrings provides strings) {
        Box(modifier = Modifier.fillMaxSize()) {
        if (config == null) {
            LoginScreen(
                onLoginSuccess = { cfg ->
                    prefs.saveConfig(cfg)
                    config = cfg
                }
            )
        } else {
            val client = remember(config) { SubsonicClient(config!!) }
            MainShell(
                client = client,
                player = player,
                prefs = prefs,
                openNowPlayingSignal = openNowPlayingSignal,
                onLogout = {
                    player.resetForAccountSwitch()
                    prefs.clearConfig()
                    config = null
                }
            )
        }

        // Floating Hardware Volume HUD when adjusting Cast / DLNA speaker via phone volume buttons
        val volHud = visibleRemoteVolHud
        if (volHud != null) {
            val (speakerName, volPct) = volHud
            val hudMod = if (isLiquidGlass) {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp, start = 20.dp, end = 20.dp)
                    .widthIn(max = 340.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = Color(0xFF101620),
                        tintWeight = 0.20f,
                        accentGlow = SpotifyGreen,
                        baseAlpha = 0.84f,
                        borderWidth = 1.1.dp
                    )
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp, start = 20.dp, end = 20.dp)
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SpotifySurface.copy(alpha = 0.96f))
                    .border(1.dp, SpotifyGreen.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            }
            Column(
                modifier = hudMod.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = SpotifyGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            speakerName,
                            color = SpotifyTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${volPct}%",
                        color = SpotifyGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                LinearProgressIndicator(
                    progress = { (volPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = SpotifyGreen,
                    trackColor = SpotifySurfaceLight
                )
            }
        }
        }
    }
    }
}

@Composable
private fun LoginScreen(onLoginSuccess: (ServerConfig) -> Unit) {
    var url by remember { mutableStateOf("https://") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A3A25), SpotifyBg)))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SpotifySurface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = SpotifyGreen,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("KhoaFy", style = MaterialTheme.typography.headlineLarge, color = SpotifyTextPrimary)
                }
                Text(
                    "Kết nối máy chủ Mirasonic / Subsonic",
                    color = SpotifyTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Địa chỉ Server (HTTPS)") },
                    placeholder = { Text("https://music.nhacuakhoa.online") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Tài khoản") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFFF6B6B), fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        val cfg = ServerConfig(url.trim(), username.trim(), password)
                        if (!cfg.isValid) {
                            errorMsg = "Vui lòng điền đủ URL, tài khoản và mật khẩu"
                            return@Button
                        }
                        loading = true
                        errorMsg = null
                        scope.launch {
                            val res = SubsonicClient(cfg).ping()
                            loading = false
                            if (res.isSuccess) {
                                onLoginSuccess(cfg)
                            } else {
                                errorMsg = "Kết nối thất bại: ${res.exceptionOrNull()?.message}"
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.Black,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text("ĐĂNG NHẬP", fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    client: SubsonicClient,
    player: PlayerStateHolder,
    prefs: PrefsStore,
    openNowPlayingSignal: Int,
    onLogout: () -> Unit
) {
    val str = LocalStrings.current
    val playbackState by player.state.collectAsState()
    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    val visibleNavTabs = remember(client.isAdminUser) {
        if (client.isAdminUser) NavTab.entries else NavTab.entries.filter { it != NavTab.AURRAL }
    }
    var toastInfo by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var toastSeq by remember { mutableStateOf(0) }

    LaunchedEffect(client) {
        player.attachClient(client)
        player.restoreSettingsFromServer(client, onlyIfFreshInstall = true)
    }

    LaunchedEffect(toastSeq) {
        if (toastSeq > 0) {
            delay(2200)
            toastInfo = null
        }
    }

    val handlePlayNext: (Song) -> Unit = { song ->
        toastInfo = when (player.playNextInQueue(client, song)) {
            PlayerStateHolder.PlayNextResult.ADDED -> str.addedToQueueMsg to true
            PlayerStateHolder.PlayNextResult.MOVED_NEXT -> str.movedToPlayNextMsg to true
            PlayerStateHolder.PlayNextResult.ALREADY_NEXT -> str.alreadyNextInQueueMsg to false
        }
        toastSeq++
    }

    val handleAddToQueueEnd: (Song) -> Unit = { song ->
        val added = player.addToQueueEnd(client, song)
        toastInfo = if (added) str.menuAddedToQueueEnd to true else str.alreadyInQueueMsg to false
        toastSeq++
    }
    var showNowPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(openNowPlayingSignal) {
        if (openNowPlayingSignal > 0 && playbackState.currentSong != null) {
            showNowPlaying = true
        }
    }
    var showSettings by remember { mutableStateOf(false) }
    var showSpeakerPicker by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var contextMenuSong by remember { mutableStateOf<Song?>(null) }
    var contextMenuQueueIndex by remember { mutableStateOf<Int?>(null) }
    var contextMenuPlaylistIndex by remember { mutableStateOf<Int?>(null) }
    var pendingDeleteHddSong by remember { mutableStateOf<Song?>(null) }
    var isDeletingHddSong by remember { mutableStateOf(false) }

    // Home & Library Data
    val cacheOwnerKey = "${client.config.url.trim().trimEnd('/')}|${client.config.username.trim().lowercase()}"
    val initialHomeCache = remember(cacheOwnerKey) { prefs.loadHomeCache(cacheOwnerKey) }
    var randomSongs by remember { mutableStateOf(initialHomeCache?.randomSongs ?: emptyList()) }
    var selfHostedLosslessSongs by remember { mutableStateOf(initialHomeCache?.selfHostedLosslessSongs ?: emptyList()) }
    var newestAlbums by remember { mutableStateOf(initialHomeCache?.newestAlbums ?: emptyList()) }
    var recentAlbums by remember { mutableStateOf(initialHomeCache?.recentAlbums ?: emptyList()) }
    var mostPlayedAlbums by remember { mutableStateOf(initialHomeCache?.mostPlayedAlbums ?: emptyList()) }
    var playlists by remember { mutableStateOf(initialHomeCache?.playlists ?: emptyList()) }
    var starredData by remember { mutableStateOf(initialHomeCache?.starredData ?: StarredData()) }
    var allArtists by remember { mutableStateOf(initialHomeCache?.allArtists ?: emptyList()) }
    var isRefreshing by remember { mutableStateOf(initialHomeCache == null) }

    var detailTitle by remember { mutableStateOf<String?>(null) }
    var detailPlaylistId by remember { mutableStateOf<String?>(null) }
    var detailSubtitle by remember { mutableStateOf<String?>(null) }
    var detailCoverUrl by remember { mutableStateOf<String?>(null) }
    var detailIsArtist by remember { mutableStateOf(false) }
    var detailArtistId by remember { mutableStateOf("") }
    var detailArtistCoverArtId by remember { mutableStateOf<String?>(null) }
    var detailSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isLoadingDetail by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    fun loadAllData() {
        scope.launch {
            isRefreshing = true
            val dRandom = async { client.getRandomSongs(20) }
            val dLossless = async { client.getRandomSelfHostedLosslessSongs(25) }
            val dNewest = async { client.getAlbumList("newest", 15) }
            val dRecent = async { client.getAlbumList("recent", 15) }
            val dFrequent = async { client.getAlbumList("frequent", 15) }
            val dPlaylists = async { client.getPlaylists() }
            val dStarred = async { client.getStarred2() }
            val dArtists = async { client.getArtists() }

            val fRandom = dRandom.await()
            val fLossless = dLossless.await()
            val fNewest = dNewest.await()
            val fRecent = dRecent.await()
            val fFrequent = dFrequent.await()
            val fPlaylists = dPlaylists.await()
            val st = dStarred.await()
            val fArtists = dArtists.await()

            // Keep non-empty library fallback only for shared library pools;
            // Always reflect exact per-user lists (playlists, starred, recent/frequent albums) from server!
            val resolvedRandom = if (fRandom.isNotEmpty()) fRandom else randomSongs
            val resolvedLossless = if (fLossless.isNotEmpty()) fLossless else selfHostedLosslessSongs
            val resolvedNewest = if (fNewest.isNotEmpty()) fNewest else newestAlbums
            val resolvedRecent = fRecent
            val resolvedFrequent = fFrequent
            val resolvedPlaylists = fPlaylists
            val resolvedStarred = st
            val resolvedArtists = if (fArtists.isNotEmpty()) fArtists else allArtists

            randomSongs = resolvedRandom
            selfHostedLosslessSongs = resolvedLossless
            newestAlbums = resolvedNewest
            recentAlbums = resolvedRecent
            mostPlayedAlbums = resolvedFrequent
            playlists = resolvedPlaylists
            starredData = resolvedStarred
            player.updateStarredIds(resolvedStarred.songs.map { it.id }.toSet())
            allArtists = resolvedArtists
            isRefreshing = false
            player.fetchRemotePlayQueue(client)

            withContext(Dispatchers.IO) {
                prefs.saveHomeCache(
                    cacheOwnerKey,
                    HomeCacheSnapshot(
                        randomSongs = resolvedRandom,
                        selfHostedLosslessSongs = resolvedLossless,
                        newestAlbums = resolvedNewest,
                        recentAlbums = resolvedRecent,
                        mostPlayedAlbums = resolvedFrequent,
                        playlists = resolvedPlaylists,
                        starredData = resolvedStarred,
                        allArtists = resolvedArtists
                    )
                )
            }

            // If this account has no local history on this device yet, pull tracks from server's recent albums
            if (player.state.value.recentlyPlayedLocal.isEmpty() && resolvedRecent.isNotEmpty()) {
                val seeded = mutableListOf<Song>()
                for (al in resolvedRecent.take(4)) {
                    val albumTracks = client.getAlbumSongs(al.id)
                    if (albumTracks.isNotEmpty()) {
                        seeded.addAll(albumTracks.take(4))
                    }
                    if (seeded.size >= 15) break
                }
                if (seeded.isNotEmpty()) {
                    player.seedRecentFromServerIfEmpty(seeded)
                }
            }
        }
    }

    fun shuffleSelfHosted() {
        scope.launch {
            selfHostedLosslessSongs = client.getRandomSelfHostedLosslessSongs(25)
        }
    }

    fun isArtistFavorite(artistId: String, artistName: String): Boolean {
        val cleanId = artistId.trim()
        val cleanName = artistName.trim()
        return starredData.artists.any { ar ->
            (cleanId.isNotBlank() && ar.id == cleanId) ||
                (cleanName.isNotBlank() && ar.name.equals(cleanName, ignoreCase = true))
        }
    }

    fun toggleStarArtist(artistId: String, artistName: String, coverArtId: String?, albumCount: Int = 1) {
        val cleanName = artistName.trim()
        val matched = allArtists.firstOrNull {
            (artistId.isNotBlank() && it.id == artistId) ||
                (cleanName.isNotBlank() && it.name.equals(cleanName, ignoreCase = true))
        }
        val resolvedId = artistId.ifBlank { matched?.id.orEmpty() }
        if (resolvedId.isBlank()) return

        val currentlyStarred = isArtistFavorite(resolvedId, cleanName)
        val updatedArtists = if (currentlyStarred) {
            starredData.artists.filterNot { ar ->
                ar.id == resolvedId || (cleanName.isNotBlank() && ar.name.equals(cleanName, ignoreCase = true))
            }
        } else {
            val newItem = ArtistItem(
                id = resolvedId,
                name = cleanName.ifBlank { matched?.name ?: "Nghệ sĩ" },
                albumCount = matched?.albumCount ?: albumCount.coerceAtLeast(1),
                coverArtId = coverArtId?.takeIf { it.isNotBlank() } ?: matched?.coverArtId ?: resolvedId
            )
            listOf(newItem) + starredData.artists.filterNot { it.id == resolvedId }
        }

        val nextStarred = starredData.copy(artists = updatedArtists)
        starredData = nextStarred
        toastInfo = (if (!currentlyStarred) str.addedFavoriteArtistMsg else str.removedFavoriteArtistMsg) to (!currentlyStarred)
        toastSeq++

        scope.launch {
            val ok = if (currentlyStarred) {
                client.unstarArtist(resolvedId)
            } else {
                client.starArtist(resolvedId)
            }
            if (ok) {
                withContext(Dispatchers.IO) {
                    prefs.saveHomeCache(
                        cacheOwnerKey,
                        HomeCacheSnapshot(
                            randomSongs = randomSongs,
                            selfHostedLosslessSongs = selfHostedLosslessSongs,
                            newestAlbums = newestAlbums,
                            recentAlbums = recentAlbums,
                            mostPlayedAlbums = mostPlayedAlbums,
                            playlists = playlists,
                            starredData = nextStarred,
                            allArtists = allArtists
                        )
                    )
                }
            }
        }
    }

    LaunchedEffect(client) {
        player.reloadForActiveAccount()
        if (starredData.songs.isNotEmpty()) {
            player.updateStarredIds(starredData.songs.map { it.id }.toSet())
        }
        loadAllData()
    }

    if (showSpeakerPicker) {
        SpeakerPickerDialog(
            state = playbackState,
            player = player,
            onDismiss = { showSpeakerPicker = false }
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            remainingSec = playbackState.sleepTimerRemainingSec,
            onSelectMinutes = { player.setSleepTimerMinutes(it) },
            onAfterCurrentTrack = { player.setSleepAfterCurrentTrack() },
            onCancel = { player.cancelSleepTimer() },
            onDismiss = { showSleepTimer = false }
        )
    }

    val targetSongForPl = songForPlaylistDialog
    if (targetSongForPl != null) {
        AddToPlaylistDialog(
            song = targetSongForPl,
            playlists = playlists.filterNot { it.id in playbackState.settings.hiddenPlaylistIds },
            client = client,
            onSelectPlaylist = { pl ->
                songForPlaylistDialog = null
                scope.launch {
                    val res = client.addSongToPlaylist(pl.id, targetSongForPl)
                    when (res.getOrNull()) {
                        SubsonicClient.AddToPlaylistResult.ADDED -> {
                            toastInfo = "${str.addedToPlaylistMsg}: ${pl.name}" to true
                            toastSeq++
                            loadAllData()
                        }
                        SubsonicClient.AddToPlaylistResult.ALREADY_EXISTS -> {
                            toastInfo = str.alreadyInPlaylistMsg to false
                            toastSeq++
                        }
                        null -> {
                            toastInfo = "Lỗi thêm vào playlist" to false
                            toastSeq++
                        }
                    }
                }
            },
            onCreatePlaylist = { newName ->
                songForPlaylistDialog = null
                scope.launch {
                    val res = client.createPlaylistWithSongs(newName, listOf(targetSongForPl.id))
                    if (res.isSuccess) {
                        toastInfo = "${str.addedToPlaylistMsg}: $newName" to true
                        toastSeq++
                        loadAllData()
                    } else {
                        toastInfo = "Lỗi tạo playlist mới" to false
                        toastSeq++
                    }
                }
            },
            onDismiss = { songForPlaylistDialog = null }
        )
    }

    val activeContextSong = contextMenuSong
    if (activeContextSong != null) {
        val activeQueueIdx = contextMenuQueueIndex
        val activePlaylistIdx = contextMenuPlaylistIndex
        val activePlaylistId = detailPlaylistId
        SongContextSheet(
            song = activeContextSong,
            client = client,
            isStarred = activeContextSong.id in playbackState.starredSongIds,
            isDownloaded = activeContextSong.id in playbackState.downloadedSongIds,
            isDownloading = activeContextSong.id in playbackState.downloadingSongIds,
            onPlayNext = {
                contextMenuSong = null
                contextMenuQueueIndex = null
                handlePlayNext(activeContextSong)
            },
            onAddToPlaylist = {
                contextMenuSong = null
                contextMenuQueueIndex = null
                songForPlaylistDialog = activeContextSong
            },
            onDownload = {
                contextMenuSong = null
                contextMenuQueueIndex = null
                if (activeContextSong.id in playbackState.downloadedSongIds) {
                    toastInfo = str.alreadyDownloadedMsg to false
                    toastSeq++
                } else {
                    player.downloadSong(client, activeContextSong) { ok ->
                        toastInfo = (if (ok) str.downloadedMsg else str.downloadFailedMsg) to ok
                        toastSeq++
                    }
                }
            },
            onStartRadio = {
                contextMenuSong = null
                contextMenuQueueIndex = null
                player.playSingleWithRadio(client, activeContextSong, forceRadio = true)
            },
            onAddToQueueEnd = {
                contextMenuSong = null
                contextMenuQueueIndex = null
                handleAddToQueueEnd(activeContextSong)
            },
            onToggleFavorite = {
                player.toggleStar(client, activeContextSong)
            },
            onGoToAlbum = if (activeContextSong.albumId.isNotBlank() || activeContextSong.album.isNotBlank()) {
                {
                    contextMenuSong = null
                    contextMenuQueueIndex = null
                    showNowPlaying = false
                    scope.launch {
                        detailPlaylistId = null
                    detailTitle = activeContextSong.album.ifBlank { activeContextSong.title }
                        detailSubtitle = activeContextSong.artist.ifBlank { "Album" }
                        detailCoverUrl = client.getCoverArtUrl(activeContextSong.coverArtId, 400)
                        detailIsArtist = false
                        isLoadingDetail = true
                        detailSongs = if (activeContextSong.albumId.isNotBlank()) {
                            client.getAlbumSongs(activeContextSong.albumId, expectedArtist = activeContextSong.artist, expectedAlbumName = activeContextSong.album)
                        } else {
                            client.searchOnline(activeContextSong.album, songCount = 20)
                        }
                        isLoadingDetail = false
                    }
                }
            } else null,
            onGoToArtist = if (activeContextSong.artist.isNotBlank()) {
                {
                    val artistName = activeContextSong.artist.trim()
                    contextMenuSong = null
                    contextMenuQueueIndex = null
                    showNowPlaying = false
                    scope.launch {
                        detailPlaylistId = null
            detailTitle = artistName
                        detailSubtitle = str.artistLabel
                        detailCoverUrl = client.getCoverArtUrl(activeContextSong.coverArtId, 500)
                        detailIsArtist = true
                        val matchedArtist = allArtists.firstOrNull { it.name.equals(artistName, ignoreCase = true) }
                        val targetArtistId = activeContextSong.artistId.ifBlank { matchedArtist?.id.orEmpty() }
                        detailArtistId = targetArtistId
                        detailArtistCoverArtId = matchedArtist?.coverArtId ?: activeContextSong.coverArtId
                        isLoadingDetail = true
                        detailSongs = if (targetArtistId.isNotBlank()) {
                            client.getArtistSongs(targetArtistId, artistName)
                        } else {
                            client.searchOnline(artistName, songCount = 30)
                        }
                        if (detailArtistId.isBlank()) {
                            detailArtistId = detailSongs.firstOrNull { it.artistId.isNotBlank() }?.artistId.orEmpty()
                        }
                        isLoadingDetail = false
                    }
                }
            } else null,
            onRemoveFromPlaylist = if (activePlaylistId != null && activePlaylistIdx != null) {
                {
                    contextMenuSong = null
                    contextMenuQueueIndex = null
                    contextMenuPlaylistIndex = null
                    scope.launch {
                        val res = client.removeSongFromPlaylist(activePlaylistId, activePlaylistIdx)
                        if (res.isSuccess) {
                            val refreshed = client.getPlaylistSongs(activePlaylistId)
                            detailSongs = refreshed
                            detailSubtitle = "Playlist • ${str.songsCount(refreshed.size)}"
                            toastInfo = str.removedFromPlaylistMsg to true
                            toastSeq++
                            loadAllData()
                        } else {
                            toastInfo = "Lỗi xóa bài khỏi playlist" to false
                            toastSeq++
                        }
                    }
                }
            } else null,
            onRemoveFromQueue = if (activeQueueIdx != null) {
                {
                    contextMenuSong = null
                    contextMenuQueueIndex = null
                    contextMenuPlaylistIndex = null
                    player.removeQueueAtAndRefill(activeQueueIdx)
                }
            } else null,
            onDeleteFromHdd = if (client.isAdminUser && !activeContextSong.isOnlineSource) {
                {
                    contextMenuSong = null
                    contextMenuQueueIndex = null
                    contextMenuPlaylistIndex = null
                    pendingDeleteHddSong = activeContextSong
                }
            } else null,
            onDismiss = {
                contextMenuSong = null
                contextMenuQueueIndex = null
                contextMenuPlaylistIndex = null
            }
        )
    }

    val targetHddDel = pendingDeleteHddSong
    if (targetHddDel != null) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingHddSong) pendingDeleteHddSong = null },
            containerColor = SpotifySurface,
            titleContentColor = SpotifyTextPrimary,
            textContentColor = SpotifyTextPrimary,
            title = { Text(str.deleteHddConfirmTitle, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${targetHddDel.title} — ${targetHddDel.artist}",
                        color = SpotifyTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    if (targetHddDel.path.isNotBlank()) {
                        Text(
                            targetHddDel.path,
                            color = SpotifyTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "Tệp âm thanh sẽ bị xóa vĩnh viễn khỏi ổ cứng HDD trên máy chủ (không thể hoàn tác).",
                        color = Color(0xFFFF8A80),
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingHddSong,
                    onClick = {
                        isDeletingHddSong = true
                        scope.launch {
                            val res = client.deleteHddSong(targetHddDel.id, targetHddDel.path)
                            isDeletingHddSong = false
                            pendingDeleteHddSong = null
                            if (res.isSuccess) {
                                detailSongs = detailSongs.filterNot { it.id == targetHddDel.id }
                                randomSongs = randomSongs.filterNot { it.id == targetHddDel.id }
                                selfHostedLosslessSongs = selfHostedLosslessSongs.filterNot { it.id == targetHddDel.id }
                                withContext(Dispatchers.IO) {
                                    prefs.removeSongFromHddCache(cacheOwnerKey, targetHddDel.id)
                                }
                                toastInfo = (res.getOrNull() ?: "Đã xóa khỏi ổ cứng HDD") to true
                                toastSeq++
                                loadAllData()
                            } else {
                                toastInfo = (res.exceptionOrNull()?.message ?: "Không xóa được file trên HDD") to false
                                toastSeq++
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    if (isDeletingHddSong) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(str.deleteHddConfirmBtn, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingHddSong,
                    onClick = { pendingDeleteHddSong = null }
                ) {
                    Text(str.cancelLabel, color = SpotifyTextSecondary)
                }
            }
        )
    }

    if (showQueue) {
        QueueDialog(
            client = client,
            state = playbackState,
            onJump = { idx -> player.jumpToQueueIndex(idx) },
            onMove = { from, to -> player.moveQueueItem(from, to) },
            onDeleteAndRefill = { idx -> player.removeQueueAtAndRefill(idx) },
            onMoreClick = { idx, s ->
                showQueue = false
                contextMenuQueueIndex = idx
                contextMenuSong = s
            },
            onDismiss = { showQueue = false }
        )
    }

    if (showSettings) {
        SettingsScreen(
            client = client,
            state = playbackState,
            player = player,
            prefs = prefs,
            onOpenSleepTimer = { showSleepTimer = true },
            onPlaylistsUpdated = { loadAllData() },
            onLogout = {
                showSettings = false
                onLogout()
            },
            onBack = { showSettings = false }
        )
        return
    }

    if (showNowPlaying && playbackState.currentSong != null) {
        NowPlayingScreen(
            client = client,
            state = playbackState,
            player = player,
            onOpenSpeakers = { showSpeakerPicker = true },
            onOpenQueue = { showQueue = true },
            onOpenSleepTimer = { showSleepTimer = true },
            onPlayNext = handlePlayNext,
            onAddToPlaylist = { s -> songForPlaylistDialog = s },
            onOpenSongMenu = { idx, s ->
                contextMenuQueueIndex = idx
                contextMenuSong = s
            },
            onOpenArtist = { s ->
                val artistName = s.artist.trim()
                if (artistName.isNotBlank()) {
                    showNowPlaying = false
                    scope.launch {
                        detailPlaylistId = null
            detailTitle = artistName
                        detailSubtitle = str.artistLabel
                        detailCoverUrl = client.getCoverArtUrl(s.coverArtId, 500)
                        detailIsArtist = true
                        val matchedArtist = allArtists.firstOrNull { it.name.equals(artistName, ignoreCase = true) }
                        val targetArtistId = s.artistId.ifBlank { matchedArtist?.id.orEmpty() }
                        detailArtistId = targetArtistId
                        detailArtistCoverArtId = matchedArtist?.coverArtId ?: s.coverArtId
                        isLoadingDetail = true
                        detailSongs = client.getArtistSongs(targetArtistId, artistName)
                        if (detailArtistId.isBlank()) {
                            detailArtistId = detailSongs.firstOrNull { it.artistId.isNotBlank() }?.artistId.orEmpty()
                        }
                        isLoadingDetail = false
                    }
                }
            },
            onShowToast = { msg, positive ->
                toastInfo = msg to positive
                toastSeq++
            },
            onDismiss = { showNowPlaying = false }
        )
        return
    }

    val cfg = LocalConfiguration.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp

    val visiblePlaylists = remember(playlists, playbackState.settings.hiddenPlaylistIds) {
        playlists.filterNot { it.id in playbackState.settings.hiddenPlaylistIds }
    }

    val openPlaylist: (PlaylistItem) -> Unit = { pl ->
        scope.launch {
            detailPlaylistId = pl.id
            detailTitle = pl.name
            detailSubtitle = "Playlist • ${str.songsCount(pl.songCount)}"
            detailCoverUrl = client.getCoverArtUrl(pl.coverArtId, 400)
            detailIsArtist = false
            isLoadingDetail = true
            detailSongs = client.getPlaylistSongs(pl.id)
            isLoadingDetail = false
        }
    }

    val openAlbum: (AlbumItem) -> Unit = { al ->
        scope.launch {
            detailPlaylistId = null
            detailTitle = al.name
            detailSubtitle = al.artist.ifBlank { "Album" }
            detailCoverUrl = client.getCoverArtUrl(al.coverArtId, 400)
            detailIsArtist = false
            isLoadingDetail = true
            detailSongs = client.getAlbumSongs(al.id, expectedArtist = al.artist, expectedAlbumName = al.name)
            isLoadingDetail = false
        }
    }

    val openArtist: (ArtistItem) -> Unit = { ar ->
        scope.launch {
            detailPlaylistId = null
            detailTitle = ar.name
            detailSubtitle = str.artistLabel
            detailCoverUrl = client.getCoverArtUrl(ar.coverArtId, 500)
            detailIsArtist = true
            detailArtistId = ar.id
            detailArtistCoverArtId = ar.coverArtId
            isLoadingDetail = true
            detailSongs = client.getArtistSongs(ar.id, ar.name)
            if (detailCoverUrl == null) {
                val fbCov = detailSongs.firstOrNull()?.coverArtId
                detailCoverUrl = client.getCoverArtUrl(fbCov, 500)
                if (detailArtistCoverArtId.isNullOrBlank()) detailArtistCoverArtId = fbCov
            }
            isLoadingDetail = false
        }
    }

    val openArtistFromSong: (Song) -> Unit = { s ->
        val artistName = s.artist.trim()
        if (artistName.isNotBlank()) {
            showNowPlaying = false
            scope.launch {
                detailPlaylistId = null
            detailTitle = artistName
                detailSubtitle = str.artistLabel
                detailCoverUrl = client.getCoverArtUrl(s.coverArtId, 500)
                detailIsArtist = true
                val matchedArtist = allArtists.firstOrNull { it.name.equals(artistName, ignoreCase = true) }
                val targetArtistId = s.artistId.ifBlank { matchedArtist?.id.orEmpty() }
                detailArtistId = targetArtistId
                detailArtistCoverArtId = matchedArtist?.coverArtId ?: s.coverArtId
                isLoadingDetail = true
                detailSongs = if (targetArtistId.isNotBlank()) {
                    client.getArtistSongs(targetArtistId, artistName)
                } else {
                    client.searchOnline(artistName, songCount = 30)
                }
                if (detailArtistId.isBlank()) {
                    detailArtistId = detailSongs.firstOrNull { it.artistId.isNotBlank() }?.artistId.orEmpty()
                }
                isLoadingDetail = false
            }
        }
    }

    val openDailyMix: (DailyMixItem) -> Unit = { mix ->
        if (mix.isArtistRadio && mix.artistName.isNotBlank()) {
            scope.launch {
                detailPlaylistId = null
            detailTitle = mix.title
                detailSubtitle = mix.subtitle
                detailCoverUrl = client.getCoverArtUrl(mix.coverArtId, 500)
                detailIsArtist = false
                isLoadingDetail = true
                detailSongs = mix.songs

                val matchedArtist = allArtists.firstOrNull { it.name.equals(mix.artistName, ignoreCase = true) }
                val targetArtistId = mix.seedSong?.artistId?.takeIf { it.isNotBlank() } ?: matchedArtist?.id.orEmpty()

                val dArtistTracks = async { client.getArtistSongs(targetArtistId, mix.artistName) }
                val dSimilarTracks = async {
                    val seed = mix.seedSong ?: mix.songs.firstOrNull()
                    if (seed != null) client.getSimilarSongs(seed, 35) else emptyList()
                }

                val artistTracks = dArtistTracks.await()
                val similarTracks = dSimilarTracks.await()

                // Interleave artist's own tracks with similar tracks (up to 50 tracks like Mirasonic Radio)
                val merged = LinkedHashMap<String, Song>()
                mix.songs.forEach { merged[it.id] = it }
                val maxLen = maxOf(artistTracks.size, similarTracks.size)
                for (i in 0 until maxLen) {
                    if (i < artistTracks.size) merged[artistTracks[i].id] = artistTracks[i]
                    if (i < similarTracks.size) merged[similarTracks[i].id] = similarTracks[i]
                    if (merged.size >= 50) break
                }
                val finalTracks = merged.values.toList().take(50)
                detailSongs = finalTracks
                detailSubtitle = "${mix.artistName} • ${str.songsCount(finalTracks.size)}"
                isLoadingDetail = false
            }
        } else {
            detailPlaylistId = null
            detailTitle = mix.title
            detailSubtitle = mix.subtitle
            detailCoverUrl = client.getCoverArtUrl(mix.coverArtId, 500)
            detailIsArtist = false
            detailSongs = mix.songs
        }
    }

    val openLikedSongs: () -> Unit = {
        detailPlaylistId = null
        detailTitle = str.likedSongs
        detailSubtitle = str.songsCount(starredData.songs.size)
        detailCoverUrl = null
        detailIsArtist = false
        detailSongs = starredData.songs
    }

    val contentBlock: @Composable (Modifier) -> Unit = { mod ->
        CompositionLocalProvider(LocalOnSongLongPress provides { s -> contextMenuQueueIndex = null; contextMenuPlaylistIndex = null; contextMenuSong = s }) {
        Column(
            modifier = mod
                .fillMaxSize()
                .background(
                    if (isLiquidGlass) {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to lerp(Color(0xFF070A0D), SpotifyGreen, 0.24f),
                                0.28f to Color(0xFF080B0F),
                                1.0f to Color(0xFF05070A)
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(SpotifyBg, SpotifyBg))
                    }
                )
        ) {
            if (playbackState.castDeviceName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SpotifyGreen.copy(alpha = 0.18f))
                        .clickable { showSpeakerPicker = true }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CastConnected,
                        contentDescription = null,
                        tint = SpotifyGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Đang phát qua: ${playbackState.castDeviceName}",
                        color = SpotifyGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (detailTitle != null) {
                    SongListDetailScreen(
                        title = detailTitle!!,
                        subtitle = detailSubtitle,
                        coverUrl = detailCoverUrl,
                        isArtist = detailIsArtist,
                        isArtistStarred = detailIsArtist && isArtistFavorite(detailArtistId, detailTitle.orEmpty()),
                        onToggleStarArtist = if (detailIsArtist && detailArtistId.isNotBlank()) {
                            {
                                toggleStarArtist(
                                    artistId = detailArtistId,
                                    artistName = detailTitle.orEmpty(),
                                    coverArtId = detailArtistCoverArtId ?: detailSongs.firstOrNull()?.coverArtId
                                )
                            }
                        } else null,
                        songs = detailSongs,
                        isLoading = isLoadingDetail,
                        client = client,
                        currentSongId = playbackState.currentSong?.id,
                        onBack = { detailTitle = null; detailPlaylistId = null },
                        onPlaySong = { idx ->
                            if (detailSongs.size == 1 && detailPlaylistId == null) {
                                player.playSingleWithRadio(client, detailSongs.first())
                            } else {
                                player.playQueue(client, detailSongs, idx)
                            }
                        },
                        onPlayNext = handlePlayNext,
                        duplicateCount = remember(detailPlaylistId, detailSongs) {
                            if (detailPlaylistId == null) 0 else {
                                val seenIds = HashSet<String>()
                                val seenMeta = HashSet<String>()
                                var dups = 0
                                detailSongs.forEach { s ->
                                    val tk = s.title.replace(Regex("^\\s*\\[HDD\\]\\s*", RegexOption.IGNORE_CASE), "").trim().lowercase()
                                    val ak = s.artist.trim().lowercase()
                                    val mk = if (tk.isNotBlank()) "$tk|||$ak" else ""
                                    if (!seenIds.add(s.id) || (mk.isNotBlank() && !seenMeta.add(mk))) dups++
                                }
                                dups
                            }
                        },
                        onLongPressSongAt = detailPlaylistId?.let {
                            { idx, s ->
                                contextMenuQueueIndex = null
                                contextMenuPlaylistIndex = idx
                                contextMenuSong = s
                            }
                        },
                        onRemoveDuplicates = detailPlaylistId?.let { plId ->
                            {
                                scope.launch {
                                    val res = client.removeDuplicatesFromPlaylist(plId, detailSongs)
                                    val removedCount = res.getOrDefault(0)
                                    if (res.isSuccess && removedCount > 0) {
                                        val refreshed = client.getPlaylistSongs(plId)
                                        detailSongs = refreshed
                                        detailSubtitle = "Playlist • ${str.songsCount(refreshed.size)}"
                                        toastInfo = "${str.removedDuplicatesMsg} (-$removedCount)" to true
                                        toastSeq++
                                        loadAllData()
                                    } else if (res.isFailure) {
                                        toastInfo = "Lỗi dọn bài trùng" to false
                                        toastSeq++
                                    }
                                }
                            }
                        },
                        onDownloadAll = {
                            if (detailSongs.isNotEmpty()) {
                                toastInfo = "${str.downloadAllBtn} (${detailSongs.size})..." to true
                                toastSeq++
                                player.downloadSongsBatch(client, detailSongs) { okCnt, tot ->
                                    toastInfo = if (tot == 0) {
                                        str.alreadyDownloadedMsg to false
                                    } else {
                                        "Đã tải xong $okCnt/$tot bài" to (okCnt > 0)
                                    }
                                    toastSeq++
                                }
                            }
                        }
                    )
                } else {
                    when (currentTab) {
                        NavTab.HOME -> HomeTab(
                            client = client,
                            recentlyPlayedLocal = playbackState.recentlyPlayedLocal,
                            recentAlbums = recentAlbums,
                            mostPlayedAlbums = mostPlayedAlbums,
                            selfHostedLosslessSongs = selfHostedLosslessSongs,
                            newestAlbums = newestAlbums,
                            playlists = visiblePlaylists,
                            starredData = starredData,
                            allArtists = allArtists,
                            randomSongs = randomSongs,
                            isRefreshing = isRefreshing,
                            currentSongId = playbackState.currentSong?.id,
                            isCasting = playbackState.castDeviceName != null,
                            onOpenSpeakers = { showSpeakerPicker = true },
                            onOpenSettings = { showSettings = true },
                            onRefresh = { loadAllData() },
                            homeSectionOrder = playbackState.settings.homeSectionOrder,
                            hiddenHomeSections = playbackState.settings.hiddenHomeSections,
                            onShuffleSelfHosted = { shuffleSelfHosted() },
                            onPlaySong = { list, idx -> player.playQueue(client, list, idx) },
                            onPlayWithRadio = { song -> player.playSingleWithRadio(client, song, forceRadio = true) },
                            onPlayNext = handlePlayNext,
                            onOpenAlbum = openAlbum,
                            onOpenPlaylist = openPlaylist,
                            onOpenArtist = openArtist,
                            onOpenLikedSongs = openLikedSongs,
                            onOpenDailyMix = openDailyMix,
                            remotePlayQueue = playbackState.remotePlayQueue,
                            onResumeRemoteQueue = { player.resumeRemotePlayQueue(client) },
                            onDismissRemoteQueue = { player.dismissRemotePlayQueue() }
                        )
                        NavTab.SEARCH -> SearchTab(
                            client = client,
                            prefs = prefs,
                            currentSongId = playbackState.currentSong?.id,
                            language = playbackState.settings.language,
                            onShowToast = { msg, ok -> toastInfo = msg to ok; toastSeq++ },
                            onPlaySong = { list, idx ->
                                val picked = list.getOrNull(idx)
                                if (picked != null) {
                                    player.playSingleWithRadio(client, picked)
                                }
                            },
                            onPlayNext = handlePlayNext
                        )
                        NavTab.LIBRARY -> LibraryTab(
                            client = client,
                            prefs = prefs,
                            playlists = visiblePlaylists,
                            starredData = starredData,
                            downloadedSongs = playbackState.downloadedSongs,
                            onRemoveDownloaded = { sid -> player.removeDownloadedSong(sid) },
                            allArtists = allArtists,
                            newestAlbums = newestAlbums,
                            currentSongId = playbackState.currentSong?.id,
                            onOpenPlaylist = openPlaylist,
                            onDeletePlaylist = { pl ->
                                val updatedHidden = playbackState.settings.hiddenPlaylistIds + pl.id
                                player.updateSettings(playbackState.settings.copy(hiddenPlaylistIds = updatedHidden))
                                playlists = playlists.filterNot { it.id == pl.id }
                                scope.launch {
                                    client.deletePlaylist(pl.id)
                                }
                            },
                            onOpenAlbum = openAlbum,
                            onOpenArtist = openArtist,
                            onToggleStarArtist = { ar ->
                                toggleStarArtist(ar.id, ar.name, ar.coverArtId, ar.albumCount)
                            },
                            onOpenLikedSongs = openLikedSongs,
                            onPlaySong = { list, idx -> player.playQueue(client, list, idx) },
                            onPlaySingleWithRadio = { song -> player.playSingleWithRadio(client, song) },
                            onPlayNext = handlePlayNext
                        )
                        NavTab.AURRAL -> AurralTab(
                            savedUrl = playbackState.settings.aurralUrl,
                            onSaveUrl = { newUrl ->
                                player.updateSettings(playbackState.settings.copy(aurralUrl = newUrl))
                            }
                        )
                    }
                }

                // Floating feedback pill for Add-to-Queue / Duplicate notice
                val currentToast = toastInfo
                if (currentToast != null) {
                    val (msg, isAdded) = currentToast
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isAdded) Color(0xFF1F3B28) else Color(0xFF3A2D16))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isAdded) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                            contentDescription = null,
                            tint = if (isAdded) SpotifyGreen else LosslessGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            msg,
                            color = SpotifyTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (playbackState.currentSong != null && !isLiquidGlass) {
                MiniPlayerBar(
                    client = client,
                    state = playbackState,
                    onClick = { showNowPlaying = true },
                    onPrevious = { player.previous() },
                    onPlayPause = { player.togglePlayPause() },
                    onNext = { player.next() }
                )
            }
        }
        }
    }

    val shellBg = if (isLiquidGlass) Color(0xFF070A0D) else SpotifyBg

    if (isLandscape && isLiquidGlass) {
        // True Liquid Glass Car / Landscape Shell: ambient glow + floating left glass capsule dock + floating MiniPlayer over scrolling covers!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to lerp(Color(0xFF070A0D), SpotifyGreen, 0.26f),
                            0.32f to Color(0xFF080B0F),
                            1.0f to Color(0xFF05070A)
                        )
                    )
                )
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Floating Vertical Liquid Glass Capsule Dock (matches mobile glass dock)
                Column(
                    modifier = Modifier
                        .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
                        .width(86.dp)
                        .fillMaxHeight()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(30.dp),
                            tintColor = Color(0xFF101620),
                            tintWeight = 0.10f,
                            accentGlow = SpotifyGreen,
                            baseAlpha = 0.62f,
                            borderWidth = 1.2.dp
                        )
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidGlassSurface(
                                shape = CircleShape,
                                tintColor = Color(0xFF101A22),
                                tintWeight = 0.22f,
                                accentGlow = SpotifyGreen,
                                baseAlpha = 0.60f,
                                borderWidth = 1.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = "KhoaFy",
                            tint = SpotifyGreen,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    visibleNavTabs.forEach { tab ->
                        val selected = currentTab == tab && detailTitle == null
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .then(
                                    if (selected) {
                                        Modifier
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        SpotifyGreen.copy(alpha = 0.34f),
                                                        SpotifyGreen.copy(alpha = 0.14f)
                                                    )
                                                )
                                            )
                                            .border(
                                                1.dp,
                                                Color.White.copy(alpha = 0.36f),
                                                RoundedCornerShape(20.dp)
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    detailTitle = null
                                    currentTab = tab
                                }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                when (tab) {
                                    NavTab.HOME -> Icons.Rounded.Home
                                    NavTab.SEARCH -> Icons.Rounded.Search
                                    NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                    NavTab.AURRAL -> Icons.Rounded.CloudDownload
                                },
                                contentDescription = tab.label,
                                tint = if (selected) SpotifyGreen else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                navTabLabel(tab),
                                color = if (selected) SpotifyGreen else Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlassSurface(shape = CircleShape, tintColor = Color(0xFF101620), baseAlpha = 0.54f, borderWidth = 0.9.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Cài đặt", tint = SpotifyTextPrimary, modifier = Modifier.size(22.dp))
                    }
                }

                // Right Content Area with Floating Glass MiniPlayer overlaying scrolling covers
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    contentBlock(Modifier.fillMaxSize())

                    if (playbackState.currentSong != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(104.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0x9906090D),
                                            Color(0xDD05070A)
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            MiniPlayerBar(
                                client = client,
                                state = playbackState,
                                onClick = { showNowPlaying = true },
                                onPrevious = { player.previous() },
                                onPlayPause = { player.togglePlayPause() },
                                onNext = { player.next() }
                            )
                        }
                    }
                }
            }
        }
    } else if (isLandscape) {
        Row(modifier = Modifier.fillMaxSize().background(shellBg)) {
            NavigationRail(
                containerColor = if (isMaterialYou) LocalKhoaFyPalette.current.navBarBg else Color(0xFF0A0A0A),
                contentColor = SpotifyTextPrimary
            ) {
                Spacer(Modifier.height(12.dp))
                Icon(
                    Icons.Rounded.MusicNote,
                    contentDescription = "KhoaFy",
                    tint = SpotifyGreen,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(Modifier.height(20.dp))
                visibleNavTabs.forEach { tab ->
                    NavigationRailItem(
                        selected = currentTab == tab && detailTitle == null,
                        onClick = {
                            detailTitle = null
                            currentTab = tab
                        },
                        icon = {
                            Icon(
                                when (tab) {
                                    NavTab.HOME -> Icons.Rounded.Home
                                    NavTab.SEARCH -> Icons.Rounded.Search
                                    NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                    NavTab.AURRAL -> Icons.Rounded.CloudDownload
                                },
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(navTabLabel(tab), fontSize = 11.sp) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = SpotifyGreen,
                            selectedTextColor = SpotifyGreen,
                            indicatorColor = if (isMaterialYou) LocalKhoaFyPalette.current.indicatorBg else SpotifySurfaceLight
                        )
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }, modifier = Modifier.padding(bottom = 12.dp)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Cài đặt", tint = SpotifyTextSecondary)
                }
            }
            contentBlock(Modifier.weight(1f))
        }
    } else if (isLiquidGlass) {
        // Liquid Glass Floating Edge-to-Edge Shell (iOS 26 style)
        Box(modifier = Modifier.fillMaxSize().background(shellBg)) {
            contentBlock(Modifier.fillMaxSize())

            // Bottom soft vignette so floating glass dock & MiniPlayer pop cleanly
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(if (playbackState.currentSong != null) 186.dp else 108.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xCC06080B),
                                Color(0xF005070A)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (playbackState.currentSong != null) {
                    MiniPlayerBar(
                        client = client,
                        state = playbackState,
                        onClick = { showNowPlaying = true },
                        onPrevious = { player.previous() },
                        onPlayPause = { player.togglePlayPause() },
                        onNext = { player.next() }
                    )
                }

                // Floating Liquid Glass Capsule Navigation Dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(32.dp),
                            tintColor = Color(0xFF10151C),
                            tintWeight = 0.08f,
                            accentGlow = SpotifyGreen,
                            baseAlpha = 0.78f,
                            borderWidth = 1.1.dp
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    visibleNavTabs.forEach { tab ->
                        val selected = currentTab == tab && detailTitle == null
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(26.dp))
                                .then(
                                    if (selected) {
                                        Modifier
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        SpotifyGreen.copy(alpha = 0.30f),
                                                        SpotifyGreen.copy(alpha = 0.14f)
                                                    )
                                                )
                                            )
                                            .border(
                                                0.9.dp,
                                                Color.White.copy(alpha = 0.28f),
                                                RoundedCornerShape(26.dp)
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    detailTitle = null
                                    currentTab = tab
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                when (tab) {
                                    NavTab.HOME -> Icons.Rounded.Home
                                    NavTab.SEARCH -> Icons.Rounded.Search
                                    NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                    NavTab.AURRAL -> Icons.Rounded.CloudDownload
                                },
                                contentDescription = tab.label,
                                tint = if (selected) SpotifyGreen else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                navTabLabel(tab),
                                color = if (selected) SpotifyGreen else Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    } else {
        val pal = LocalKhoaFyPalette.current
        val m3Mode = isMaterialYou
        Scaffold(
            containerColor = SpotifyBg,
            bottomBar = {
                NavigationBar(
                    containerColor = if (m3Mode) pal.navBarBg else Color(0xFF0E0E0E),
                    tonalElevation = if (m3Mode) 3.dp else 0.dp
                ) {
                    visibleNavTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab && detailTitle == null,
                            onClick = {
                                detailTitle = null
                                currentTab = tab
                            },
                            icon = {
                                Icon(
                                    when (tab) {
                                        NavTab.HOME -> Icons.Rounded.Home
                                        NavTab.SEARCH -> Icons.Rounded.Search
                                        NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                        NavTab.AURRAL -> Icons.Rounded.CloudDownload
                                    },
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    navTabLabel(tab),
                                    fontWeight = if (m3Mode && currentTab == tab && detailTitle == null) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = if (m3Mode) pal.onPrimaryContainer else SpotifyGreen,
                                selectedTextColor = if (m3Mode) pal.textPrimary else SpotifyGreen,
                                unselectedIconColor = pal.textSecondary,
                                unselectedTextColor = pal.textSecondary,
                                indicatorColor = if (m3Mode) pal.indicatorBg else SpotifySurfaceLight
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            contentBlock(Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun greetingByHour(): String {
    val str = LocalStrings.current
    return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..10 -> str.greetMorning
        in 11..13 -> str.greetNoon
        in 14..17 -> str.greetAfternoon
        else -> str.greetEvening
    }
}

@Composable
private fun navTabLabel(tab: NavTab): String {
    val str = LocalStrings.current
    return when (tab) {
        NavTab.HOME -> str.navHome
        NavTab.SEARCH -> str.navSearch
        NavTab.LIBRARY -> str.navLibrary
        NavTab.AURRAL -> str.navAurral
    }
}



private fun normalizeAurralUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

@Composable
private fun AurralTab(
    savedUrl: String,
    onSaveUrl: (String) -> Unit
) {
    val str = LocalStrings.current
    var urlDraft by remember(savedUrl) { mutableStateOf(savedUrl) }
    var showEditDialog by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableStateOf(0) }
    var currentUrl by remember(savedUrl) { mutableStateOf(savedUrl) }
    var webErrorMsg by remember(savedUrl) { mutableStateOf<String?>(null) }
    val localCtx = LocalContext.current

    BackHandler(enabled = savedUrl.isNotBlank() && canGoBack) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    if (showEditDialog) {
        var dialogInput by remember(savedUrl) { mutableStateOf(savedUrl) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = SpotifySurface,
            titleContentColor = SpotifyTextPrimary,
            textContentColor = SpotifyTextPrimary,
            title = { Text(str.aurralEditUrlTitle, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dialogInput,
                        onValueChange = { dialogInput = it },
                        placeholder = { Text(str.aurralUrlPlaceholder, color = SpotifyTextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SpotifyGreen,
                            unfocusedBorderColor = SpotifySurfaceLight,
                            focusedTextColor = SpotifyTextPrimary,
                            unfocusedTextColor = SpotifyTextPrimary,
                            cursorColor = SpotifyGreen
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = normalizeAurralUrl(dialogInput)
                        onSaveUrl(cleaned)
                        showEditDialog = false
                        if (cleaned.isNotBlank()) {
                            webViewRef?.loadUrl(cleaned)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(str.aurralSaveBtn, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(str.cancelLabel, color = SpotifyTextSecondary)
                }
            }
        )
    }

    if (savedUrl.isBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SpotifyBg)
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SpotifySurface)
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(SpotifyGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = SpotifyGreen,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    str.aurralSetupTitle,
                    color = SpotifyTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    str.aurralSetupSubtitle,
                    color = SpotifyTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    placeholder = { Text(str.aurralUrlPlaceholder, color = SpotifyTextSecondary, fontSize = 13.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val cleaned = normalizeAurralUrl(urlDraft)
                            if (cleaned.isNotBlank()) onSaveUrl(cleaned)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SpotifyGreen,
                        unfocusedBorderColor = SpotifySurfaceLight,
                        focusedContainerColor = SpotifyBg,
                        unfocusedContainerColor = SpotifyBg,
                        focusedTextColor = SpotifyTextPrimary,
                        unfocusedTextColor = SpotifyTextPrimary,
                        cursorColor = SpotifyGreen
                    )
                )
                Button(
                    enabled = urlDraft.trim().isNotBlank(),
                    onClick = {
                        val cleaned = normalizeAurralUrl(urlDraft)
                        if (cleaned.isNotBlank()) onSaveUrl(cleaned)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(str.aurralSaveAndOpen, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0D0D0D))
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SpotifySurface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) SpotifyTextPrimary else SpotifyTextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = canGoForward,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (canGoForward) SpotifyTextPrimary else SpotifyTextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.reload() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Reload",
                        tint = SpotifyGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = currentUrl.removePrefix("https://").removePrefix("http://"),
                    color = SpotifyTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showEditDialog = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                IconButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit URL",
                        tint = SpotifyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val target = currentUrl.ifBlank { savedUrl }
                        if (target.isNotBlank()) {
                            runCatching {
                                localCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                            }
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.OpenInBrowser,
                        contentDescription = "Open in browser",
                        tint = SpotifyTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (isLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = SpotifyGreen,
                    trackColor = SpotifySurfaceLight,
                    modifier = Modifier.fillMaxWidth().height(2.dp)
                )
            }

            if (!webErrorMsg.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3A1F1F))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        webErrorMsg!!,
                        color = Color(0xFFFFB4AB),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            webErrorMsg = null
                            webViewRef?.clearCache(true)
                            webViewRef?.reload()
                        }
                    ) {
                        Text("Tải lại", color = SpotifyGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = { webErrorMsg = null },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color(0xFFFFB4AB),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // CRITICAL: Explicit MATCH_PARENT prevents 100vh SPA apps (Aurral) from collapsing to 0px black screen in Compose!
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.parseColor("#0D0D0D"))
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(false)
                            allowFileAccess = true
                            allowContentAccess = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = false
                            displayZoomControls = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            mediaPlaybackRequiresUserGesture = false
                            // Strip "; wv)" so Cloudflare & Aurral SPA treat this identically to Chrome Mobile
                            userAgentString = userAgentString.replace("; wv)", ")")
                        }
                        runCatching {
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = false

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                webErrorMsg = null
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                runCatching { CookieManager.getInstance().flush() }
                                view?.requestLayout()
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    webErrorMsg = "Lỗi tải trang: ${error?.description ?: "Không kết nối được"}"
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                webErrorMsg = "WebView bị ngắt, bấm Tải lại"
                                return true
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                isLoading = newProgress < 100
                            }
                        }
                        onResume()
                        webViewRef = this
                        loadUrl(savedUrl)
                    }
                },
                update = { wv ->
                    if (wv.layoutParams == null || wv.layoutParams.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                        wv.layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    webViewRef = wv
                }
            )
        }
    }
}

@Composable
private fun homeFilterLabel(f: HomeFilter): String {
    val str = LocalStrings.current
    return when (f) {
        HomeFilter.ALL -> str.filterAll
        HomeFilter.DAILY_MIX -> str.filterDailyMix
        HomeFilter.RECENT -> str.filterRecent
        HomeFilter.MOST_PLAYED -> str.filterMostPlayed
        HomeFilter.SELF_HOSTED -> str.filterSelfHosted
        HomeFilter.FAVORITES -> str.filterFavorites
        HomeFilter.ARTISTS -> str.filterArtists
    }
}

@Composable
private fun libraryFilterLabel(f: LibraryFilter): String {
    val str = LocalStrings.current
    return when (f) {
        LibraryFilter.PLAYLISTS -> str.libPlaylists
        LibraryFilter.HDD_LOSSLESS -> str.libHddLossless
        LibraryFilter.LIKED -> str.libLiked
        LibraryFilter.DOWNLOADED -> str.libDownloaded
        LibraryFilter.ARTISTS -> str.libArtists
        LibraryFilter.ALBUMS -> str.libAlbums
    }
}

private data class DailyMixItem(
    val id: String,
    val number: Int,
    val title: String,
    val subtitle: String,
    val coverArtId: String?,
    val badgeColor: Color,
    val songs: List<Song>,
    val isArtistRadio: Boolean = false,
    val artistName: String = "",
    val seedSong: Song? = null
)

private fun buildDailyMixes(
    recentlyPlayed: List<Song>,
    likedSongs: List<Song>,
    losslessSongs: List<Song>,
    randomSongs: List<Song>,
    allArtists: List<ArtistItem> = emptyList()
): List<DailyMixItem> {
    val allPool = (recentlyPlayed + likedSongs + losslessSongs + randomSongs).distinctBy { it.id }
    if (allPool.size < 4) return emptyList()

    val cal = Calendar.getInstance()
    val daySeed = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    val rng = java.util.Random(daySeed)

    val mixBadgePalette = listOf(
        Color(0xFF1DB954),
        Color(0xFF2196F3),
        Color(0xFFFF9800),
        Color(0xFFA855F7)
    )
    val radioBadgePalette = listOf(
        Color(0xFFEB5432),
        Color(0xFF00BCD4),
        Color(0xFFEC4899),
        Color(0xFFF5C542)
    )

    // Score artists by listening frequency (recent plays weighted x2 + liked songs x1)
    val artistScores = LinkedHashMap<String, Int>()
    val artistSongsMap = LinkedHashMap<String, MutableList<Song>>()

    fun addArtistTrack(s: Song, weight: Int) {
        val raw = s.artist.trim()
        if (raw.isBlank() || raw.equals("Nghệ sĩ không rõ", true) || raw.equals("Various Artists", true) || raw.equals("Unknown Artist", true)) {
            return
        }
        val primary = raw.split(",", "&", "ft.", "feat.", "|").firstOrNull()?.trim().orEmpty()
        if (primary.isBlank()) return
        artistScores[primary] = (artistScores[primary] ?: 0) + weight
        artistSongsMap.getOrPut(primary) { mutableListOf() }.add(s)
    }

    recentlyPlayed.forEach { addArtistTrack(it, 2) }
    likedSongs.forEach { addArtistTrack(it, 1) }

    val topArtistGroups = artistScores.entries
        .sortedByDescending { it.value }
        .map { it.key to (artistSongsMap[it.key]?.distinctBy { s -> s.id } ?: emptyList()) }
        .filter { it.second.isNotEmpty() }

    val mixes = mutableListOf<DailyMixItem>()
    val usedLeadIds = HashSet<String>()

    fun makeDailyMix(num: Int, seedTracks: List<Song>, fallbackPool: List<Song>): DailyMixItem? {
        val combined = LinkedHashMap<String, Song>()
        seedTracks.forEach { combined[it.id] = it }
        val extras = fallbackPool.filter { it.id !in combined }.toMutableList()
        java.util.Collections.shuffle(extras, rng)
        for (s in extras) {
            if (combined.size >= 18) break
            combined[s.id] = s
        }
        val list = combined.values.toList()
        if (list.isEmpty()) return null
        val lead = list.firstOrNull { usedLeadIds.add(it.id) } ?: list.first()
        val artistsSummary = list.map { it.artist.trim() }
            .filter { it.isNotBlank() && it != "Nghệ sĩ không rõ" }
            .distinct()
            .take(3)
            .joinToString(", ")
        return DailyMixItem(
            id = "daily_mix_$num",
            number = num,
            title = "Daily Mix $num",
            subtitle = if (artistsSummary.isNotBlank()) "$artistsSummary..." else "Mix #$num",
            coverArtId = lead.coverArtId,
            badgeColor = mixBadgePalette[(num - 1) % mixBadgePalette.size],
            songs = list,
            isArtistRadio = false
        )
    }

    // 1. Keep all 4 Daily Mixes (Daily Mix 1 - 4)
    val mix1Seeds = topArtistGroups.take(2).flatMap { it.second }.ifEmpty { recentlyPlayed.take(10) }
    makeDailyMix(1, mix1Seeds, likedSongs + randomSongs)?.let { mixes.add(it) }

    val mix2Seeds = topArtistGroups.drop(2).take(3).flatMap { it.second }.ifEmpty { likedSongs.shuffled(rng).take(10) }
    makeDailyMix(2, mix2Seeds, recentlyPlayed + randomSongs)?.let { mixes.add(it) }

    val mix3Seeds = if (losslessSongs.size >= 4) losslessSongs.shuffled(rng).take(12) else likedSongs.reversed().take(10)
    makeDailyMix(3, mix3Seeds, losslessSongs + randomSongs)?.let { mixes.add(it) }

    val mix4Seeds = randomSongs.shuffled(rng).take(12)
    makeDailyMix(4, mix4Seeds, likedSongs + recentlyPlayed)?.let { mixes.add(it) }

    // 2. Append 4 Artist Radio Mixes for top 4 most-listened artists (swipe horizontally in the same row!)
    val radioArtists = topArtistGroups.take(4).toMutableList()
    if (radioArtists.size < 4 && allArtists.isNotEmpty()) {
        val existingNames = radioArtists.map { it.first.lowercase() }.toHashSet()
        for (ar in allArtists) {
            if (radioArtists.size >= 4) break
            if (ar.name.isNotBlank() && existingNames.add(ar.name.lowercase())) {
                val matchingSong = allPool.firstOrNull { it.artist.contains(ar.name, ignoreCase = true) }
                if (matchingSong != null) {
                    radioArtists.add(ar.name to listOf(matchingSong))
                }
            }
        }
    }

    radioArtists.forEachIndexed { idx, (artistName, artistTracks) ->
        val seed = artistTracks.first()
        val matchedArtistObj = allArtists.firstOrNull { it.name.equals(artistName, ignoreCase = true) }
        val coverId = matchedArtistObj?.coverArtId?.takeIf { it.isNotBlank() } ?: seed.coverArtId
        mixes.add(
            DailyMixItem(
                id = "artist_radio_${artistName.lowercase()}_$idx",
                number = idx + 1,
                title = "$artistName Radio",
                subtitle = "$artistName & nghệ sĩ tương tự...",
                coverArtId = coverId,
                badgeColor = radioBadgePalette[idx % radioBadgePalette.size],
                songs = artistTracks,
                isArtistRadio = true,
                artistName = artistName,
                seedSong = seed
            )
        )
    }

    return mixes
}

@Composable
private fun HomeTab(
    client: SubsonicClient,
    recentlyPlayedLocal: List<Song>,
    recentAlbums: List<AlbumItem>,
    mostPlayedAlbums: List<AlbumItem>,
    selfHostedLosslessSongs: List<Song>,
    newestAlbums: List<AlbumItem>,
    playlists: List<PlaylistItem>,
    starredData: StarredData,
    allArtists: List<ArtistItem>,
    randomSongs: List<Song>,
    isRefreshing: Boolean,
    currentSongId: String?,
    isCasting: Boolean,
    homeSectionOrder: List<String>,
    hiddenHomeSections: Set<String>,
    onOpenSpeakers: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onShuffleSelfHosted: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayWithRadio: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onOpenAlbum: (AlbumItem) -> Unit,
    onOpenPlaylist: (PlaylistItem) -> Unit,
    onOpenArtist: (ArtistItem) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenDailyMix: (DailyMixItem) -> Unit,
    remotePlayQueue: RemotePlayQueue? = null,
    onResumeRemoteQueue: () -> Unit = {},
    onDismissRemoteQueue: () -> Unit = {}
) {
    val str = LocalStrings.current
    val onSongLongPress = LocalOnSongLongPress.current
    val homeHaptic = LocalHapticFeedback.current
    var selectedFilter by remember { mutableStateOf(HomeFilter.ALL) }
    val displayArtists = remember(starredData.artists, allArtists) {
        if (starredData.artists.isNotEmpty()) starredData.artists else allArtists.take(15)
    }
    val dailyMixes = remember(recentlyPlayedLocal, starredData.songs, selfHostedLosslessSongs, randomSongs, allArtists) {
        buildDailyMixes(recentlyPlayedLocal, starredData.songs, selfHostedLosslessSongs, randomSongs, allArtists)
    }
    val quickPool = remember(randomSongs, starredData.songs, selfHostedLosslessSongs, recentlyPlayedLocal) {
        if (randomSongs.size >= 8) {
            randomSongs.take(20)
        } else {
            (randomSongs + starredData.songs + selfHostedLosslessSongs + recentlyPlayedLocal)
                .distinctBy { it.id }
                .take(20)
        }
    }
    val visibleSections = remember(homeSectionOrder, hiddenHomeSections) {
        homeSectionOrder.filter { it !in hiddenHomeSections }
    }

    val homeCfg = LocalConfiguration.current
    val isWideHome = homeCfg.screenWidthDp >= 600
    val glassMode = isLiquidGlass
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 18.dp,
            bottom = when { glassMode && !isWideHome -> 176.dp; glassMode && isWideHome -> 104.dp; else -> 24.dp }
        ),
        verticalArrangement = Arrangement.spacedBy(if (isWideHome) 32.dp else 28.dp)
    ) {
        // Header + Greeting + Cast / Refresh / Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    greetingByHour(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SpotifyTextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (glassMode) 8.dp else 0.dp)
                ) {
                    val iconBtnMod = if (glassMode) {
                        Modifier
                            .size(40.dp)
                            .liquidGlassSurface(shape = CircleShape, baseAlpha = 0.56f, borderWidth = 0.9.dp)
                    } else {
                        Modifier
                    }
                    IconButton(onClick = onOpenSpeakers, modifier = iconBtnMod) {
                        Icon(
                            if (isCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            contentDescription = "Cast",
                            tint = if (isCasting) SpotifyGreen else SpotifyTextPrimary
                        )
                    }
                    IconButton(onClick = onRefresh, modifier = iconBtnMod) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = SpotifyTextPrimary)
                    }
                    IconButton(onClick = onOpenSettings, modifier = iconBtnMod) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = SpotifyTextPrimary)
                    }
                }
            }
        }

        // Spotify / Liquid Glass Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HomeFilter.entries) { filter ->
                    val selected = selectedFilter == filter
                    val m3Mode = isMaterialYou
                    val pal = LocalKhoaFyPalette.current
                    val chipMod = when {
                        glassMode && selected -> Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
                        glassMode -> Modifier.liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            tintColor = Color(0xFF151B22),
                            baseAlpha = 0.58f,
                            borderWidth = 0.9.dp
                        )
                        m3Mode && selected -> Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.primaryContainer)
                            .border(1.dp, SpotifyGreen.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        m3Mode -> Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Transparent)
                            .border(1.dp, pal.outline, RoundedCornerShape(10.dp))
                        else -> Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) SpotifyGreen else SpotifySurfaceLight)
                    }
                    Box(
                        modifier = chipMod
                            .clickable { selectedFilter = filter }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            homeFilterLabel(filter),
                            color = when {
                                selected && m3Mode -> pal.onPrimaryContainer
                                selected -> Color.Black
                                else -> SpotifyTextPrimary
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        if (remotePlayQueue != null) {
            val rSong = remotePlayQueue.songs.firstOrNull { it.id == remotePlayQueue.currentId } ?: remotePlayQueue.songs.firstOrNull()
            if (rSong != null) {
                item(key = "sec_remote_resume") {
                    val resumeMod = if (glassMode) {
                        Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                tintColor = Color(0xFF101C22),
                                tintWeight = 0.24f,
                                accentGlow = SpotifyGreen,
                                baseAlpha = 0.72f,
                                borderWidth = 1.dp
                            )
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SpotifySurface)
                            .border(1.dp, SpotifyGreen.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    }
                    Row(
                        modifier = resumeMod
                            .clickable { onResumeRemoteQueue() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArtBox(
                            url = client.getCoverArtUrl(rSong.coverArtId, 200),
                            contentDescription = rSong.title,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                str.resumeFromOtherDevice,
                                color = SpotifyGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                rSong.title,
                                color = SpotifyTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${rSong.artist} • ${formatTime(remotePlayQueue.positionMs)}",
                                color = SpotifyTextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(SpotifyGreen)
                                .clickable { onResumeRemoteQueue() }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(str.resumeBtn, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        IconButton(onClick = onDismissRemoteQueue, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = str.closeLabel, tint = SpotifyTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (isRefreshing && randomSongs.isEmpty() && playlists.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SpotifyGreen)
                }
            }
        }

        // Dynamically ordered & toggleable Home sections
        visibleSections.forEach { sectionId ->
            when (sectionId) {
                HomeSectionIds.QUICK_GRID -> {
                    if (selectedFilter == HomeFilter.ALL && (playlists.isNotEmpty() || starredData.songs.isNotEmpty())) {
                        item(key = "sec_quick_grid") {
                            val quickCards = buildList {
                                if (starredData.songs.isNotEmpty()) {
                                    add(Triple(str.likedSongs, null as String?, { onOpenLikedSongs() }))
                                }
                                playlists.take(if (starredData.songs.isNotEmpty()) 5 else 6).forEach { pl ->
                                    add(Triple(pl.name, client.getCoverArtUrl(pl.coverArtId, 200), { onOpenPlaylist(pl) }))
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                quickCards.chunked(2).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { (title, url, action) ->
                                            val qgMod = if (glassMode) {
                                                Modifier
                                                    .weight(1f)
                                                    .height(58.dp)
                                                    .liquidGlassSurface(
                                                        shape = RoundedCornerShape(14.dp),
                                                        tintColor = Color(0xFF121822),
                                                        tintWeight = 0.08f,
                                                        accentGlow = SpotifyGreen,
                                                        baseAlpha = 0.60f,
                                                        borderWidth = 0.9.dp
                                                    )
                                            } else {
                                                Modifier
                                                    .weight(1f)
                                                    .height(56.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(SpotifySurfaceLight)
                                            }
                                            Row(
                                                modifier = qgMod.clickable(onClick = action),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (title == str.likedSongs && url == null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(56.dp)
                                                            .background(
                                                                Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                                    }
                                                } else {
                                                    CoverArtBox(
                                                        url = url,
                                                        contentDescription = title,
                                                        modifier = Modifier.size(56.dp),
                                                        fallbackIcon = Icons.Rounded.QueueMusic
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    title,
                                                    color = SpotifyTextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                            }
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.RECENTLY_PLAYED -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.RECENT) && recentlyPlayedLocal.isNotEmpty()) {
                        item(key = "sec_recently_played") {
                            SectionHeader(str.recentlyPlayed)
                            Spacer(Modifier.height(14.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recentlyPlayedLocal.take(15), key = { it.id }) { song ->
                                    SongSquareCard(
                                        song = song,
                                        coverUrl = client.getCoverArtUrl(song.coverArtId, 400),
                                        isPlayingThis = song.id == currentSongId,
                                        showQualityTag = false,
                                        // Start Smart Radio of similar tracks/artist instead of queueing mixed recent history!
                                        onClick = { onPlayWithRadio(song) }
                                    )
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.DAILY_MIX -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.DAILY_MIX) && dailyMixes.isNotEmpty()) {
                        item(key = "sec_daily_mix") {
                            val heroCardWidth = if (isWideHome) {
                                280.dp
                            } else {
                                (homeCfg.screenWidthDp.dp - 52.dp).coerceIn(260.dp, 350.dp)
                            }
                            val heroCardHeight = if (isWideHome) 250.dp else 310.dp

                            Column {
                                SectionHeader(str.dailyMixHeader)
                                Spacer(Modifier.height(14.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(dailyMixes, key = { it.id }) { mix ->
                                        Box(
                                            modifier = Modifier
                                                .width(heroCardWidth)
                                                .height(heroCardHeight)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { onOpenDailyMix(mix) }
                                        ) {
                                            CoverArtBox(
                                                url = client.getCoverArtUrl(mix.coverArtId, 600),
                                                contentDescription = mix.title,
                                                modifier = Modifier.fillMaxSize(),
                                                fallbackIcon = if (mix.isArtistRadio) Icons.Rounded.Radio else Icons.Rounded.AutoAwesome
                                            )
                                            // Top & bottom dark gradient scrim for crisp text legibility
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            colorStops = arrayOf(
                                                                0.0f to Color.Black.copy(alpha = 0.72f),
                                                                0.34f to Color.Black.copy(alpha = 0.16f),
                                                                0.66f to Color.Black.copy(alpha = 0.14f),
                                                                1.0f to Color.Black.copy(alpha = 0.84f)
                                                            )
                                                        )
                                                    )
                                            )
                                            // Top overlay: Badge + Title + Track count + Play button
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(mix.badgeColor)
                                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                                    ) {
                                                        Text(
                                                            if (mix.isArtistRadio) "RADIO" else "MIX ${mix.number}",
                                                            color = Color.Black,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        mix.title,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 21.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        if (mix.isArtistRadio) str.songsCount(50) else str.songsCount(mix.songs.size),
                                                        color = Color.White.copy(alpha = 0.82f),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.55f))
                                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                                        .clickable {
                                                            if (mix.isArtistRadio && mix.seedSong != null) {
                                                                onPlayWithRadio(mix.seedSong)
                                                            } else if (mix.songs.isNotEmpty()) {
                                                                onPlaySong(mix.songs, 0)
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.PlayArrow,
                                                        contentDescription = str.playAll,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }
                                            // Bottom overlay: Artists subtitle + colored accent bar
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                            ) {
                                                Text(
                                                    mix.subtitle,
                                                    color = Color.White.copy(alpha = 0.92f),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(4.dp)
                                                        .background(mix.badgeColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.RECENT_ALBUMS -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.RECENT) && recentAlbums.isNotEmpty()) {
                        item(key = "sec_recent_albums") {
                            SectionHeader(str.recentAlbums)
                            Spacer(Modifier.height(14.dp))
                            AlbumCarousel(client, recentAlbums, onOpenAlbum)
                        }
                    }
                }

                HomeSectionIds.MOST_PLAYED -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.MOST_PLAYED) && mostPlayedAlbums.isNotEmpty()) {
                        item(key = "sec_most_played") {
                            SectionHeader(str.mostPlayed)
                            Spacer(Modifier.height(14.dp))
                            AlbumCarousel(client, mostPlayedAlbums, onOpenAlbum)
                        }
                    }
                }

                HomeSectionIds.SELF_HOSTED -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.SELF_HOSTED) && selfHostedLosslessSongs.isNotEmpty()) {
                        item(key = "sec_self_hosted") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SectionHeader(str.selfHostedMusic)
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(LosslessGold.copy(alpha = 0.18f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "LOSSLESS",
                                            color = LosslessGold,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }
                                IconButton(onClick = onShuffleSelfHosted, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = SpotifyGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(selfHostedLosslessSongs) { idx, song ->
                                    SongSquareCard(
                                        song = song,
                                        coverUrl = client.getCoverArtUrl(song.coverArtId, 400),
                                        isPlayingThis = song.id == currentSongId,
                                        showQualityTag = true,
                                        onClick = { onPlaySong(selfHostedLosslessSongs, idx) }
                                    )
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.ARTISTS -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.ARTISTS || selectedFilter == HomeFilter.FAVORITES) && displayArtists.isNotEmpty()) {
                        item(key = "sec_artists") {
                            SectionHeader(if (starredData.artists.isNotEmpty()) str.favoriteArtists else str.featuredArtists)
                            Spacer(Modifier.height(14.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(displayArtists) { artist ->
                                    Column(
                                        modifier = Modifier
                                            .width(118.dp)
                                            .clickable { onOpenArtist(artist) },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CoverArtBox(
                                            url = client.getCoverArtUrl(artist.coverArtId, 300),
                                            contentDescription = artist.name,
                                            modifier = Modifier.size(112.dp).clip(CircleShape),
                                            fallbackIcon = Icons.Rounded.Person,
                                            fallbackGradient = listOf(Color(0xFF2B4C3B), Color(0xFF1A1A1A))
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            artist.name,
                                            color = SpotifyTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(str.artistLabel, color = SpotifyTextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.FAVORITE_SONGS -> {
                    if ((selectedFilter == HomeFilter.ALL || selectedFilter == HomeFilter.FAVORITES) && starredData.songs.isNotEmpty()) {
                        item(key = "sec_fav_pager") {
                            val favPool = remember(starredData.songs) { starredData.songs.take(20) }
                            val favColumns = remember(favPool) { favPool.chunked(4) }
                            val colWidth = if (isWideHome) {
                                360.dp
                            } else {
                                (homeCfg.screenWidthDp.dp - 56.dp).coerceAtLeast(270.dp)
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SectionHeader(str.favoriteSongs)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                                            .clickable { onOpenLikedSongs() }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            str.seeAll,
                                            color = SpotifyTextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    itemsIndexed(favColumns, key = { colIdx, _ -> "fav_col_$colIdx" }) { colIdx, colSongs ->
                                        Column(
                                            modifier = Modifier.width(colWidth),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            colSongs.forEachIndexed { rowIdx, song ->
                                                val globalIdx = colIdx * 4 + rowIdx
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .combinedClickable(
                                                            onClick = { onPlaySong(starredData.songs, globalIdx) },
                                                            onLongClick = if (onSongLongPress != null) {
                                                                {
                                                                    homeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    onSongLongPress(song)
                                                                }
                                                            } else null
                                                        )
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    CoverArtBox(
                                                        url = client.getCoverArtUrl(song.coverArtId, 200),
                                                        contentDescription = song.title,
                                                        modifier = Modifier
                                                            .size(54.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            song.title,
                                                            color = if (song.id == currentSongId) SpotifyGreen else SpotifyTextPrimary,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 15.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        val subLine = if (song.durationSec > 0) {
                                                            "${song.artist} • ${formatTime(song.durationSec * 1000L)}"
                                                        } else {
                                                            song.artist
                                                        }
                                                        Text(
                                                            subLine,
                                                            color = SpotifyTextSecondary,
                                                            fontSize = 13.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { onPlayNext(song) },
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(
                                                            PlayNextQueueIcon,
                                                            contentDescription = "Phát tiếp theo",
                                                            tint = SpotifyTextSecondary,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.YOUR_PLAYLISTS -> {
                    if (selectedFilter == HomeFilter.ALL && playlists.isNotEmpty()) {
                        item(key = "sec_playlists") {
                            SectionHeader(str.yourPlaylists)
                            Spacer(Modifier.height(14.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(playlists) { pl ->
                                    Column(
                                        modifier = Modifier
                                            .width(136.dp)
                                            .clickable { onOpenPlaylist(pl) }
                                    ) {
                                        CoverArtBox(
                                            url = client.getCoverArtUrl(pl.coverArtId, 400),
                                            contentDescription = pl.name,
                                            modifier = Modifier.size(136.dp).clip(RoundedCornerShape(8.dp)),
                                            fallbackIcon = Icons.Rounded.QueueMusic,
                                            fallbackGradient = listOf(Color(0xFF1E3A5F), Color(0xFF151515))
                                        )
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            pl.name,
                                            color = SpotifyTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(str.songsCount(pl.songCount), color = SpotifyTextSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                HomeSectionIds.NEWEST_ALBUMS -> {
                    if (selectedFilter == HomeFilter.ALL && newestAlbums.isNotEmpty()) {
                        item(key = "sec_newest_albums") {
                            SectionHeader(str.newlyAddedAlbums)
                            Spacer(Modifier.height(14.dp))
                            AlbumCarousel(client, newestAlbums, onOpenAlbum)
                        }
                    }
                }

                HomeSectionIds.QUICK_PICKS -> {
                    if (selectedFilter == HomeFilter.ALL && quickPool.isNotEmpty()) {
                        item(key = "sec_quick_picks_pager") {
                            val columns = remember(quickPool) { quickPool.chunked(4) }
                            val colWidth = if (isWideHome) {
                                360.dp
                            } else {
                                (homeCfg.screenWidthDp.dp - 56.dp).coerceAtLeast(270.dp)
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SectionHeader(str.quickPicks)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                                            .clickable { onPlaySong(quickPool, 0) }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            str.playAll,
                                            color = SpotifyTextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    itemsIndexed(columns, key = { colIdx, _ -> "qp_col_$colIdx" }) { _, colSongs ->
                                        Column(
                                            modifier = Modifier.width(colWidth),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            colSongs.forEach { song ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .combinedClickable(
                                                            onClick = { onPlayWithRadio(song) },
                                                            onLongClick = if (onSongLongPress != null) {
                                                                {
                                                                    homeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    onSongLongPress(song)
                                                                }
                                                            } else null
                                                        )
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    CoverArtBox(
                                                        url = client.getCoverArtUrl(song.coverArtId, 200),
                                                        contentDescription = song.title,
                                                        modifier = Modifier
                                                            .size(54.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            song.title,
                                                            color = if (song.id == currentSongId) SpotifyGreen else SpotifyTextPrimary,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 15.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        val subLine = if (song.durationSec > 0) {
                                                            "${song.artist} • ${formatTime(song.durationSec * 1000L)}"
                                                        } else {
                                                            song.artist
                                                        }
                                                        Text(
                                                            subLine,
                                                            color = SpotifyTextSecondary,
                                                            fontSize = 13.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { onPlayNext(song) },
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(
                                                            PlayNextQueueIcon,
                                                            contentDescription = "Phát tiếp theo",
                                                            tint = SpotifyTextSecondary,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongSquareCard(
    song: Song,
    coverUrl: String?,
    isPlayingThis: Boolean,
    showQualityTag: Boolean,
    onClick: () -> Unit
) {
    val onLongPress = LocalOnSongLongPress.current
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongPress != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress(song)
                    }
                } else null
            )
    ) {
        Box(modifier = Modifier.size(136.dp).clip(RoundedCornerShape(8.dp))) {
            CoverArtBox(
                url = coverUrl,
                contentDescription = song.title,
                modifier = Modifier.fillMaxSize()
            )
            if (showQualityTag) {
                val badge = song.normalizedFormat.ifBlank { if (song.isLossless) "LOSSLESS" else "HDD" }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        badge,
                        color = if (song.isLossless) LosslessGold else SpotifyTextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            song.title,
            color = if (isPlayingThis) SpotifyGreen else SpotifyTextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            song.artist,
            color = SpotifyTextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SpotifyGreen)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            color = SpotifyTextPrimary,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AlbumCarousel(
    client: SubsonicClient,
    albums: List<AlbumItem>,
    onOpenAlbum: (AlbumItem) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(albums) { al ->
            Column(
                modifier = Modifier
                    .width(136.dp)
                    .clickable { onOpenAlbum(al) }
            ) {
                CoverArtBox(
                    url = client.getCoverArtUrl(al.coverArtId, 400),
                    contentDescription = al.name,
                    modifier = Modifier.size(136.dp).clip(RoundedCornerShape(8.dp)),
                    fallbackIcon = Icons.Rounded.Album
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    al.name,
                    color = SpotifyTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    al.artist,
                    color = SpotifyTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SearchTab(
    client: SubsonicClient,
    prefs: PrefsStore,
    currentSongId: String?,
    language: String,
    onShowToast: (String, Boolean) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit
) {
    val str = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var searchByLyrics by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var matchedLyricTitles by remember { mutableStateOf<List<String>>(emptyList()) }
    var history by remember(client.config.username) { mutableStateOf(prefs.loadSearchHistory()) }
    var searching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun doSearch(term: String = query, lyricsMode: Boolean = searchByLyrics) {
        val q = term.trim()
        if (q.isEmpty()) return
        query = q
        hasSearched = true
        prefs.addSearchHistory(q)
        history = prefs.loadSearchHistory()
        scope.launch {
            searching = true
            if (lyricsMode) {
                val res = client.searchByLyrics(q)
                matchedLyricTitles = res.matchedTitles
                results = res.songs
            } else {
                matchedLyricTitles = emptyList()
                results = client.searchOnline(q)
            }
            searching = false
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                doSearch(spoken, searchByLyrics)
            }
        }
    }

    fun launchVoiceSearch() {
        val localeTag = if (language == "en") "en-US" else "vi-VN"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (searchByLyrics) str.voiceSearchPromptLyrics else str.voiceSearchPromptSong
            )
        }
        val launched = runCatching { voiceLauncher.launch(intent) }
        if (launched.isFailure) {
            onShowToast(str.voiceNotSupported, false)
        }
    }

    val glassMode = isLiquidGlass
    val searchCfg = LocalConfiguration.current
    val isWideSearch = searchCfg.screenWidthDp > searchCfg.screenHeightDp

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
        Text(str.searchTitle, style = MaterialTheme.typography.headlineMedium, color = SpotifyTextPrimary)
        Spacer(Modifier.height(10.dp))

        // Search Mode Switcher: Songs & Artists vs By Lyrics
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val modes = listOf(
                false to (Icons.Rounded.MusicNote to str.searchModeSong),
                true to (Icons.Rounded.Lyrics to str.searchModeLyrics)
            )
            modes.forEach { (isLyricsMode, pair) ->
                val (icon, label) = pair
                val selected = searchByLyrics == isLyricsMode
                val pillMod = if (glassMode) {
                    if (selected) {
                        Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                            .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
                    } else {
                        Modifier.liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            tintColor = Color(0xFF141B23),
                            baseAlpha = 0.58f,
                            borderWidth = 0.9.dp
                        )
                    }
                } else {
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) SpotifyGreen else SpotifySurfaceLight)
                }
                Row(
                    modifier = pillMod
                        .clickable {
                            if (searchByLyrics != isLyricsMode) {
                                searchByLyrics = isLyricsMode
                                if (query.isNotBlank()) {
                                    doSearch(query, isLyricsMode)
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (selected) Color.Black else SpotifyTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        label,
                        color = if (selected) Color.Black else SpotifyTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val fieldBoxMod = if (glassMode) {
            Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tintColor = Color(0xFF101720),
                    tintWeight = 0.12f,
                    accentGlow = SpotifyGreen,
                    baseAlpha = 0.68f,
                    borderWidth = 1.0.dp
                )
        } else {
            Modifier.fillMaxWidth()
        }
        Box(modifier = fieldBoxMod) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(if (searchByLyrics) str.searchLyricsPlaceholder else str.searchPlaceholder)
                },
                leadingIcon = {
                    Icon(
                        if (searchByLyrics) Icons.Rounded.Lyrics else Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (glassMode) SpotifyGreen else SpotifyTextSecondary
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Xóa")
                            }
                        }
                        IconButton(onClick = { launchVoiceSearch() }) {
                            Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Voice Search",
                                tint = SpotifyGreen
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(if (glassMode) 18.dp else 12.dp),
                colors = if (glassMode) {
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedTextColor = SpotifyTextPrimary,
                        unfocusedTextColor = SpotifyTextPrimary
                    )
                } else {
                    OutlinedTextFieldDefaults.colors()
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (history.isNotEmpty()) {
                Text(str.recentSearches, color = SpotifyTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Spacer(Modifier.width(1.dp))
            }
            if (glassMode) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                        .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
                        .clickable { doSearch() }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Text(str.searchNow, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            } else {
                Button(
                    onClick = { doSearch() },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                ) {
                    Text(str.searchNow, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (history.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history) { item ->
                    val histMod = if (glassMode) {
                        Modifier.liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            tintColor = Color(0xFF141B23),
                            baseAlpha = 0.56f,
                            borderWidth = 0.85.dp
                        )
                    } else {
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(SpotifySurfaceLight)
                    }
                    Row(
                        modifier = histMod
                            .clickable { doSearch(item) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = SpotifyTextSecondary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(item, color = SpotifyTextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!searching && searchByLyrics && matchedLyricTitles.isNotEmpty()) {
            Text(
                str.matchedLyricsLabel,
                color = SpotifyGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(matchedLyricTitles) { titleHint ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(SpotifyGreen.copy(alpha = 0.18f))
                            .border(1.dp, SpotifyGreen.copy(alpha = 0.50f), RoundedCornerShape(18.dp))
                            .clickable {
                                searchByLyrics = false
                                doSearch(titleHint, lyricsMode = false)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            titleHint,
                            color = SpotifyTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (searching) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SpotifyGreen)
            }
        } else if (hasSearched && results.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(str.noSearchResults, color = SpotifyTextSecondary, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(if (glassMode) 8.dp else 6.dp),
                contentPadding = PaddingValues(bottom = when { glassMode && !isWideSearch -> 176.dp; glassMode && isWideSearch -> 104.dp; else -> 16.dp })
            ) {
                itemsIndexed(results) { idx, song ->
                    SongRowItem(
                        song = song,
                        coverUrl = client.getCoverArtUrl(song.coverArtId, 200),
                        isPlayingThis = song.id == currentSongId,
                        onClick = { onPlaySong(results, idx) },
                        onPlayNext = { onPlayNext(song) }
                    )
                }
            }
        }
    }
}

private fun normalizeVnSearch(raw: String): String {
    val clean = raw.lowercase().replace('đ', 'd').trim()
    var hasNonAscii = false
    for (i in 0 until clean.length) {
        if (clean[i].code > 127) {
            hasNonAscii = true
            break
        }
    }
    if (!hasNonAscii) return clean
    val nfd = java.text.Normalizer.normalize(clean, java.text.Normalizer.Form.NFD)
    return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
}

private fun alphabetBucketFor(name: String): String {
    val norm = normalizeVnSearch(name)
    val ch = norm.firstOrNull { it.isLetterOrDigit() } ?: return "#"
    return if (ch.isLetter()) ch.uppercaseChar().toString() else "#"
}

private data class HddSearchResults(
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val songs: List<Song> = emptyList()
)

@Composable
private fun LibraryTab(
    client: SubsonicClient,
    prefs: PrefsStore,
    playlists: List<PlaylistItem>,
    starredData: StarredData,
    downloadedSongs: List<Song> = emptyList(),
    onRemoveDownloaded: (String) -> Unit = {},
    allArtists: List<ArtistItem>,
    newestAlbums: List<AlbumItem>,
    currentSongId: String?,
    onOpenPlaylist: (PlaylistItem) -> Unit,
    onDeletePlaylist: (PlaylistItem) -> Unit,
    onOpenAlbum: (AlbumItem) -> Unit,
    onOpenArtist: (ArtistItem) -> Unit,
    onToggleStarArtist: (ArtistItem) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlaySingleWithRadio: (Song) -> Unit,
    onPlayNext: (Song) -> Unit
) {
    val str = LocalStrings.current
    val libScope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(LibraryFilter.PLAYLISTS) }
    var pendingDeletePlaylist by remember { mutableStateOf<PlaylistItem?>(null) }
    val hddOwnerKey = remember(client.config.url, client.config.username) {
        "${client.config.url.trim().trimEnd('/')}|${client.config.username.trim().lowercase()}"
    }
    var hddLibrary by remember(hddOwnerKey) { mutableStateOf<HddLibraryData?>(null) }
    var loadingHdd by remember { mutableStateOf(false) }
    var hddQuery by remember { mutableStateOf("") }
    var hddSelectedLetter by remember { mutableStateOf<String?>(null) }
    var hddSearchResults by remember { mutableStateOf(HddSearchResults()) }
    var searchingHddServer by remember { mutableStateOf(false) }
    val (hddLetterGroups, hddAvailableLetters) = remember(hddLibrary) {
        val albums = hddLibrary?.albums.orEmpty()
        val groups = albums.groupBy { alphabetBucketFor(it.name) }
        val letters = groups.keys.sortedWith(
            compareBy<String> { if (it == "#") 1 else 0 }.thenBy { it }
        )
        groups to letters
    }

    LaunchedEffect(filter, hddOwnerKey) {
        if (filter == LibraryFilter.HDD_LOSSLESS && hddLibrary == null && !loadingHdd) {
            loadingHdd = true
            val diskCached = withContext(Dispatchers.IO) {
                prefs.loadHddCache(hddOwnerKey)
            }
            if (diskCached != null) {
                val (savedAt, cachedData) = diskCached
                hddLibrary = cachedData
                val isStale = (System.currentTimeMillis() - savedAt) > 6 * 60 * 60 * 1000L
                if (isStale) {
                    val fresh = client.getHddLibrary(forceRefresh = true)
                    if (fresh.albums.isNotEmpty() || fresh.songs.isNotEmpty()) {
                        hddLibrary = fresh
                        withContext(Dispatchers.IO) {
                            prefs.saveHddCache(hddOwnerKey, fresh)
                        }
                    }
                }
            } else {
                val fresh = client.getHddLibrary(forceRefresh = false)
                hddLibrary = fresh
                if (fresh.albums.isNotEmpty() || fresh.songs.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        prefs.saveHddCache(hddOwnerKey, fresh)
                    }
                }
            }
            loadingHdd = false
        }
    }

    LaunchedEffect(hddLibrary, hddQuery) {
        val data = hddLibrary
        val qRaw = hddQuery.trim()
        val qNorm = normalizeVnSearch(qRaw)
        if (qNorm.isBlank()) {
            hddSearchResults = HddSearchResults()
            searchingHddServer = false
            return@LaunchedEffect
        }
        delay(120)
        val localRes = if (data != null) {
            withContext(Dispatchers.Default) {
                val stripPunct = Regex("[-'’._,()\\[\\]]+")
                val qClean = qNorm.replace(stripPunct, " ").trim()
                val qCompact = qNorm.replace(stripPunct, "").replace(Regex("\\s+"), "")
                val qTokens = qClean.split(Regex("\\s+")).filter { it.isNotBlank() }
                val qTokensNoHyphen = qNorm.split(Regex("\\s+"))
                    .map { it.replace(stripPunct, "") }
                    .filter { it.isNotBlank() }

                fun matchesAll(vararg fields: String): Boolean {
                    val hayNorm = normalizeVnSearch(fields.joinToString(" "))
                    val hayNoPunct = hayNorm.replace(stripPunct, "")
                    val haySpaced = hayNorm.replace(stripPunct, " ")
                    if (qTokensNoHyphen.isNotEmpty() && qTokensNoHyphen.all { hayNoPunct.contains(it) }) return true
                    if (qTokens.isNotEmpty() && qTokens.all { haySpaced.contains(it) }) return true
                    return qCompact.length >= 3 && hayNoPunct.replace(Regex("\\s+"), "").contains(qCompact)
                }
                fun scoreField(field: String, weight: Int): Int {
                    val norm = normalizeVnSearch(field).replace(stripPunct, " ").trim()
                    if (norm.isBlank()) return 0
                    return when {
                        norm == qClean -> weight * 4
                        norm.startsWith(qClean) -> weight * 3
                        norm.contains(qClean) -> weight * 2
                        qTokens.isNotEmpty() && qTokens.all { norm.contains(it) } -> weight
                        else -> 0
                    }
                }

                val matchedSongs = data.songs
                    .filter { matchesAll(it.title, it.artist, it.album, it.genre, it.path) }
                    .sortedByDescending { s ->
                        scoreField(s.title, 40) + scoreField(s.artist, 35) + scoreField(s.album, 20) +
                            scoreField(s.genre, 12) + scoreField(s.path, 8)
                    }

                // Albums match directly by name/artist OR if they contain matched songs (e.g. searching "nhạc Pháp" by folder/genre)
                val albumIdsFromSongs = matchedSongs.mapNotNull { it.albumId.takeIf { id -> id.isNotBlank() } }.toSet()
                val matchedAlbums = data.albums
                    .filter { matchesAll(it.name, it.artist) || it.id in albumIdsFromSongs }
                    .sortedByDescending { al ->
                        scoreField(al.name, 40) + scoreField(al.artist, 35) + if (al.id in albumIdsFromSongs) 10 else 0
                    }

                val matchedArtists = data.artists
                    .filter { matchesAll(it.name) }
                    .sortedByDescending { ar -> scoreField(ar.name, 40) }

                HddSearchResults(
                    albums = matchedAlbums,
                    artists = matchedArtists,
                    songs = matchedSongs
                )
            }
        } else {
            HddSearchResults()
        }
        hddSearchResults = localRes

        // Hybrid server-side HDD search with STRICT token validation (never dump unrelated server fallback results)
        if (qRaw.length >= 2) {
            searchingHddServer = true
            delay(180)
            val srv = client.searchHddOnServer(qRaw)
            val stripPunctSrv = Regex("[-'’._,()\\[\\]]+")
            val qTokensSrv = qNorm.replace(stripPunctSrv, " ").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            fun srvMatches(vararg fields: String): Boolean {
                if (qTokensSrv.isEmpty()) return false
                val hay = normalizeVnSearch(fields.joinToString(" ")).replace(stripPunctSrv, " ")
                return qTokensSrv.all { hay.contains(it) }
            }
            val cleanSrvAlbums = srv.albums.filter { srvMatches(it.name, it.artist) }
            val cleanSrvArtists = srv.artists.filter { srvMatches(it.name) }
            val cleanSrvSongs = srv.songs.filter { srvMatches(it.title, it.artist, it.album, it.genre, it.path) }
            val mergedAlbums = (localRes.albums + cleanSrvAlbums).distinctBy { it.id }
            val mergedArtists = (localRes.artists + cleanSrvArtists).distinctBy { it.id }
            val mergedSongs = (localRes.songs + cleanSrvSongs).distinctBy { it.id }
            hddSearchResults = HddSearchResults(
                albums = mergedAlbums,
                artists = mergedArtists,
                songs = mergedSongs
            )
            searchingHddServer = false
        } else {
            searchingHddServer = false
        }
    }

    if (pendingDeletePlaylist != null) {
        val targetPl = pendingDeletePlaylist!!
        AlertDialog(
            onDismissRequest = { pendingDeletePlaylist = null },
            containerColor = SpotifySurface,
            titleContentColor = SpotifyTextPrimary,
            textContentColor = SpotifyTextPrimary,
            title = { Text(str.deletePlaylistTitle, style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    str.deletePlaylistBody(targetPl.name),
                    color = SpotifyTextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlaylist(targetPl)
                        pendingDeletePlaylist = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(str.deleteLabel, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlaylist = null }) {
                    Text(str.cancelLabel, color = SpotifyTextSecondary)
                }
            }
        )
    }

    val glassMode = isLiquidGlass
    val libCfg = LocalConfiguration.current
    val isWideLib = libCfg.screenWidthDp > libCfg.screenHeightDp

    val cardMod: @Composable () -> Modifier = {
        if (glassMode) {
            Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    tintColor = Color(0xFF121821),
                    tintWeight = 0.08f,
                    accentGlow = SpotifyGreen,
                    baseAlpha = 0.62f,
                    borderWidth = 0.95.dp
                )
        } else {
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(SpotifySurface)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = when { glassMode && !isWideLib -> 176.dp; glassMode && isWideLib -> 104.dp; else -> 20.dp }
        ),
        verticalArrangement = Arrangement.spacedBy(if (glassMode) 10.dp else 12.dp)
    ) {
        item {
            Text(str.libraryTitle, style = MaterialTheme.typography.headlineMedium, color = SpotifyTextPrimary)
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryFilter.entries) { f ->
                    val selected = filter == f
                    val m3Mode = isMaterialYou
                    val pal = LocalKhoaFyPalette.current
                    val chipMod = when {
                        glassMode && selected -> Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                            .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
                        glassMode -> Modifier.liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            tintColor = Color(0xFF151B22),
                            baseAlpha = 0.58f,
                            borderWidth = 0.9.dp
                        )
                        m3Mode && selected -> Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.primaryContainer)
                            .border(1.dp, SpotifyGreen.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        m3Mode -> Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Transparent)
                            .border(1.dp, pal.outline, RoundedCornerShape(10.dp))
                        else -> Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) SpotifyGreen else SpotifySurfaceLight)
                    }
                    Box(
                        modifier = chipMod
                            .clickable { filter = f }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            libraryFilterLabel(f),
                            color = when {
                                selected && m3Mode -> pal.onPrimaryContainer
                                selected -> Color.Black
                                else -> SpotifyTextPrimary
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        when (filter) {
            LibraryFilter.PLAYLISTS -> {
                item {
                    Row(
                        modifier = cardMod()
                            .clickable { onOpenLikedSongs() }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val m3Liked = isMaterialYou
                        val palLiked = LocalKhoaFyPalette.current
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(if (m3Liked) 14.dp else 10.dp))
                                .background(
                                    if (m3Liked) {
                                        Brush.linearGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.White, 0.22f)))
                                    } else {
                                        Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = if (m3Liked) palLiked.bg else Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bài hát đã thích", color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text("Danh sách yêu thích • ${starredData.songs.size} bài hát", color = SpotifyTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
                items(playlists, key = { it.id }) { pl ->
                    Row(
                        modifier = cardMod()
                            .combinedClickable(
                                onClick = { onOpenPlaylist(pl) },
                                onLongClick = { pendingDeletePlaylist = pl }
                            )
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArtBox(
                            url = client.getCoverArtUrl(pl.coverArtId, 200),
                            contentDescription = pl.name,
                            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                            fallbackIcon = Icons.Rounded.QueueMusic,
                            fallbackGradient = listOf(Color(0xFF1E3A5F), Color(0xFF151515))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text("Playlist • ${pl.songCount} bài hát", color = SpotifyTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
            LibraryFilter.HDD_LOSSLESS -> {
                item(key = "hdd_search_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hddQuery,
                            onValueChange = { hddQuery = it },
                            placeholder = {
                                Text(
                                    str.hddSearchHint,
                                    color = SpotifyTextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = SpotifyGreen)
                            },
                            trailingIcon = {
                                if (hddQuery.isNotEmpty()) {
                                    IconButton(onClick = { hddQuery = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = SpotifyTextSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SpotifyGreen,
                                unfocusedBorderColor = SpotifySurfaceLight,
                                focusedContainerColor = SpotifySurface,
                                unfocusedContainerColor = SpotifySurface,
                                focusedTextColor = SpotifyTextPrimary,
                                unfocusedTextColor = SpotifyTextPrimary,
                                cursorColor = SpotifyGreen
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (!loadingHdd) {
                                    libScope.launch {
                                        loadingHdd = true
                                        val fresh = client.getHddLibrary(forceRefresh = true)
                                        hddLibrary = fresh
                                        if (fresh.albums.isNotEmpty() || fresh.songs.isNotEmpty()) {
                                            withContext(Dispatchers.IO) {
                                                prefs.saveHddCache(hddOwnerKey, fresh)
                                            }
                                        }
                                        loadingHdd = false
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SpotifySurface)
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh HDD",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                val hddData = hddLibrary
                if (loadingHdd && hddData == null) {
                    item(key = "hdd_loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = SpotifyGreen,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(str.hddLoadingMsg, color = SpotifyTextSecondary, fontSize = 14.sp)
                        }
                    }
                } else if (hddData == null || (hddData.albums.isEmpty() && hddData.songs.isEmpty())) {
                    item(key = "hdd_empty") {
                        Text(
                            str.hddEmptyMsg,
                            color = SpotifyTextSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                } else {
                    val qNorm = normalizeVnSearch(hddQuery)
                    if (qNorm.isBlank()) {
                        // Browse ALL HDD Albums alphabetically A -> Z (pre-memoized in @Composable scope)
                        val letterGroups = hddLetterGroups
                        val availableLetters = hddAvailableLetters

                        item(key = "hdd_stats_and_az") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "HDD Lossless • ${hddData.albums.size} album • ${str.songsCount(hddData.songs.size)}",
                                        color = LosslessGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (loadingHdd) {
                                        CircularProgressIndicator(
                                            color = SpotifyGreen,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (availableLetters.size > 1) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item(key = "az_all") {
                                            val sel = hddSelectedLetter == null
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) SpotifyGreen else SpotifySurfaceLight)
                                                    .clickable { hddSelectedLetter = null }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    str.hddAllLetters,
                                                    color = if (sel) Color.Black else SpotifyTextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                        items(availableLetters, key = { "az_$it" }) { letter ->
                                            val sel = hddSelectedLetter == letter
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) SpotifyGreen else SpotifySurfaceLight)
                                                    .clickable { hddSelectedLetter = if (sel) null else letter }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    letter,
                                                    color = if (sel) Color.Black else SpotifyTextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val lettersToRender = if (hddSelectedLetter != null) {
                            listOfNotNull(hddSelectedLetter?.takeIf { it in letterGroups })
                        } else {
                            availableLetters
                        }

                        lettersToRender.forEach { letter ->
                            val groupAlbums = letterGroups[letter].orEmpty()
                            if (groupAlbums.isNotEmpty()) {
                                item(key = "hdd_hdr_$letter") {
                                    Text(
                                        "$letter (${groupAlbums.size})",
                                        color = SpotifyGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                                    )
                                }
                                items(groupAlbums, key = { "hdd_al_${it.id}" }) { al ->
                                    Row(
                                        modifier = cardMod()
                                            .clickable { onOpenAlbum(al) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CoverArtBox(
                                            url = client.getCoverArtUrl(al.coverArtId, 200),
                                            contentDescription = al.name,
                                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
                                            fallbackIcon = Icons.Rounded.Album,
                                            fallbackQuery = "${al.artist}|||${al.name}"
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                al.name,
                                                color = SpotifyTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            val subText = if (al.songCount > 0) {
                                                "${al.artist} • ${str.songsCount(al.songCount)}"
                                            } else {
                                                al.artist
                                            }
                                            Text(
                                                subText,
                                                color = SpotifyTextSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF0F8B6D).copy(alpha = 0.24f))
                                                .border(0.8.dp, Color(0xFF1ABC9C).copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                "HDD",
                                                color = Color(0xFF48E5C2),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val matchedAlbums = hddSearchResults.albums
                        val matchedArtists = hddSearchResults.artists
                        val matchedSongs = hddSearchResults.songs

                        if (matchedAlbums.isEmpty() && matchedArtists.isEmpty() && matchedSongs.isEmpty()) {
                            item(key = "hdd_no_match") {
                                if (searchingHddServer) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 20.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            color = SpotifyGreen,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(str.hddLoadingMsg, color = SpotifyTextSecondary, fontSize = 14.sp)
                                    }
                                } else {
                                    Text(
                                        str.hddNoSearchMatch,
                                        color = SpotifyTextSecondary,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(vertical = 16.dp)
                                    )
                                }
                            }
                        } else {
                            if (matchedAlbums.isNotEmpty()) {
                                item(key = "hdd_res_al_hdr") {
                                    Text(
                                        "${str.libAlbums} HDD (${matchedAlbums.size})",
                                        color = SpotifyGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(matchedAlbums.take(40), key = { "hdd_sal_${it.id}" }) { al ->
                                    Row(
                                        modifier = cardMod()
                                            .clickable { onOpenAlbum(al) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CoverArtBox(
                                            url = client.getCoverArtUrl(al.coverArtId, 200),
                                            contentDescription = al.name,
                                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)),
                                            fallbackIcon = Icons.Rounded.Album,
                                            fallbackQuery = "${al.artist}|||${al.name}"
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(al.name, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(al.artist, color = SpotifyTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            if (matchedArtists.isNotEmpty()) {
                                item(key = "hdd_res_ar_hdr") {
                                    Text(
                                        "${str.libArtists} HDD (${matchedArtists.size})",
                                        color = SpotifyGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                                items(matchedArtists.take(25), key = { "hdd_sar_${it.id}" }) { ar ->
                                    Row(
                                        modifier = cardMod()
                                            .clickable { onOpenArtist(ar) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CoverArtBox(
                                            url = client.getCoverArtUrl(ar.coverArtId, 200),
                                            contentDescription = ar.name,
                                            modifier = Modifier.size(48.dp).clip(CircleShape),
                                            fallbackIcon = Icons.Rounded.Person
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ar.name, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (ar.albumCount > 0) {
                                                Text("${ar.albumCount} album", color = SpotifyTextSecondary, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            if (matchedSongs.isNotEmpty()) {
                                val songsSlice = matchedSongs.take(80)
                                item(key = "hdd_res_sg_hdr") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Bài hát HDD (${matchedSongs.size})",
                                            color = SpotifyGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        TextButton(onClick = { onPlaySong(songsSlice, 0) }) {
                                            Text(str.playAll, color = SpotifyGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                                itemsIndexed(songsSlice, key = { _, s -> "hdd_ssg_${s.id}" }) { _, song ->
                                    SongRowItem(
                                        song = song,
                                        coverUrl = client.getCoverArtUrl(song.coverArtId, 200),
                                        isPlayingThis = song.id == currentSongId,
                                        onClick = { onPlaySingleWithRadio(song) },
                                        onPlayNext = { onPlayNext(song) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            LibraryFilter.LIKED -> {
                if (starredData.songs.isEmpty()) {
                    item {
                        Text(
                            str.noLikedSongsYet,
                            color = SpotifyTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    itemsIndexed(starredData.songs) { idx, song ->
                        SongRowItem(
                            song = song,
                            coverUrl = client.getCoverArtUrl(song.coverArtId, 200),
                            isPlayingThis = song.id == currentSongId,
                            onClick = { onPlaySong(starredData.songs, idx) },
                            onPlayNext = { onPlayNext(song) }
                        )
                    }
                }
            }
            LibraryFilter.DOWNLOADED -> {
                if (downloadedSongs.isEmpty()) {
                    item {
                        Text(
                            str.noDownloadedSongsYet,
                            color = SpotifyTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${str.libDownloaded} • ${str.songsCount(downloadedSongs.size)}",
                                color = SpotifyTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = { onPlaySong(downloadedSongs, 0) }) {
                                Text(str.playAll, color = SpotifyGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                    itemsIndexed(downloadedSongs, key = { _, s -> "dl_${s.id}" }) { idx, song ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SongRowItem(
                                    song = song,
                                    coverUrl = client.getCoverArtUrl(song.coverArtId, 200),
                                    isPlayingThis = song.id == currentSongId,
                                    onClick = { onPlaySong(downloadedSongs, idx) },
                                    onPlayNext = { onPlayNext(song) }
                                )
                            }
                            IconButton(
                                onClick = { onRemoveDownloaded(song.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = str.deleteLabel,
                                    tint = SpotifyTextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
            LibraryFilter.ARTISTS -> {
                val starredIds = starredData.artists.map { it.id }.toSet()
                val starredNames = starredData.artists.map { it.name.lowercase() }.toSet()
                // Show favorited artists first, followed by other library artists so user can heart/unheart any artist easily
                val artistsToShow = LinkedHashMap<String, ArtistItem>().apply {
                    starredData.artists.forEach { put(it.id, it) }
                    allArtists.forEach { if (it.id !in this) put(it.id, it) }
                }.values.toList()
                items(artistsToShow, key = { it.id }) { ar ->
                    val isFav = ar.id in starredIds || ar.name.lowercase() in starredNames
                    Row(
                        modifier = cardMod()
                            .clickable { onOpenArtist(ar) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArtBox(
                            url = client.getCoverArtUrl(ar.coverArtId, 200),
                            contentDescription = ar.name,
                            modifier = Modifier.size(56.dp).clip(CircleShape),
                            fallbackIcon = Icons.Rounded.Person
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ar.name, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Nghệ sĩ • ${ar.albumCount} album", color = SpotifyTextSecondary, fontSize = 13.sp)
                        }
                        IconButton(onClick = { onToggleStarArtist(ar) }) {
                            Icon(
                                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Yêu thích nghệ sĩ",
                                tint = if (isFav) SpotifyGreen else SpotifyTextSecondary
                            )
                        }
                    }
                }
            }
            LibraryFilter.ALBUMS -> {
                val albumsToShow = if (starredData.albums.isNotEmpty()) starredData.albums else newestAlbums
                items(albumsToShow) { al ->
                    Row(
                        modifier = cardMod()
                            .clickable { onOpenAlbum(al) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArtBox(
                            url = client.getCoverArtUrl(al.coverArtId, 200),
                            contentDescription = al.name,
                            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                            fallbackIcon = Icons.Rounded.Album
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(al.name, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(al.artist, color = SpotifyTextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongListDetailScreen(
    title: String,
    subtitle: String?,
    coverUrl: String? = null,
    isArtist: Boolean = false,
    isArtistStarred: Boolean = false,
    onToggleStarArtist: (() -> Unit)? = null,
    songs: List<Song>,
    isLoading: Boolean,
    client: SubsonicClient,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlaySong: (Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    duplicateCount: Int = 0,
    onLongPressSongAt: ((Int, Song) -> Unit)? = null,
    onRemoveDuplicates: (() -> Unit)? = null,
    onDownloadAll: (() -> Unit)? = null
) {
    val str = LocalStrings.current
    val glassMode = isLiquidGlass
    val detCfg = LocalConfiguration.current
    val isWideDet = detCfg.screenWidthDp > detCfg.screenHeightDp

    val rootBg = if (glassMode) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lerp(Color(0xFF070A0D), SpotifyGreen, 0.24f),
                0.28f to Color(0xFF080B0F),
                1.0f to Color(0xFF05070A)
            )
        )
    } else {
        Brush.verticalGradient(listOf(SpotifyBg, SpotifyBg))
    }

    Column(modifier = Modifier.fillMaxSize().background(rootBg)) {
        if (!isArtist) {
            if (glassMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassSurface(shape = CircleShape, tintColor = Color(0xFF10161E), baseAlpha = 0.60f, borderWidth = 0.9.dp)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = SpotifyTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            color = SpotifyTextPrimary
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(subtitle, color = SpotifyTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (songs.isNotEmpty()) {
                        if (onDownloadAll != null) {
                            IconButton(
                                onClick = onDownloadAll,
                                modifier = Modifier
                                    .size(38.dp)
                                    .liquidGlassSurface(shape = CircleShape, tintColor = Color(0xFF10161E), baseAlpha = 0.60f, borderWidth = 0.9.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = str.downloadAllBtn, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                                .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
                                .clickable { onPlaySong(0) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(str.playAll, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            } else if (isMaterialYou) {
                val pal = LocalKhoaFyPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    lerp(pal.bg, SpotifyGreen, 0.34f),
                                    pal.bg
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(pal.surface.copy(alpha = 0.72f))
                            ) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = SpotifyTextPrimary)
                            }
                            if (coverUrl != null && !isWideDet) {
                                CoverArtBox(
                                    url = coverUrl,
                                    contentDescription = title,
                                    modifier = Modifier
                                        .size(128.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                Spacer(Modifier.size(40.dp))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    title,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SpotifyTextPrimary
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(subtitle, color = SpotifyTextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (songs.isNotEmpty()) {
                                if (onDownloadAll != null) {
                                    Spacer(Modifier.width(8.dp))
                                    IconButton(
                                        onClick = onDownloadAll,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(pal.surfaceLight)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = str.downloadAllBtn, tint = SpotifyGreen, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(SpotifyGreen)
                                        .clickable { onPlaySong(0) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = str.playAll,
                                        tint = pal.bg,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            if (!subtitle.isNullOrBlank()) {
                                Text(subtitle, color = SpotifyTextSecondary, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (songs.isNotEmpty()) {
                            if (onDownloadAll != null) {
                                IconButton(onClick = onDownloadAll) {
                                    Icon(Icons.Rounded.Download, contentDescription = str.downloadAllBtn, tint = SpotifyGreen)
                                }
                            }
                            TextButton(onClick = { onPlaySong(0) }) {
                                Text(str.playAll, color = SpotifyGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SpotifyBg,
                        titleContentColor = SpotifyTextPrimary,
                        navigationIconContentColor = SpotifyTextPrimary
                    )
                )
            }
        }
        if (isLoading && !isArtist) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SpotifyGreen)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = when { glassMode && !isWideDet -> 176.dp; glassMode && isWideDet -> 104.dp; else -> 18.dp }),
                verticalArrangement = Arrangement.spacedBy(if (glassMode) 8.dp else 6.dp)
            ) {
                if (isArtist) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                        ) {
                            CoverArtBox(
                                url = coverUrl,
                                contentDescription = title,
                                modifier = Modifier.fillMaxSize(),
                                fallbackIcon = Icons.Rounded.Person,
                                fallbackGradient = listOf(Color(0xFF2B4C3B), SpotifyBg)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.35f),
                                                Color.Black.copy(alpha = 0.25f),
                                                if (glassMode) Color(0xFF070A0D) else SpotifyBg
                                            )
                                        )
                                    )
                            )
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                                    .then(
                                        if (glassMode) {
                                            Modifier.liquidGlassSurface(shape = CircleShape, tintColor = Color(0xFF10161E), baseAlpha = 0.56f, borderWidth = 0.9.dp)
                                        } else {
                                            Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                                        }
                                    )
                            ) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        title,
                                        color = SpotifyTextPrimary,
                                        style = MaterialTheme.typography.headlineLarge,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${str.artistLabel} • ${str.songsCount(songs.size)}",
                                        color = SpotifyTextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (onToggleStarArtist != null) {
                                        val favBtnMod = if (glassMode) {
                                            Modifier
                                                .size(46.dp)
                                                .liquidGlassSurface(
                                                    shape = CircleShape,
                                                    tintColor = if (isArtistStarred) Color(0xFF10201C) else Color(0xFF10161E),
                                                    tintWeight = if (isArtistStarred) 0.35f else 0.06f,
                                                    accentGlow = SpotifyGreen,
                                                    baseAlpha = 0.72f,
                                                    borderWidth = 1.dp
                                                )
                                        } else {
                                            Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isArtistStarred) SpotifyGreen.copy(alpha = 0.22f)
                                                    else Color.Black.copy(alpha = 0.45f)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isArtistStarred) SpotifyGreen else Color.White.copy(alpha = 0.30f),
                                                    CircleShape
                                                )
                                        }
                                        IconButton(
                                            onClick = onToggleStarArtist,
                                            modifier = favBtnMod
                                        ) {
                                            Icon(
                                                if (isArtistStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Yêu thích nghệ sĩ",
                                                tint = if (isArtistStarred) SpotifyGreen else Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    if (songs.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(CircleShape)
                                                .background(if (isMaterialYou) SpotifyGreen else SpotifyTextPrimary)
                                                .clickable { onPlaySong(0) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = str.playAll,
                                                tint = Color.Black,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(str.topSongsHeader, style = MaterialTheme.typography.titleLarge, color = SpotifyTextPrimary)
                            if (songs.isNotEmpty()) {
                                if (glassMode) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Brush.verticalGradient(listOf(SpotifyGreen, lerp(SpotifyGreen, Color.Black, 0.16f))))
                                            .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(20.dp))
                                            .clickable { onPlaySong(0) }
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(str.playAll, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                } else {
                                    TextButton(onClick = { onPlaySong(0) }) {
                                        Text(str.playAll, color = SpotifyGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                if (isLoading && songs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = SpotifyGreen)
                        }
                    }
                }
                if (onRemoveDuplicates != null && duplicateCount > 0 && !isLoading) {
                    item(key = "pl_dedup_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF3A2424))
                                .border(1.dp, Color(0xFFFF8A80).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clickable { onRemoveDuplicates() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${str.removeDuplicatesBtn} ($duplicateCount)",
                                color = Color(0xFFFFCDD2),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                itemsIndexed(songs) { idx, song ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SongRowItem(
                            song = song,
                            coverUrl = client.getCoverArtUrl(song.coverArtId, 200),
                            isPlayingThis = song.id == currentSongId,
                            onClick = { onPlaySong(idx) },
                            onPlayNext = { onPlayNext(song) },
                            onLongPressOverride = if (onLongPressSongAt != null) {
                                { onLongPressSongAt(idx, song) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongRowItem(
    song: Song,
    coverUrl: String?,
    isPlayingThis: Boolean,
    onClick: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onLongPressOverride: (() -> Unit)? = null
) {
    val glassMode = isLiquidGlass
    val defaultLongPress = LocalOnSongLongPress.current
    val onLongPress: ((Song) -> Unit)? = if (onLongPressOverride != null) {
        { onLongPressOverride() }
    } else {
        defaultLongPress
    }
    val haptic = LocalHapticFeedback.current
    val rowMod = if (glassMode) {
        Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                tintColor = Color(0xFF111720),
                tintWeight = if (isPlayingThis) 0.24f else 0.04f,
                accentGlow = SpotifyGreen,
                baseAlpha = if (isPlayingThis) 0.78f else 0.56f,
                borderWidth = if (isPlayingThis) 1.2.dp else 0.85.dp
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongPress != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress(song)
                    }
                } else null
            )
            .padding(vertical = 8.dp, horizontal = 10.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongPress != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress(song)
                    }
                } else null
            )
            .padding(vertical = 6.dp, horizontal = 6.dp)
    }
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtBox(
            url = coverUrl,
            contentDescription = song.title,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)),
            fallbackQuery = "${song.artist}|||${song.title}"
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (isPlayingThis) SpotifyGreen else SpotifyTextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (song.isLossless) {
                    Text(
                        song.normalizedFormat.ifBlank { "FLAC" },
                        color = LosslessGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(LosslessGold.copy(alpha = 0.16f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Text(
                    song.artist,
                    color = SpotifyTextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (song.durationSec > 0) {
            Text(
                formatTime(song.durationSec * 1000L),
                color = SpotifyTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
        if (onPlayNext != null) {
            IconButton(onClick = onPlayNext, modifier = Modifier.size(34.dp)) {
                Icon(
                    PlayNextQueueIcon,
                    contentDescription = "Phát tiếp theo",
                    tint = SpotifyTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    client: SubsonicClient,
    state: PlaybackUiState,
    onClick: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val song = state.currentSong ?: return
    val coverUrl = remember(song.coverArtId) { client.getCoverArtUrl(song.coverArtId, 300) }
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val glassMode = isLiquidGlass
    val m3Mode = isMaterialYou
    val pal = LocalKhoaFyPalette.current
    var swipeOffsetX by remember { mutableStateOf(0f) }
    val miniModifier = when {
        glassMode -> Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(28.dp),
                tintColor = Color(0xFF101822),
                tintWeight = 0.20f,
                accentGlow = SpotifyGreen,
                baseAlpha = 0.64f,
                borderWidth = 1.2.dp
            )
            .clickable(onClick = onClick)
        m3Mode -> Modifier
            .fillMaxWidth()
            .background(pal.surface)
            .clickable(onClick = onClick)
        else -> Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF282828))
            .clickable(onClick = onClick)
    }

    Column(
        modifier = miniModifier
            .graphicsLayer { translationX = swipeOffsetX * 0.35f }
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (swipeOffsetX < -90f) {
                            onNext()
                        } else if (swipeOffsetX > 90f) {
                            onPrevious()
                        }
                        swipeOffsetX = 0f
                    },
                    onDragCancel = { swipeOffsetX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(-180f, 180f)
                    }
                )
            }
    ) {
        if (m3Mode) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = SpotifyGreen,
                trackColor = pal.surfaceLight
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (glassMode || m3Mode) 14.dp else 10.dp, vertical = if (glassMode || m3Mode) 10.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArtBox(
                url = coverUrl,
                contentDescription = song.title,
                fallbackQuery = "${song.artist}|||${song.title}",
                modifier = Modifier
                    .size(46.dp)
                    .clip(if (glassMode) CircleShape else RoundedCornerShape(if (m3Mode) 8.dp else 6.dp))
                    .then(
                        if (glassMode) Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        else Modifier
                    )
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = SpotifyTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 34.dp)
                )
                Text(
                    if (state.castDeviceName != null) "Loa: ${state.castDeviceName}" else song.artist,
                    color = if (state.castDeviceName != null) SpotifyGreen else SpotifyTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onPrevious) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Bài trước",
                    tint = SpotifyTextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(onClick = onPlayPause) {
                if (state.isBuffering && !state.isPlaying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = SpotifyGreen,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát/Tạm dừng",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Bài tiếp",
                    tint = SpotifyTextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        if (!m3Mode) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = SpotifyTextPrimary,
                trackColor = Color.White.copy(alpha = 0.15f)
            )
        }
    }
}

@Composable
private fun AudioQualityBadge(song: Song, maxBitRateSetting: Int) {
    val label = song.qualityBadgeLabel(maxBitRateSetting)
    val isLosslessEffective = song.isLossless && maxBitRateSetting == 0
    val accent = if (isLosslessEffective) LosslessGold else Color.White.copy(alpha = 0.85f)
    val bg = if (isLosslessEffective) LosslessGold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.12f)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (isLosslessEffective) Icons.Rounded.HighQuality else Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
private fun LyricsPanel(
    lyrics: List<LyricLine>,
    isLoading: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val activeIdx = remember(lyrics, positionMs) {
        var idx = -1
        for (i in lyrics.indices) {
            val t = lyrics[i].timeMs ?: continue
            if (t <= positionMs) idx = i else break
        }
        idx
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> CircularProgressIndicator(color = SpotifyGreen)
            lyrics.isEmpty() -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = SpotifyTextSecondary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(LocalStrings.current.noLyricsFound, color = SpotifyTextSecondary, fontSize = 14.sp)
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    itemsIndexed(lyrics) { idx, line ->
                        val isCurrent = idx == activeIdx
                        val hasTimestamps = line.timeMs != null
                        Text(
                            text = line.text,
                            color = when {
                                isCurrent -> SpotifyTextPrimary
                                hasTimestamps -> SpotifyTextPrimary.copy(alpha = 0.45f)
                                else -> SpotifyTextPrimary.copy(alpha = 0.88f)
                            },
                            fontSize = if (isCurrent) 20.sp else 16.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = 26.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = hasTimestamps) {
                                    line.timeMs?.let(onSeek)
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongContextSheet(
    song: Song,
    client: SubsonicClient,
    isStarred: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onStartRadio: () -> Unit,
    onAddToQueueEnd: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGoToAlbum: (() -> Unit)?,
    onGoToArtist: (() -> Unit)?,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onDeleteFromHdd: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    val glassMode = isLiquidGlass
    val tileMod: @Composable () -> Modifier = {
        if (glassMode) {
            Modifier
                .liquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    tintColor = Color(0xFF141B24),
                    baseAlpha = 0.68f,
                    borderWidth = 0.9.dp
                )
        } else {
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SpotifySurfaceLight)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        contentColor = SpotifyTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header: Cover + Title + Artist/Duration + Favorite + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArtBox(
                    url = client.getCoverArtUrl(song.coverArtId, 200),
                    contentDescription = song.title,
                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = SpotifyTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = if (song.durationSec > 0) {
                        "${song.artist} • ${formatTime(song.durationSec * 1000L)}"
                    } else {
                        song.artist
                    }
                    Text(
                        meta,
                        color = SpotifyTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isStarred) SpotifyGreen else SpotifyTextPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = str.closeLabel,
                        tint = SpotifyTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(Modifier.height(14.dp))

            // 3 Quick Action Tiles (YTM style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .then(tileMod())
                            .clickable(onClick = onPlayNext),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(PlayNextQueueIcon, contentDescription = null, tint = SpotifyTextPrimary, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        str.menuPlayNext,
                        color = SpotifyTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .then(tileMod())
                            .clickable(onClick = onAddToPlaylist),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = SpotifyTextPrimary, modifier = Modifier.size(25.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        str.menuSaveToPlaylist,
                        color = SpotifyTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .then(tileMod())
                            .clickable(onClick = onDownload),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = SpotifyGreen, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (isDownloaded) SpotifyGreen else SpotifyTextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        str.downloadLabel,
                        color = if (isDownloaded) SpotifyGreen else SpotifyTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Vertical Action List (YTM style)
            val actionRows = buildList<Triple<ImageVector, String, () -> Unit>> {
                add(Triple(Icons.Rounded.Radio, str.menuStartRadio, onStartRadio))
                add(Triple(AddToQueueBottomIcon, str.menuAddToQueue, onAddToQueueEnd))
                add(
                    Triple(
                        if (isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (isStarred) str.menuRemoveFromLibrary else str.menuSaveToLibrary,
                        onToggleFavorite
                    )
                )
                if (onRemoveFromPlaylist != null) {
                    add(Triple(Icons.Rounded.DeleteOutline, str.menuRemoveFromPlaylist, onRemoveFromPlaylist))
                }
                if (onGoToAlbum != null) {
                    add(Triple(Icons.Rounded.Album, str.menuGoToAlbum, onGoToAlbum))
                }
                if (onGoToArtist != null) {
                    add(Triple(Icons.Rounded.Person, str.menuGoToArtist, onGoToArtist))
                }
                if (onRemoveFromQueue != null) {
                    add(Triple(Icons.Rounded.DeleteOutline, str.menuRemoveFromQueue, onRemoveFromQueue))
                }
                if (onDeleteFromHdd != null) {
                    add(Triple(Icons.Rounded.DeleteForever, str.menuDeleteFromHdd, onDeleteFromHdd))
                }
            }

            actionRows.forEach { (iconVec, label, action) ->
                val isDanger = iconVec == Icons.Rounded.DeleteForever
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        iconVec,
                        contentDescription = null,
                        tint = when {
                            isDanger -> Color(0xFFFF6B6B)
                            iconVec == Icons.Rounded.Favorite -> SpotifyGreen
                            else -> SpotifyTextPrimary
                        },
                        modifier = Modifier.size(23.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        label,
                        color = if (isDanger) Color(0xFFFF6B6B) else SpotifyTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun AddToPlaylistDialog(
    song: Song,
    playlists: List<PlaylistItem>,
    client: SubsonicClient,
    onSelectPlaylist: (PlaylistItem) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    var newPlName by remember { mutableStateOf("") }
    var showCreateBox by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        titleContentColor = SpotifyTextPrimary,
        textContentColor = SpotifyTextPrimary,
        title = {
            Column {
                Text(str.addToPlaylistTitle, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${song.title} • ${song.artist}",
                    color = SpotifyTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showCreateBox) {
                    OutlinedTextField(
                        value = newPlName,
                        onValueChange = { newPlName = it },
                        placeholder = { Text(str.newPlaylistNameHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val clean = newPlName.trim()
                            if (clean.isNotEmpty()) onCreatePlaylist(clean)
                        },
                        enabled = newPlName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(str.createNewPlaylistBtn, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = { showCreateBox = true },
                        border = BorderStroke(1.dp, SpotifyGreen),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str.createNewPlaylistBtn, color = SpotifyGreen, fontWeight = FontWeight.Bold)
                    }
                }

                if (playlists.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SpotifySurfaceLight)
                                    .clickable { onSelectPlaylist(pl) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArtBox(
                                    url = client.getCoverArtUrl(pl.coverArtId, 160),
                                    contentDescription = pl.name,
                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(6.dp)),
                                    fallbackIcon = Icons.Rounded.QueueMusic
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, color = SpotifyTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(str.songsCount(pl.songCount), color = SpotifyTextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(str.closeLabel, color = SpotifyTextSecondary)
            }
        }
    )
}

@Composable
private fun AlbumInfoSheet(
    song: Song,
    client: SubsonicClient,
    maxBitRateSetting: Int,
    currentSongId: String?,
    onPlayAlbumSongs: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    val glassMode = isLiquidGlass
    val m3Mode = isMaterialYou
    val pal = LocalKhoaFyPalette.current

    var activeTab by remember(song.id) { mutableStateOf(0) } // 0 = Album, 1 = Song Radio
    var albumSongs by remember(song.id) { mutableStateOf<List<Song>>(emptyList()) }
    var radioSongs by remember(song.id) { mutableStateOf<List<Song>>(emptyList()) }
    var loadingAlbum by remember(song.id) { mutableStateOf(true) }
    var loadingRadio by remember(song.id) { mutableStateOf(false) }
    var radioLoaded by remember(song.id) { mutableStateOf(false) }

    LaunchedEffect(song.id) {
        loadingAlbum = true
        albumSongs = if (song.albumId.isNotBlank()) {
            client.getAlbumSongs(
                albumId = song.albumId,
                expectedArtist = song.artist,
                expectedAlbumName = song.album
            )
        } else if (song.album.isNotBlank()) {
            client.searchOnline(song.album, songCount = 20)
                .filter { it.album.equals(song.album, ignoreCase = true) || it.artist.equals(song.artist, ignoreCase = true) }
                .ifEmpty { listOf(song) }
        } else {
            listOf(song)
        }
        loadingAlbum = false
    }

    LaunchedEffect(song.id, activeTab) {
        if (activeTab == 1 && !radioLoaded) {
            loadingRadio = true
            radioSongs = client.getSimilarSongs(song, 25)
            radioLoaded = true
            loadingRadio = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        contentColor = SpotifyTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (activeTab == 0) str.albumInfoTitle else str.tabSongRadio,
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotifyTextPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = str.closeLabel, tint = SpotifyTextSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))

            // 2-Tab Switcher: Album | Radio bài hát
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SpotifySurfaceLight)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    0 to (Icons.Rounded.Album to str.tabAlbumInfo),
                    1 to (Icons.Rounded.Radio to str.tabSongRadio)
                ).forEach { (tabIdx, pair) ->
                    val (icon, label) = pair
                    val selected = activeTab == tabIdx
                    val tabMod = when {
                        selected && glassMode -> Modifier
                            .weight(1f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(11.dp),
                                tintColor = Color(0xFF10201C),
                                tintWeight = 0.32f,
                                accentGlow = SpotifyGreen,
                                baseAlpha = 0.85f,
                                borderWidth = 1.dp
                            )
                        selected && m3Mode -> Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(pal.primaryContainer)
                        selected -> Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(SpotifyGreen)
                        else -> Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                    }
                    val contentCol = when {
                        selected && glassMode -> SpotifyGreen
                        selected && m3Mode -> pal.onPrimaryContainer
                        selected -> Color.Black
                        else -> SpotifyTextSecondary
                    }
                    Row(
                        modifier = tabMod
                            .clickable { activeTab = tabIdx }
                            .padding(vertical = 9.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = contentCol, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label, color = contentCol, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArtBox(
                    url = client.getCoverArtUrl(song.coverArtId, 400),
                    contentDescription = song.album,
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (activeTab == 0) song.album.ifBlank { song.title } else "${str.tabSongRadio} • ${song.title}",
                        color = SpotifyTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        song.artist,
                        color = SpotifyTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val curList = if (activeTab == 0) albumSongs else radioSongs
                    val metaLine = buildList {
                        if (activeTab == 0 && song.year > 0) add(song.year.toString())
                        if (song.genre.isNotBlank()) add(song.genre)
                        if (curList.isNotEmpty()) add(str.songsCount(curList.size))
                    }.joinToString(" • ")
                    if (metaLine.isNotBlank()) {
                        Text(metaLine, color = SpotifyTextSecondary, fontSize = 12.sp)
                    }
                    AudioQualityBadge(song = song, maxBitRateSetting = maxBitRateSetting)
                }
            }
            Spacer(Modifier.height(14.dp))

            val displayedSongs = if (activeTab == 0) albumSongs else radioSongs
            val isLoadingNow = if (activeTab == 0) loadingAlbum else loadingRadio

            if (displayedSongs.isNotEmpty()) {
                Button(
                    onClick = {
                        if (activeTab == 0) {
                            onPlayAlbumSongs(displayedSongs, 0)
                        } else {
                            // Start Radio queue starting from the current track followed by similar radio tracks
                            val radioQueue = listOf(song) + displayedSongs.filterNot { it.id == song.id }
                            onPlayAlbumSongs(radioQueue, 0)
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (activeTab == 0) Icons.Rounded.PlayArrow else Icons.Rounded.Radio,
                        contentDescription = null,
                        tint = Color.Black
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (activeTab == 0) str.playAlbumBtn else str.playSongRadioBtn,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    if (activeTab == 0) str.albumTracksHeader else str.radioTracksHeader,
                    color = SpotifyTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
            }
            if (isLoadingNow) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SpotifyGreen)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(displayedSongs) { idx, item ->
                        SongRowItem(
                            song = item,
                            coverUrl = client.getCoverArtUrl(item.coverArtId, 200),
                            isPlayingThis = item.id == currentSongId,
                            onClick = {
                                onPlayAlbumSongs(displayedSongs, idx)
                                onDismiss()
                            },
                            onPlayNext = { onPlayNext(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RelatedSongsSheet(
    song: Song,
    client: SubsonicClient,
    currentSongId: String?,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    var related by remember(song.id) { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember(song.id) { mutableStateOf(true) }

    LaunchedEffect(song.id) {
        loading = true
        related = client.getSimilarSongs(song, 18)
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotifySurface,
        contentColor = SpotifyTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(str.relatedTitle, style = MaterialTheme.typography.titleLarge, color = SpotifyTextPrimary)
                    Text(str.youMightAlsoLike, color = SpotifyTextSecondary, fontSize = 13.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = str.closeLabel, tint = SpotifyTextSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (loading) {
                Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SpotifyGreen)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(related) { idx, item ->
                        SongRowItem(
                            song = item,
                            coverUrl = client.getCoverArtUrl(item.coverArtId, 200),
                            isPlayingThis = item.id == currentSongId,
                            onClick = {
                                onPlaySong(related, idx)
                                onDismiss()
                            },
                            onPlayNext = { onPlayNext(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortraitQueueSheet(
    client: SubsonicClient,
    state: PlaybackUiState,
    accentColor: Color,
    onPlayPause: () -> Unit,
    onOpenSpeakers: () -> Unit,
    onJump: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDeleteAndRefill: (Int) -> Unit,
    onMoreClick: ((Int, Song) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    val currentSong = state.currentSong
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val glassMode = isLiquidGlass
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (glassMode) {
            lerp(Color(0xFF0C1118), accentColor, 0.22f).copy(alpha = 0.94f)
        } else {
            lerp(Color(0xFF121212), accentColor, 0.20f)
        },
        contentColor = SpotifyTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            if (currentSong != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (glassMode) {
                                Modifier.liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    tintColor = Color(0xFF10161F),
                                    tintWeight = 0.20f,
                                    accentGlow = accentColor,
                                    baseAlpha = 0.72f,
                                    borderWidth = 1.0.dp
                                )
                            } else {
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.28f))
                            }
                        )
                        .clickable { onDismiss() }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverArtBox(
                        url = client.getCoverArtUrl(currentSong.coverArtId, 200),
                        contentDescription = currentSong.title,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            currentSong.title,
                            color = SpotifyTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            currentSong.artist,
                            color = SpotifyTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onOpenSpeakers) {
                        Icon(
                            if (state.castDeviceName != null) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            contentDescription = str.speakerDialogTitle,
                            tint = if (state.castDeviceName != null) SpotifyGreen else SpotifyTextPrimary
                        )
                    }
                    IconButton(onClick = onPlayPause) {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = SpotifyTextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Text(
                str.queueTitle(state.queue.size),
                style = MaterialTheme.typography.titleLarge,
                color = SpotifyTextPrimary
            )
            Text(
                str.queueHint,
                color = SpotifyTextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
            QueueListContent(
                client = client,
                state = state,
                onJump = { idx -> onJump(idx) },
                onMove = onMove,
                onDeleteAndRefill = onDeleteAndRefill,
                onMoreClick = onMoreClick,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                accentColor = accentColor
            )
        }
    }
}

@Composable
private fun NowPlayingScreen(
    client: SubsonicClient,
    state: PlaybackUiState,
    player: PlayerStateHolder,
    onOpenSpeakers: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit = {},
    onOpenSongMenu: (Int?, Song) -> Unit = { _, _ -> },
    onOpenArtist: (Song) -> Unit,
    onShowToast: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val str = LocalStrings.current
    val song = state.currentSong ?: return
    val isStarred = state.starredSongIds.contains(song.id)
    val isDownloaded = state.downloadedSongIds.contains(song.id)
    val isDownloading = state.downloadingSongIds.contains(song.id)
    var rawBackdropColor by remember { mutableStateOf(Color(0xFF1F2428)) }
    val accentColor by animateColorAsState(
        targetValue = rawBackdropColor,
        animationSpec = tween(durationMillis = 750),
        label = "now_playing_backdrop"
    )
    var showLyricsPortrait by remember { mutableStateOf(false) }
    var showQueueSheetPortrait by remember { mutableStateOf(false) }
    var showAlbumInfoSheet by remember { mutableStateOf(false) }
    var showRelatedSheet by remember { mutableStateOf(false) }
    var landscapeRightTab by remember { mutableStateOf(0) } // 0 = Up Next Queue, 1 = Lyrics
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var loadingLyrics by remember { mutableStateOf(false) }
    var localToast by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var localToastSeq by remember { mutableStateOf(0) }

    LaunchedEffect(localToastSeq) {
        if (localToastSeq > 0) {
            delay(2200)
            localToast = null
        }
    }

    val cfg = LocalConfiguration.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp

    val needLyrics = if (isLandscape) landscapeRightTab == 1 else showLyricsPortrait
    LaunchedEffect(song.id, needLyrics, state.settings.enableLrcLib) {
        if (needLyrics) {
            loadingLyrics = true
            lyrics = client.getLyrics(song, useLrcLib = state.settings.enableLrcLib)
            loadingLyrics = false
        }
    }

    LaunchedEffect(state.currentBitmap) {
        val bmp = state.currentBitmap
        if (bmp != null) {
            rawBackdropColor = withContext(Dispatchers.Default) {
                extractGentleBackdropColor(bmp)
            }
        }
    }

    if (showAlbumInfoSheet) {
        AlbumInfoSheet(
            song = song,
            client = client,
            maxBitRateSetting = player.effectiveBitrateKbps(),
            currentSongId = song.id,
            onPlayAlbumSongs = { list, idx -> player.playQueue(client, list, idx) },
            onPlayNext = { s ->
                localToast = when (player.playNextInQueue(client, s)) {
                    PlayerStateHolder.PlayNextResult.ADDED -> str.addedToQueueMsg to true
                    PlayerStateHolder.PlayNextResult.MOVED_NEXT -> str.movedToPlayNextMsg to true
                    PlayerStateHolder.PlayNextResult.ALREADY_NEXT -> str.alreadyNextInQueueMsg to false
                }
                localToastSeq++
            },
            onDismiss = { showAlbumInfoSheet = false }
        )
    }

    if (showRelatedSheet) {
        RelatedSongsSheet(
            song = song,
            client = client,
            currentSongId = song.id,
            onPlaySong = { list, idx -> player.playQueue(client, list, idx) },
            onPlayNext = { s ->
                localToast = when (player.playNextInQueue(client, s)) {
                    PlayerStateHolder.PlayNextResult.ADDED -> str.addedToQueueMsg to true
                    PlayerStateHolder.PlayNextResult.MOVED_NEXT -> str.movedToPlayNextMsg to true
                    PlayerStateHolder.PlayNextResult.ALREADY_NEXT -> str.alreadyNextInQueueMsg to false
                }
                localToastSeq++
            },
            onDismiss = { showRelatedSheet = false }
        )
    }

    if (showQueueSheetPortrait && !isLandscape) {
        PortraitQueueSheet(
            client = client,
            state = state,
            accentColor = accentColor,
            onPlayPause = { player.togglePlayPause() },
            onOpenSpeakers = onOpenSpeakers,
            onJump = { idx -> player.jumpToQueueIndex(idx) },
            onMove = { from, to -> player.moveQueueItem(from, to) },
            onDeleteAndRefill = { idx -> player.removeQueueAtAndRefill(idx) },
            onMoreClick = { idx, s ->
                showQueueSheetPortrait = false
                onOpenSongMenu(idx, s)
            },
            onDismiss = { showQueueSheetPortrait = false }
        )
    }

    val artUrl = remember(song.coverArtId) { client.getCoverArtUrl(song.coverArtId, 600) }
    val duration = state.durationMs.coerceAtLeast(1L)
    var draggingPos by remember { mutableStateOf<Float?>(null) }
    val sliderVal = draggingPos ?: (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    // Top-left source label: show current Album name (or speaker name if casting)
    val albumLabel = song.album.trim().ifBlank { "Mirasonic" }
    val topHeaderLabel = if (state.castDeviceName != null) {
        "${state.castDeviceName.uppercase()} • $albumLabel"
    } else {
        "${str.playingFromPrefix} • $albumLabel"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(accentColor, SpotifyBg)))
            .padding(horizontal = if (isLandscape) 20.dp else 24.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val glassMode = isLiquidGlass
            val topBtnMod = if (glassMode) {
                Modifier
                    .size(38.dp)
                    .liquidGlassSurface(shape = CircleShape, tintColor = Color(0xFF10161E), baseAlpha = 0.52f, borderWidth = 0.9.dp)
            } else {
                Modifier
            }
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss, modifier = topBtnMod) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(if (glassMode) 28.dp else 34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .then(
                            if (glassMode) {
                                Modifier
                                    .liquidGlassSurface(shape = RoundedCornerShape(18.dp), tintColor = Color(0xFF10161E), baseAlpha = 0.44f, borderWidth = 0.8.dp)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Text(
                        topHeaderLabel,
                        color = if (state.castDeviceName != null) SpotifyGreen else SpotifyTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 34.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (glassMode) 6.dp else 0.dp)
                ) {
                    if (!isLandscape) {
                        IconButton(onClick = { showLyricsPortrait = !showLyricsPortrait }, modifier = topBtnMod) {
                            Icon(
                                Icons.Rounded.Lyrics,
                                contentDescription = str.lyricsTab,
                                tint = if (showLyricsPortrait) SpotifyGreen else SpotifyTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onOpenSleepTimer, modifier = topBtnMod) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = str.sleepTimerTitle,
                            tint = if (state.sleepTimerRemainingSec != 0) SpotifyGreen else SpotifyTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    // Download button available on both Phone (Portrait) & Car (Landscape)
                    IconButton(
                        modifier = topBtnMod,
                        onClick = {
                            if (isDownloaded) {
                                localToast = str.alreadyDownloadedMsg to false
                                localToastSeq++
                            } else if (!isDownloading) {
                                player.downloadSong(client, song) { ok ->
                                    localToast = (if (ok) str.downloadedMsg else str.downloadFailedMsg) to ok
                                    localToastSeq++
                                }
                            }
                        }
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = SpotifyGreen,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                contentDescription = str.downloadLabel,
                                tint = if (isDownloaded) SpotifyGreen else SpotifyTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onOpenSpeakers, modifier = topBtnMod) {
                        Icon(
                            if (state.castDeviceName != null) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            contentDescription = str.speakerDialogTitle,
                            tint = if (state.castDeviceName != null) SpotifyGreen else SpotifyTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (isLandscape) {
                // CAR LANDSCAPE LAYOUT (with swipe-to-change-track on cover art + Album Info + Download)
                var landCoverDragX by remember { mutableStateOf(0f) }
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // LEFT COLUMN: Cover + Info + Controls
                    Column(
                        modifier = Modifier.weight(0.47f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        translationX = (landCoverDragX * 0.45f).coerceIn(-120f, 120f)
                                    }
                                    .pointerInput(song.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (landCoverDragX < -90f) {
                                                    player.next()
                                                } else if (landCoverDragX > 90f) {
                                                    player.previous()
                                                }
                                                landCoverDragX = 0f
                                            },
                                            onDragCancel = { landCoverDragX = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                landCoverDragX += dragAmount
                                            }
                                        )
                                    }
                            ) {
                                CoverArtBox(
                                    url = artUrl,
                                    contentDescription = song.title,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(14.dp)),
                                    fallbackQuery = "${song.artist}|||${song.title}"
                                )
                                SourceInfoBadgeButton(
                                    song = song,
                                    size = 26.dp,
                                    contentDescription = str.albumInfoTitle,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp),
                                    onClick = { showAlbumInfoSheet = true }
                                )
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        song.title,
                                        color = SpotifyTextPrimary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clickable { showRelatedSheet = true }
                                            .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200, velocity = 38.dp)
                                    )
                                    Text(
                                        song.artist,
                                        color = SpotifyTextSecondary,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable { onOpenArtist(song) }
                                    )
                                }
                                IconButton(onClick = { onAddToPlaylist(song) }) {
                                    Icon(
                                        Icons.Rounded.PlaylistAdd,
                                        contentDescription = str.addToPlaylistTitle,
                                        tint = SpotifyTextPrimary,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                                IconButton(onClick = { player.toggleStar(client, song) }) {
                                    Icon(
                                        if (isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isStarred) SpotifyGreen else SpotifyTextPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            AudioQualityBadge(song = song, maxBitRateSetting = player.effectiveBitrateKbps())
                            Spacer(Modifier.height(6.dp))
                            SeekAndControls(
                                sliderVal = sliderVal,
                                positionMs = if (draggingPos != null) (draggingPos!! * duration).toLong() else state.positionMs,
                                durationMs = state.durationMs,
                                isPlaying = state.isPlaying,
                                isBuffering = state.isBuffering,
                                shuffleEnabled = state.shuffleEnabled,
                                repeatMode = state.repeatMode,
                                compact = true,
                                songId = song.id,
                                waveformMode = state.settings.waveformSeekBar,
                                onValueChange = { draggingPos = it },
                                onValueChangeFinished = {
                                    draggingPos?.let { player.seekTo((it * duration).toLong()) }
                                    draggingPos = null
                                },
                                onToggleShuffle = { player.toggleShuffle() },
                                onPrevious = { player.previous() },
                                onPlayPause = { player.togglePlayPause() },
                                onNext = { player.next() },
                                onCycleRepeat = { player.cycleRepeatMode() }
                            )
                        }
                    }

                    // RIGHT COLUMN: Switchable Queue (Up Next) & Lyrics Panel
                    Column(
                        modifier = Modifier
                            .weight(0.53f)
                            .fillMaxHeight()
                            .then(
                                if (glassMode) {
                                    Modifier.liquidGlassSurface(
                                        shape = RoundedCornerShape(22.dp),
                                        tintColor = Color(0xFF0E141B),
                                        tintWeight = 0.16f,
                                        accentGlow = accentColor,
                                        baseAlpha = 0.58f,
                                        borderWidth = 1.1.dp
                                    )
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.Black.copy(alpha = 0.25f))
                                }
                            )
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                0 to "${str.upNextTab} (${state.queue.size})",
                                1 to str.lyricsTab
                            ).forEach { (tabIdx, tabLabel) ->
                                val selected = landscapeRightTab == tabIdx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) SpotifyGreen else Color.Transparent)
                                        .clickable { landscapeRightTab = tabIdx }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        tabLabel,
                                        color = if (selected) Color.Black else SpotifyTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (landscapeRightTab == 0) {
                            Text(
                                str.queueHint,
                                color = SpotifyTextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                            )
                            QueueListContent(
                                client = client,
                                state = state,
                                onJump = { idx -> player.jumpToQueueIndex(idx) },
                                onMove = { from, to -> player.moveQueueItem(from, to) },
                                onDeleteAndRefill = { idx -> player.removeQueueAtAndRefill(idx) },
                                onMoreClick = { idx, s -> onOpenSongMenu(idx, s) },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                accentColor = accentColor
                            )
                        } else {
                            LyricsPanel(
                                lyrics = lyrics,
                                isLoading = loadingLyrics,
                                positionMs = state.positionMs,
                                onSeek = { player.seekTo(it) },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }
            } else {
                // PORTRAIT LAYOUT (YTM-style Mobile Gestures + Info + Related + Artist Page + Swipe-Up Queue)
                var coverDragX by remember { mutableStateOf(0f) }
                var bottomDragY by remember { mutableStateOf(0f) }
                val nextSongPreview = state.queue.getOrNull(state.currentIndex + 1)

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (showLyricsPortrait) {
                        LyricsPanel(
                            lyrics = lyrics,
                            isLoading = loadingLyrics,
                            positionMs = state.positionMs,
                            onSeek = { player.seekTo(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 10.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.90f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        translationX = (coverDragX * 0.45f).coerceIn(-120f, 120f)
                                    }
                                    .pointerInput(song.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (coverDragX < -90f) {
                                                    player.next()
                                                } else if (coverDragX > 90f) {
                                                    player.previous()
                                                }
                                                coverDragX = 0f
                                            },
                                            onDragCancel = { coverDragX = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                coverDragX += dragAmount
                                            }
                                        )
                                    }
                            ) {
                                CoverArtBox(
                                    url = artUrl,
                                    contentDescription = song.title,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(14.dp)),
                                    fallbackQuery = "${song.artist}|||${song.title}"
                                )
                                // Small 'i' Album Info button at bottom-right corner of cover art
                                SourceInfoBadgeButton(
                                    song = song,
                                    size = 28.dp,
                                    contentDescription = str.albumInfoTitle,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp),
                                    onClick = { showAlbumInfoSheet = true }
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                // Tap Song Title -> Related Songs Sheet (YTM style with '>' chevron)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showRelatedSheet = true }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        song.title,
                                        color = SpotifyTextPrimary,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200, velocity = 38.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = str.relatedTitle,
                                        tint = SpotifyTextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                // Tap Artist Name -> Artist Page
                                Text(
                                    song.artist,
                                    color = SpotifyTextSecondary,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenArtist(song) }
                                        .padding(vertical = 2.dp)
                                        .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1600, velocity = 34.dp)
                                )
                            }
                            IconButton(onClick = { onAddToPlaylist(song) }) {
                                Icon(
                                    Icons.Rounded.PlaylistAdd,
                                    contentDescription = str.addToPlaylistTitle,
                                    tint = SpotifyTextPrimary,
                                    modifier = Modifier.size(27.dp)
                                )
                            }
                            IconButton(onClick = { player.toggleStar(client, song) }) {
                                Icon(
                                    if (isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isStarred) SpotifyGreen else SpotifyTextPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        AudioQualityBadge(song = song, maxBitRateSetting = player.effectiveBitrateKbps())
                        Spacer(Modifier.height(10.dp))
                        SeekAndControls(
                            sliderVal = sliderVal,
                            positionMs = if (draggingPos != null) (draggingPos!! * duration).toLong() else state.positionMs,
                            durationMs = state.durationMs,
                            isPlaying = state.isPlaying,
                            isBuffering = state.isBuffering,
                            shuffleEnabled = state.shuffleEnabled,
                            repeatMode = state.repeatMode,
                            compact = false,
                            songId = song.id,
                            waveformMode = state.settings.waveformSeekBar,
                            onValueChange = { draggingPos = it },
                            onValueChangeFinished = {
                                draggingPos?.let { player.seekTo((it * duration).toLong()) }
                                draggingPos = null
                            },
                            onToggleShuffle = { player.toggleShuffle() },
                            onPrevious = { player.previous() },
                            onPlayPause = { player.togglePlayPause() },
                            onNext = { player.next() },
                            onCycleRepeat = { player.cycleRepeatMode() }
                        )
                        Spacer(Modifier.height(10.dp))
                        // YTM / Liquid Glass Bottom Swipe-Up Queue Handle
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (glassMode) {
                                        Modifier.liquidGlassSurface(
                                            shape = RoundedCornerShape(24.dp),
                                            tintColor = Color(0xFF10161E),
                                            tintWeight = 0.16f,
                                            accentGlow = accentColor,
                                            baseAlpha = 0.65f,
                                            borderWidth = 1.0.dp
                                        )
                                    } else {
                                        Modifier
                                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                            .background(Color.White.copy(alpha = 0.07f))
                                    }
                                )
                                .clickable { showQueueSheetPortrait = true }
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            if (bottomDragY < -45f) {
                                                showQueueSheetPortrait = true
                                            }
                                            bottomDragY = 0f
                                        },
                                        onDragCancel = { bottomDragY = 0f },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            bottomDragY += dragAmount
                                        }
                                    )
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.45f))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (nextSongPreview != null) {
                                    "${str.upNextTab}: ${nextSongPreview.title} • ${nextSongPreview.artist}"
                                } else {
                                    str.swipeUpForQueueHint
                                },
                                color = SpotifyTextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 34.dp)
                            )
                        }
                    }
                }
            }
        }

        // Local toast inside NowPlayingScreen (e.g. Download / Related Add-to-Queue)
        val toast = localToast
        if (toast != null) {
            val (msg, positive) = toast
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 70.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (positive) Color(0xFF1F3B28) else Color(0xFF3A2D16))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (positive) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = if (positive) SpotifyGreen else LosslessGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(msg, color = SpotifyTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SeekAndControls(
    sliderVal: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    compact: Boolean = false,
    songId: String = "",
    waveformMode: Boolean = false,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val glassMode = isLiquidGlass
    Column(modifier = Modifier.fillMaxWidth()) {
        if (waveformMode) {
            WaveformSeekBar(
                value = sliderVal,
                songId = songId,
                isPlaying = isPlaying,
                accentColor = SpotifyGreen,
                glassMode = glassMode,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished
            )
        } else {
            SpotifySeekBar(
                value = sliderVal,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatTime(positionMs), color = SpotifyTextSecondary, fontSize = 12.sp)
            Text(formatTime(durationMs), color = SpotifyTextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
        val controlsRowMod = if (glassMode) {
            Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(36.dp),
                    tintColor = Color(0xFF10161E),
                    tintWeight = 0.14f,
                    accentGlow = SpotifyGreen,
                    baseAlpha = 0.62f,
                    borderWidth = 1.1.dp
                )
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 6.dp else 8.dp)
        } else {
            Modifier.fillMaxWidth()
        }
        Row(
            modifier = controlsRowMod,
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Trộn bài",
                        tint = if (shuffleEnabled) SpotifyGreen else SpotifyTextSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (shuffleEnabled) SpotifyGreen else Color.Transparent)
                    )
                }
            }
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(if (compact) 44.dp else 52.dp)
                    .then(
                        if (glassMode) Modifier.liquidGlassSurface(shape = CircleShape, baseAlpha = 0.42f, borderWidth = 0.8.dp)
                        else Modifier
                    )
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Bài trước",
                    tint = SpotifyTextPrimary,
                    modifier = Modifier.size(if (compact) 30.dp else 36.dp)
                )
            }
            val m3Mode = isMaterialYou
            val pal = LocalKhoaFyPalette.current
            val playMod = when {
                glassMode -> Modifier
                    .size(if (compact) 56.dp else 68.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.96f),
                                lerp(Color.White, SpotifyGreen, 0.25f)
                            )
                        )
                    )
                    .border(1.4.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .clickable(onClick = onPlayPause)
                m3Mode -> Modifier
                    .size(if (compact) 56.dp else 68.dp)
                    .clip(RoundedCornerShape(if (isPlaying) 20.dp else 34.dp))
                    .background(SpotifyGreen)
                    .clickable(onClick = onPlayPause)
                else -> Modifier
                    .size(if (compact) 54.dp else 68.dp)
                    .clip(CircleShape)
                    .background(SpotifyTextPrimary)
                    .clickable(onClick = onPlayPause)
            }
            Box(
                modifier = playMod,
                contentAlignment = Alignment.Center
            ) {
                if (isBuffering && !isPlaying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(if (compact) 26.dp else 30.dp),
                        color = Color.Black,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát/Tạm dừng",
                        tint = Color.Black,
                        modifier = Modifier.size(if (compact) 34.dp else 42.dp)
                    )
                }
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(if (compact) 44.dp else 52.dp)
                    .then(
                        if (glassMode) Modifier.liquidGlassSurface(shape = CircleShape, baseAlpha = 0.42f, borderWidth = 0.8.dp)
                        else Modifier
                    )
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Bài tiếp",
                    tint = SpotifyTextPrimary,
                    modifier = Modifier.size(if (compact) 30.dp else 36.dp)
                )
            }
            val isRepeatOn = repeatMode != Player.REPEAT_MODE_OFF
            IconButton(onClick = onCycleRepeat) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Lặp lại",
                        tint = if (isRepeatOn) SpotifyGreen else SpotifyTextSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (isRepeatOn) SpotifyGreen else Color.Transparent)
                    )
                }
            }
        }
    }
}

/**
 * Extracts the dominant background tone from album artwork and softens it in HSL
 * so the entire app theme stays calm, harmonious, and easy on the eyes.
 */
private fun extractBaseCoverSwatchRgb(bmp: Bitmap): Int? {
    val builder = Palette.from(bmp).maximumColorCount(16)
    // Skip top 24% strip so the bright red YouTube / YTM badge in the top-right corner NEVER pollutes the theme color!
    if (bmp.width > 16 && bmp.height > 16) {
        val topCrop = (bmp.height * 0.24f).toInt().coerceIn(0, bmp.height - 4)
        builder.setRegion(0, topCrop, bmp.width, bmp.height)
    }
    val palette = builder.generate()
    val hsl = FloatArray(3)
    fun swatchSat(sw: Palette.Swatch?): Float {
        if (sw == null) return 0f
        ColorUtils.colorToHSL(sw.rgb, hsl)
        return hsl[1]
    }
    val chosen = listOf(
        palette.dominantSwatch?.takeIf { swatchSat(it) >= 0.12f },
        palette.mutedSwatch,
        palette.darkMutedSwatch,
        palette.lightMutedSwatch,
        palette.vibrantSwatch,
        palette.darkVibrantSwatch,
        palette.dominantSwatch
    ).firstOrNull { it != null }
    return chosen?.rgb
}

private fun extractGentleCoverColor(bmp: Bitmap): Color {
    return runCatching {
        val rgb = extractBaseCoverSwatchRgb(bmp) ?: return@runCatching DefaultAccentGreen
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        // Soften saturation & balance lightness for gentle, non-glaring dark UI readability
        hsl[1] = hsl[1].coerceIn(0.26f, 0.52f)
        hsl[2] = hsl[2].coerceIn(0.56f, 0.70f)
        Color(ColorUtils.HSLToColor(hsl))
    }.getOrDefault(DefaultAccentGreen)
}

private fun extractGentleBackdropColor(bmp: Bitmap): Color {
    return runCatching {
        val rgb = extractBaseCoverSwatchRgb(bmp) ?: return@runCatching Color(0xFF1F2428)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        // Same hue as outer app theme, deepened into a calm, rich Now Playing backdrop (never glaring!)
        hsl[1] = hsl[1].coerceIn(0.18f, 0.42f)
        hsl[2] = hsl[2].coerceIn(0.16f, 0.26f)
        Color(ColorUtils.HSLToColor(hsl))
    }.getOrDefault(Color(0xFF1F2428))
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
