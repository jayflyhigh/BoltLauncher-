package app.olauncher.ui

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageButton
import androidx.core.graphics.drawable.DrawableCompat
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.helper.getColorFromAttr
import kotlin.math.roundToInt

internal fun AppCompatImageButton.setThemeTileIcon(@DrawableRes icon: Int, compact: Boolean = false) {
    if (Prefs(context).launcherTheme == Prefs.LauncherTheme.BLOCKBUSTER) {
        imageTintList = null
        setPadding(0, 0, 0, 0)
        scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
        setImageDrawable(BlockbusterIconDrawable(context, icon, ((if (compact) 28f else 32f) * resources.displayMetrics.density).roundToInt()))
        return
    }
    if (Prefs(context).launcherTheme == Prefs.LauncherTheme.OCARINA) {
        val size = ((if (compact) 24f else 30f) * resources.displayMetrics.density).roundToInt()
        imageTintList = null
        setPadding(0, 0, 0, 0)
        scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
        setImageDrawable(OcarinaIconDrawable(context, icon, size))
        return
    }
    val glassShortcut = compact && Prefs(context).launcherTheme == Prefs.LauncherTheme.LIQUID_GLASS
    val smallTile = compact && !glassShortcut
    val tile = context.themeTileIcon(icon, if (smallTile) 24 else 32, glassShortcut) ?: return
    val density = resources.displayMetrics.density
    val padding = ((if (smallTile) 8f else 4f) * density).roundToInt()
    setPadding(padding, 0, padding, 0)
    scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
    setImageDrawable(tile)
}

internal fun AppCompatImageButton.setAppActionTileIcon(@DrawableRes icon: Int) {
    if (Prefs(context).launcherTheme == Prefs.LauncherTheme.OCARINA || Prefs(context).launcherTheme == Prefs.LauncherTheme.BLOCKBUSTER) {
        setThemeTileIcon(icon)
        return
    }
    val tile = context.themeTileIcon(icon, sizeDp = 36, appAction = true) ?: return
    val padding = (2 * resources.displayMetrics.density).roundToInt()
    setPadding(padding, 0, padding, 0)
    setImageDrawable(tile)
}

internal fun AppCompatButton.setThemeTileIcon(@DrawableRes icon: Int) {
    val tile = context.themeTileIcon(icon, sizeDp = if (Prefs(context).launcherTheme == Prefs.LauncherTheme.OCARINA) 30 else 32) ?: return
    setCompoundDrawablesRelativeWithIntrinsicBounds(tile, null, null, null)
}

private fun Context.themeTileIcon(
    @DrawableRes icon: Int,
    sizeDp: Int = 32,
    glassShortcut: Boolean = false,
    appAction: Boolean = false,
): Drawable? {
    val prefs = Prefs(this)
    val density = resources.displayMetrics.density
    val size = (sizeDp * density).roundToInt()
    if (prefs.launcherTheme == Prefs.LauncherTheme.BLOCKBUSTER) return BlockbusterIconDrawable(this, icon, size)
    if (prefs.launcherTheme == Prefs.LauncherTheme.OCARINA) {
        return OcarinaIconDrawable(this, icon, size)
    }
    val glyph = AppCompatResources.getDrawable(this, icon)?.mutate() ?: return null
    val inset = if (appAction) 3f / sizeDp else 0.125f
    val glassFrame = if (prefs.launcherTheme == Prefs.LauncherTheme.LIQUID_GLASS) {
        val frame = if (glassShortcut) R.drawable.liquid_glass_shortcut_frame else R.drawable.liquid_glass_icon_frame
        AppCompatResources.getDrawable(this, frame)?.mutate() as? GradientDrawable
    } else null
    val tile = (glassFrame ?: GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            getColorFromAttr(R.attr.boltIconTileTopColor),
            getColorFromAttr(R.attr.boltIconTileBottomColor),
        ),
    ).apply {
        cornerRadius = when (prefs.launcherTheme) {
            Prefs.LauncherTheme.PALM_PILOT -> 2f
            Prefs.LauncherTheme.OCARINA -> 7f
            else -> 9f
        } * density
        setStroke(density.roundToInt().coerceAtLeast(1), getColorFromAttr(R.attr.boltIconTileOutlineColor))
    }).apply { setSize(size, size) }
    // Glyph tint stays on the vector when AppCompat clears the image's color filter.
    DrawableCompat.setTint(glyph, getColorFromAttr(R.attr.boltIconTileGlyphColor))
    // Share the frame's bounds so a resized tile also scales its glyph inset.
    return LayerDrawable(arrayOf(tile, if (android.os.Build.VERSION.SDK_INT >= 26) InsetDrawable(glyph, inset) else InsetDrawable(glyph, (size * inset).roundToInt()))).apply {
        paddingMode = LayerDrawable.PADDING_MODE_STACK
        setLayerSize(1, 0, 0)
        setLayerGravity(1, Gravity.FILL)
    }
}

