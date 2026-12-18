package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ResonanciaApp
import com.example.playback.PlaybackBridge
import com.example.playback.PlaybackService
import com.example.ui.theme.ResonanciaThemeId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ResonanciaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            PlaybackService.ACTION_PLAY_PAUSE,
            PlaybackService.ACTION_NEXT,
            PlaybackService.ACTION_PREV -> {
                val svcIntent = Intent(context, PlaybackService::class.java).apply {
                    action = intent.action
                }
                runCatching { context.startService(svcIntent) }
            }
            PlaybackService.ACTION_UPDATE_WIDGET -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, ResonanciaWidgetProvider::class.java))
                updateAllWidgets(context, manager, ids)
            }
        }
    }

    private fun updateAllWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = runCatching { ResonanciaApp.instance.settingsStore.getSnapshot() }.getOrNull()
            val theme = prefs?.themeId ?: ResonanciaThemeId.TERMINAL_SOVIETICA
            val track = PlaybackBridge.currentTrack.value
            val isPlaying = PlaybackBridge.isPlaying.value

            val bgBitmap = createThemedWidgetBackground(theme.widgetBgColor, theme.widgetBorderColor)
            val coverBitmap = track?.displayCoverPath?.let { path ->
                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
            }

            ids.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_resonancia)

                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val openPending = PendingIntent.getActivity(
                    context, 10, openAppIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                views.setOnClickPendingIntent(R.id.widget_root, openPending)

                val prevPending = PendingIntent.getBroadcast(
                    context, 11,
                    Intent(context, ResonanciaWidgetProvider::class.java).setAction(PlaybackService.ACTION_PREV),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val playPending = PendingIntent.getBroadcast(
                    context, 12,
                    Intent(context, ResonanciaWidgetProvider::class.java).setAction(PlaybackService.ACTION_PLAY_PAUSE),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val nextPending = PendingIntent.getBroadcast(
                    context, 13,
                    Intent(context, ResonanciaWidgetProvider::class.java).setAction(PlaybackService.ACTION_NEXT),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                views.setOnClickPendingIntent(R.id.widget_btn_prev, prevPending)
                views.setOnClickPendingIntent(R.id.widget_btn_play, playPending)
                views.setOnClickPendingIntent(R.id.widget_btn_next, nextPending)

                views.setInt(R.id.widget_root, "setBackgroundColor", theme.widgetBgColor)
                views.setTextColor(R.id.widget_badge, theme.widgetAccentColor)
                views.setTextColor(R.id.widget_title, theme.widgetTextColor)
                views.setTextColor(R.id.widget_artist, theme.widgetMutedColor)
                views.setTextViewText(R.id.widget_badge, "RESONANCIA // ${theme.codeTag}")
                views.setTextViewText(R.id.widget_title, track?.title ?: context.getString(R.string.no_track_playing))
                views.setTextViewText(R.id.widget_artist, track?.artist ?: theme.displayName)
                views.setImageViewResource(
                    R.id.widget_btn_play,
                    if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                )
                views.setInt(R.id.widget_btn_prev, "setColorFilter", theme.widgetTextColor)
                views.setInt(R.id.widget_btn_play, "setColorFilter", theme.widgetAccentColor)
                views.setInt(R.id.widget_btn_next, "setColorFilter", theme.widgetTextColor)

                if (coverBitmap != null) {
                    views.setImageViewBitmap(R.id.widget_cover, coverBitmap)
                } else {
                    views.setImageViewResource(R.id.widget_cover, R.drawable.ic_widget_disc)
                }

                // Keep themed rounded background via border tint bitmap if desired
                bgBitmap.let { /* cached for future remote image */ }

                manager.updateAppWidget(widgetId, views)
            }
        }
    }

    private fun createThemedWidgetBackground(bgColor: Int, borderColor: Int): Bitmap {
        val w = 320
        val h = 100
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(2f, 2f, w - 2f, h - 2f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(rect, 24f, 24f, fill)
        canvas.drawRoundRect(rect, 24f, 24f, stroke)
        return bmp
    }

    companion object {
        fun requestUpdate(context: Context) {
            val intent = Intent(context, ResonanciaWidgetProvider::class.java).apply {
                action = PlaybackService.ACTION_UPDATE_WIDGET
            }
            context.sendBroadcast(intent)
        }
    }
}
