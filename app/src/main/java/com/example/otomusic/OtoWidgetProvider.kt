package com.example.otomusic

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.media3.common.Player
import java.util.concurrent.Executors

/**
 * Always-on home screen widget (pill style). 100% offline, no extra dependencies.
 * - Wide size: art + title/artist + prev / play-pause / next
 * - Compact size: art + play-pause
 * It remembers the last played song, so it never looks empty when music is not playing.
 */
class OtoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        renderAll(context.applicationContext)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        renderAll(context.applicationContext)
    }

    companion object {
        private const val PREFS = "oto_prefs"
        private const val KEY_TITLE = "widget_title"
        private const val KEY_ARTIST = "widget_artist"
        private const val KEY_ART = "widget_art_uri"
        private const val KEY_PLAYING = "widget_playing"
        private const val ART_PX = 144
        private const val COMPACT_BELOW_DP = 220

        private val executor = Executors.newSingleThreadExecutor()

        @Volatile private var cachedUri: String? = null
        @Volatile private var cachedBitmap: Bitmap? = null

        /** Called from PlaybackService whenever the song or play state changes. */
        fun refreshFromPlayer(context: Context, player: Player) {
            val app = context.applicationContext
            val item = player.currentMediaItem
            val md = item?.mediaMetadata
            val editor = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            if (item != null) {
                editor.putString(KEY_TITLE, md?.title?.toString())
                editor.putString(KEY_ARTIST, md?.artist?.toString())
                editor.putString(KEY_ART, md?.artworkUri?.toString())
            }
            editor.putBoolean(KEY_PLAYING, player.isPlaying)
            editor.apply()
            executor.execute { renderAll(app) }
        }

        @Synchronized
        fun renderAll(context: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, OtoWidgetProvider::class.java))
                if (ids.isEmpty()) return

                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val title = prefs.getString(KEY_TITLE, null)
                val artist = prefs.getString(KEY_ARTIST, null)
                val playing = prefs.getBoolean(KEY_PLAYING, false)
                val art = loadArt(context, prefs.getString(KEY_ART, null))

                for (id in ids) {
                    val minW = mgr.getAppWidgetOptions(id)
                        .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                    val compact = minW in 1 until COMPACT_BELOW_DP
                    bind(context, mgr, id, compact, title, artist, art, playing)
                }
            } catch (_: Throwable) {
            }
        }

        private fun bind(
            context: Context,
            mgr: AppWidgetManager,
            id: Int,
            compact: Boolean,
            title: String?,
            artist: String?,
            art: Bitmap,
            playing: Boolean
        ) {
            val views = RemoteViews(
                context.packageName,
                if (compact) R.layout.oto_widget_compact else R.layout.oto_widget
            )
            val open = openAppIntent(context)

            views.setImageViewBitmap(R.id.w_art, art)
            views.setOnClickPendingIntent(R.id.w_root, open)
            views.setOnClickPendingIntent(R.id.w_art, open)

            views.setImageViewResource(
                R.id.w_play,
                if (playing) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            )
            views.setOnClickPendingIntent(
                R.id.w_play,
                mediaIntent(
                    context,
                    if (playing) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY
                )
            )

            if (!compact) {
                views.setTextViewText(R.id.w_title, title?.takeIf { it.isNotBlank() } ?: "Oto Music")
                views.setTextViewText(R.id.w_artist, artist?.takeIf { it.isNotBlank() } ?: "Tap to play")
                views.setOnClickPendingIntent(R.id.w_text, open)
                views.setOnClickPendingIntent(
                    R.id.w_prev,
                    mediaIntent(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                )
                views.setOnClickPendingIntent(
                    R.id.w_next,
                    mediaIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT)
                )
            }

            mgr.updateAppWidget(id, views)
        }

        private fun openAppIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        private fun mediaIntent(context: Context, keyCode: Int): PendingIntent {
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setClass(context, PlaybackService::class.java)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            return PendingIntent.getForegroundService(
                context,
                keyCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        private fun loadArt(context: Context, uriStr: String?): Bitmap {
            val cached = cachedBitmap
            if (cached != null && uriStr == cachedUri) return cached

            var result: Bitmap? = null
            if (uriStr != null) {
                try {
                    val uri = Uri.parse(uriStr)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= ART_PX) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val raw = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                    if (raw != null) result = toCircle(raw)
                } catch (_: Throwable) {
                }
            }
            val out = result ?: placeholder()
            cachedUri = uriStr
            cachedBitmap = out
            return out
        }

        private fun toCircle(src: Bitmap): Bitmap {
            val size = ART_PX
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = maxOf(size.toFloat() / src.width, size.toFloat() / src.height)
            val m = Matrix().apply {
                setScale(scale, scale)
                postTranslate((size - src.width * scale) / 2f, (size - src.height * scale) / 2f)
            }
            shader.setLocalMatrix(m)
            paint.shader = shader
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            return out
        }

        private fun placeholder(): Bitmap {
            val size = ART_PX
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF3D3A55") }
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            return out
        }
    }
}
