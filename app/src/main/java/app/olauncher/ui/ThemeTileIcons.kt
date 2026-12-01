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
        setImageDrawable(BlockbusterIconDrawable(context, icon, ((if (compact) 26f else 32f) * resources.displayMetrics.density).roundToInt()))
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

/** Rental ticket frames and a VHS play key, with familiar action symbols retained. */
internal class BlockbusterIconDrawable(context: Context, icon: Int, private val size: Int) : Drawable() {
    private val glyph = AppCompatResources.getDrawable(context, icon)?.mutate()
    private val name = context.resources.getResourceEntryName(icon)
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: android.graphics.Canvas) {
        if (bounds.isEmpty) return
        val saved = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 32f, bounds.height() / 32f)
        val ticket = android.graphics.Path().apply {
            moveTo(2f, 5f); lineTo(30f, 5f); lineTo(30f, 12f)
            quadTo(24f, 16f, 30f, 20f); lineTo(30f, 27f)
            lineTo(2f, 27f); lineTo(2f, 20f); quadTo(8f, 16f, 2f, 12f); close()
        }
        paint.color = 0xFFFFD526.toInt()
        canvas.drawPath(ticket, paint)
        paint.color = 0xFF08266C.toInt()
        if (name.contains("lightning") || name.contains("thunder")) {
            canvas.drawRoundRect(6f, 9f, 26f, 23f, 2f, 2f, paint)
            paint.color = 0xFFFFD526.toInt()
            canvas.drawCircle(10f, 13f, 2f, paint)
            canvas.drawCircle(22f, 13f, 2f, paint)
            val play = android.graphics.Path().apply {
                moveTo(14f, 12f); lineTo(21f, 16f); lineTo(14f, 20f); close()
            }
            canvas.drawPath(play, paint)
        } else if (name == "dock_search") {
            // Video-store shelf: three VHS spines and a magnifier.
            canvas.drawRect(6f, 8f, 10f, 23f, paint)
            canvas.drawRect(11f, 8f, 15f, 23f, paint)
            canvas.drawRect(16f, 8f, 20f, 23f, paint)
            paint.color = 0xFFFFD526.toInt()
            for (x in listOf(7f, 12f, 17f)) canvas.drawRect(x, 11f, x + 2f, 15f, paint)
            paint.color = 0xFF08266C.toInt()
            canvas.drawCircle(22f, 18f, 6f, paint)
            paint.color = 0xFFFFD526.toInt()
            canvas.drawCircle(22f, 18f, 3.5f, paint)
            paint.color = 0xFF08266C.toInt()
            paint.strokeWidth = 3f
            canvas.drawLine(25f, 22f, 29f, 26f, paint)
        } else if (name == "dock_web") {
            // CRT television with antenna and a globe on the screen.
            paint.strokeWidth = 1.8f
            canvas.drawLine(11f, 5f, 16f, 10f, paint)
            canvas.drawLine(21f, 5f, 16f, 10f, paint)
            canvas.drawRoundRect(5f, 9f, 27f, 24f, 3f, 3f, paint)
            paint.color = 0xFFFFD526.toInt()
            canvas.drawRoundRect(7f, 11f, 22f, 22f, 2f, 2f, paint)
            canvas.drawCircle(24.5f, 13f, 1f, paint)
            canvas.drawCircle(24.5f, 17f, 1f, paint)
            paint.color = 0xFF08266C.toInt()
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawCircle(14.5f, 16.5f, 4.5f, paint)
            canvas.drawOval(12.5f, 12f, 16.5f, 21f, paint)
            canvas.drawLine(10f, 16.5f, 19f, 16.5f, paint)
            paint.style = android.graphics.Paint.Style.FILL
        } else {
            glyph?.let {
                DrawableCompat.setTint(it, 0xFF08266C.toInt())
                it.setBounds(7, 7, 25, 25)
                it.draw(canvas)
            }
        }
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha; glyph?.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
