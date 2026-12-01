package app.olauncher.ui

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import app.olauncher.R
import app.olauncher.data.Prefs
import java.io.File

/** Two full-height previews; changes are local until the user confirms. */
internal class TransparencyEditor(context: Context, private val prefs: Prefs) : LinearLayout(context) {
    private val density = resources.displayMetrics.density
    private fun dp(value: Int) = (value * density + 0.5f).toInt()
    private val wallpaperManager = WallpaperManager.getInstance(context)
    // Android may deny wallpaper reads even on older versions; never request broad storage access.
    @android.annotation.SuppressLint("MissingPermission")
    private fun readWallpaper(): Drawable? = runCatching {
        @Suppress("DEPRECATION")
        wallpaperManager.drawable
    }.getOrNull()
    private val wallpaper = readWallpaper()
    private val cached: Bitmap? = if (wallpaper == null) runCatching {
        val id = wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        BitmapFactory.decodeFile(File(context.cacheDir, "transparency-wallpaper-$id.jpg").path)
    }.getOrNull() else null
    private val fallback = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
        runCatching {
            wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        }.getOrNull() ?: Color.DKGRAY
    } else Color.DKGRAY
    private val home = PhonePreview(false)
    private val search = PhonePreview(true)
    private val amount = TextView(context)
    private val slider = SeekBar(context)
    var transparency = prefs.themeTransparency
        private set

    init {
        orientation = VERTICAL
        setPadding(dp(16), dp(8), dp(16), dp(12))
        val previews = LinearLayout(context).apply { orientation = HORIZONTAL }
        listOf(home to R.string.bolt_transparency_home, search to R.string.bolt_transparency_search).forEach { (preview, label) ->
            val column = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(TextView(context).apply { setText(label); gravity = Gravity.CENTER })
                addView(preview, LayoutParams(LayoutParams.MATCH_PARENT, dp(240)))
            }
            previews.addView(column, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(3); marginEnd = dp(3)
            })
        }
        addView(previews, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        if (wallpaper == null && cached == null) addView(TextView(context).apply {
            setText(R.string.bolt_transparency_wallpaper_unavailable)
            textSize = 12f
        })
        amount.gravity = Gravity.CENTER
        addView(amount)
        slider.max = 100
        slider.progress = transparency
        addView(slider, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                transparency = progress
                refresh()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        refresh()
    }

    fun reset() { slider.progress = 0 }
    private fun refresh() {
        amount.text = context.getString(R.string.bolt_transparency_percent, transparency)
        home.invalidate()
        search.invalidate()
    }

    private inner class PhonePreview(private val expanded: Boolean) : View(context) {
        private val panel = ThemePreviewDrawable(context, prefs.launcherTheme).apply { showBackdrop = false }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val metrics = resources.displayMetrics
            val ratio = metrics.widthPixels.toFloat() / metrics.heightPixels.coerceAtLeast(1)
            val w = minOf(width.toFloat(), height * ratio)
            val h = minOf(height.toFloat(), w / ratio)
            val left = (width - w) / 2
            val top = (height - h) / 2
            val save = canvas.save()
            canvas.translate(left, top)
            canvas.clipRect(0f, 0f, w, h)
            canvas.drawColor(fallback)
            if (wallpaper != null) {
                val iw = wallpaper.intrinsicWidth.coerceAtLeast(1)
                val ih = wallpaper.intrinsicHeight.coerceAtLeast(1)
                val scale = maxOf(w / iw, h / ih)
                val dw = iw * scale; val dh = ih * scale
                wallpaper.setBounds(((w-dw)/2).toInt(), ((h-dh)/2).toInt(),
                    ((w+dw)/2).toInt(), ((h+dh)/2).toInt())
                wallpaper.draw(canvas)
            } else cached?.let { bitmap ->
                val scale = maxOf(w / bitmap.width, h / bitmap.height)
                val dw = bitmap.width * scale; val dh = bitmap.height * scale
                canvas.drawBitmap(bitmap, null, RectF((w-dw)/2,(h-dh)/2,(w+dw)/2,(h+dh)/2), paint)
            }
            val keyboardHeight = if (expanded) h * 0.32f else 0f
            val bottom = h - keyboardHeight - w * 0.035f
            val panelWidth = w * 0.94f
            val panelHeight = panelWidth * 152f / 280f
            val panelTop = bottom - panelHeight
            panel.transparency = transparency
            panel.setBounds((w*0.03f).toInt(), panelTop.toInt(), (w*0.97f).toInt(), bottom.toInt())
            val clip = canvas.save()
            if (!expanded) canvas.clipRect(0f, panelTop + panelHeight * 100f / 152f, w, bottom)
            panel.draw(canvas)
            canvas.restoreToCount(clip)
            if (expanded) {
                paint.color = 0xDD202124.toInt()
                canvas.drawRect(0f, h-keyboardHeight, w, h, paint)
                val keys = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
                keys.forEachIndexed { row, line ->
                    val kw = w / 10.5f
                    val kh = keyboardHeight / 4.5f
                    val start = (w - line.length * kw) / 2
                    line.forEachIndexed { col, char ->
                        val x = start + col * kw
                        val y = h-keyboardHeight + row * kh + kh * 0.15f
                        paint.color = 0xFF55565A.toInt()
                        canvas.drawRoundRect(x+1,y,x+kw-1,y+kh-2,2f,2f,paint)
                        paint.color = Color.WHITE
                        paint.textSize = kw * 0.45f
                        paint.textAlign = Paint.Align.CENTER
                        canvas.drawText(char.toString(),x+kw/2,y+kh*0.63f,paint)
                    }
                }
                paint.color = 0xFF55565A.toInt()
                canvas.drawRoundRect(w*0.24f,h-keyboardHeight*0.22f,w*0.76f,h-keyboardHeight*0.05f,3f,3f,paint)
            }
            canvas.restoreToCount(save)
        }
    }

    companion object {
        fun cacheWallpaper(context: Context, bitmap: Bitmap, id: Int) {
            runCatching {
                context.cacheDir.listFiles()?.filter { it.name.startsWith("transparency-wallpaper-") }?.forEach { it.delete() }
                val scale = minOf(1f, 720f / bitmap.width)
                val small = Bitmap.createScaledBitmap(bitmap, (bitmap.width*scale).toInt().coerceAtLeast(1),
                    (bitmap.height*scale).toInt().coerceAtLeast(1), true)
                File(context.cacheDir, "transparency-wallpaper-$id.jpg").outputStream().use {
                    small.compress(Bitmap.CompressFormat.JPEG, 90, it)
                }
                if (small !== bitmap) small.recycle()
            }
        }
    }
}