/** N64 inventory-inspired medallions with individually colored, readable action glyphs. */
internal class OcarinaIconDrawable(
    context: Context,
    icon: Int,
    private val size: Int,
) : Drawable() {
    private val glyph = AppCompatResources.getDrawable(context, icon)?.mutate()
    private val name = context.resources.getResourceEntryName(icon)
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val blue = name.contains("search") || name.contains("web") || name.contains("message")
    private val red = name.contains("delete") || name.contains("uninstall") || name.contains("close")
    private val green = name.contains("call") || name.contains("whatsapp") || name.contains("contact")
    private val top = when {
        red -> 0xFFC95A42.toInt()
        blue -> 0xFF609AD1.toInt()
        green -> 0xFF77A65B.toInt()
        else -> 0xFFD8B65A.toInt()
    }
    private val bottom = when {
        red -> 0xFF702D25.toInt()
        blue -> 0xFF244B83.toInt()
        green -> 0xFF285239.toInt()
        else -> 0xFF8D6227.toInt()
    }
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: android.graphics.Canvas) {
        if (bounds.isEmpty) return
        val saved = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 32f, bounds.height() / 32f)
        // A thin inventory rim leaves nearly the entire tile available to the symbol.
        paint.color = 0xFF9C793B.toInt()
        canvas.drawRoundRect(0.5f, 0.5f, 31.5f, 31.5f, 5f, 5f, paint)
        paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, 32f, top, bottom, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRoundRect(1.5f, 1.5f, 30.5f, 30.5f, 4f, 4f, paint)
        paint.shader = null
        when {
            name.contains("lightning") || name.contains("thunder") -> {
                // Three golden triangles, like a sacred inventory emblem.
                paint.color = 0xFFFFE6A0.toInt()
                for ((x, y) in arrayOf(16f to 2.5f, 9f to 14.5f, 23f to 14.5f)) {
                    val triangle = android.graphics.Path().apply {
                        moveTo(x, y); lineTo(x - 7f, y + 12f); lineTo(x + 7f, y + 12f); close()
                    }
                    canvas.drawPath(triangle, paint)
                }
            }
            else -> {
                glyph?.let {
                    DrawableCompat.setTint(it, 0xFF243021.toInt())
                    it.setBounds(2, 3, 30, 31)
                    it.draw(canvas)
                    DrawableCompat.setTint(it, 0xFFFFF1C7.toInt())
                    it.setBounds(2, 2, 30, 30)
                    it.draw(canvas)
                }
            }
        }
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

/** Bold VHS cover art: full-size silhouettes instead of miniature ticket artwork. */
internal class BlockbusterIconDrawable(context: Context, icon: Int, private val size: Int) : Drawable() {
    private val glyph = AppCompatResources.getDrawable(context, icon)?.mutate()
    private val name = context.resources.getResourceEntryName(icon)
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val blue = 0xFF08266C.toInt()
    private val yellow = 0xFFFFD526.toInt()
    private val white = 0xFFFFFFFF.toInt()
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: android.graphics.Canvas) {
        if (bounds.isEmpty) return
        val saved = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 32f, bounds.height() / 32f)
        paint.style = android.graphics.Paint.Style.FILL
        // A blue VHS rental case with a thin yellow edge, no tiny interior decoration.
        if (name != "dock_web") {
            paint.color = yellow
            canvas.drawRoundRect(1f, 1f, 31f, 31f, 4f, 4f, paint)
            paint.color = blue
            canvas.drawRoundRect(2.5f, 2.5f, 29.5f, 29.5f, 3f, 3f, paint)
        }
        paint.color = yellow
        when {
            name.contains("lightning") || name.contains("thunder") -> {
                canvas.drawRoundRect(4.5f, 8f, 27.5f, 24f, 2.5f, 2.5f, paint)
                paint.color = blue
                canvas.drawRoundRect(7f, 10f, 25f, 17f, 2f, 2f, paint)
                paint.color = white
                canvas.drawCircle(10.5f, 13.5f, 2.5f, paint)
                canvas.drawCircle(21.5f, 13.5f, 2.5f, paint)
                paint.color = blue
                val play = android.graphics.Path().apply {
                    moveTo(13f, 18f); lineTo(20f, 21f); lineTo(13f, 24f); close()
                }
                canvas.drawPath(play, paint)
            }
            name == "dock_search" -> {
                // Oversized magnifier on a movie-cover sleeve.
                canvas.drawRoundRect(5f, 5f, 22f, 26f, 2f, 2f, paint)
                paint.color = blue
                canvas.drawRect(8f, 8f, 19f, 11f, paint)
                paint.color = white
                paint.strokeWidth = 3.5f
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                canvas.drawLine(22f, 21f, 27f, 26f, paint)
                canvas.drawCircle(17.5f, 16.5f, 8f, paint)
                paint.color = blue
                canvas.drawCircle(17.5f, 16.5f, 4.5f, paint)
            }
            name == "dock_web" -> {
                // Large retro television screen with a simple globe.
                paint.strokeWidth = 2f
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                canvas.drawLine(10f, 2f, 16f, 7f, paint)
                canvas.drawLine(22f, 2f, 16f, 7f, paint)
                canvas.drawRoundRect(2f, 7f, 30f, 28f, 5f, 5f, paint)
                paint.color = blue
                canvas.drawRoundRect(4.5f, 9.5f, 27.5f, 25.5f, 3f, 3f, paint)
                paint.color = white
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = 1.8f
                canvas.drawCircle(16f, 17.5f, 6f, paint)
                canvas.drawOval(13f, 11.5f, 19f, 23.5f, paint)
                canvas.drawLine(10f, 17.5f, 22f, 17.5f, paint)
                paint.style = android.graphics.Paint.Style.FILL
            }
            else -> {
                glyph?.let {
                    DrawableCompat.setTint(it, yellow)
                    it.setBounds(3, 3, 29, 29)
                    it.draw(canvas)
                }
            }
        }
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha; glyph?.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
