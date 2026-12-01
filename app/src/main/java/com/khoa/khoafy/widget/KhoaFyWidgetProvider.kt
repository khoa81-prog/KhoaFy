package com.khoa.khoafy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.widget.RemoteViews
import com.khoa.khoafy.MainActivity
import com.khoa.khoafy.R
import com.khoa.khoafy.data.Song
import com.khoa.khoafy.player.PlayerStateHolder

class KhoaFyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val st = PlayerStateHolder.peekInstance()?.state?.value
        updateWidgetsInternal(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = appWidgetIds,
            song = st?.currentSong,
            isPlaying = st?.isPlaying == true,
            bitmap = st?.currentBitmap
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action in setOf(ACTION_PREV, ACTION_PLAY_PAUSE, ACTION_NEXT)) {
            val holder = PlayerStateHolder.peekInstance()
            if (holder == null) {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("open_now_playing", true)
                }
                runCatching { context.startActivity(launch) }
                return
            }
            when (action) {
                ACTION_PREV -> holder.previous()
                ACTION_PLAY_PAUSE -> holder.togglePlayPause()
                ACTION_NEXT -> holder.next()
            }
            val st = holder.state.value
            updateAllWidgets(context, st.currentSong, st.isPlaying, st.currentBitmap)
        }
    }

    companion object {
        private const val ACTION_PREV = "com.khoa.khoafy.widget.ACTION_PREV"
        private const val ACTION_PLAY_PAUSE = "com.khoa.khoafy.widget.ACTION_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.khoa.khoafy.widget.ACTION_NEXT"

        fun updateAllWidgets(context: Context, song: Song?, isPlaying: Boolean, bitmap: Bitmap?) {
            runCatching {
                val appCtx = context.applicationContext
                val mgr = AppWidgetManager.getInstance(appCtx)
                val ids = mgr.getAppWidgetIds(ComponentName(appCtx, KhoaFyWidgetProvider::class.java))
                if (ids.isEmpty()) return
                updateWidgetsInternal(appCtx, mgr, ids, song, isPlaying, bitmap)
            }
        }

        private fun updateWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            song: Song?,
            isPlaying: Boolean,
            bitmap: Bitmap?
        ) {
            val roundedArt = bitmap?.let { createRoundedCover(it) }
            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_khoafy)
                views.setTextViewText(R.id.widget_title, song?.title?.ifBlank { "KhoaFy" } ?: "KhoaFy")
                views.setTextViewText(
                    R.id.widget_artist,
                    song?.artist?.ifBlank { "KhoaFy" } ?: "Chạm để mở nhạc"
                )
                views.setImageViewResource(
                    R.id.widget_btn_play_pause,
                    if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                )
                if (roundedArt != null) {
                    views.setImageViewBitmap(R.id.widget_cover, roundedArt)
                } else {
                    views.setImageViewResource(R.id.widget_cover, R.drawable.ic_khoafy_logo_fg)
                }

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_now_playing", true)
                }
                val openPi = PendingIntent.getActivity(
                    context,
                    7000,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_cover, openPi)
                views.setOnClickPendingIntent(R.id.widget_info_area, openPi)

                views.setOnClickPendingIntent(R.id.widget_btn_prev, actionPendingIntent(context, ACTION_PREV, 7001))
                views.setOnClickPendingIntent(R.id.widget_btn_play_pause, actionPendingIntent(context, ACTION_PLAY_PAUSE, 7002))
                views.setOnClickPendingIntent(R.id.widget_btn_next, actionPendingIntent(context, ACTION_NEXT, 7003))

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, KhoaFyWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createRoundedCover(src: Bitmap): Bitmap? = runCatching {
            val size = 160
            val scaled = Bitmap.createScaledBitmap(src, size, size, true)
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, size, size)
            val rectF = RectF(rect)
            canvas.drawRoundRect(rectF, 24f, 24f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)
            if (scaled !== src) scaled.recycle()
            out
        }.getOrNull()
    }
}
