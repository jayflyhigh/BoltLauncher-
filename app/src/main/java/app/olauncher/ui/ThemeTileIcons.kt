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
    val tile = context.themeTileIcon(icon, sizeDp = 36, appAction = true) ?: return
    val padding = (2 * resources.displayMetrics.density).roundToInt()
    setPadding(padding, 0, padding, 0)
    setImageDrawable(tile)
}

internal fun AppCompatButton.setThemeTileIcon(@DrawableRes icon: Int) {
    val tile = context.themeTileIcon(icon) ?: return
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
        paint.color = 0xFF17251C.toInt()
        canvas.drawCircle(16f, 17f, 15f, paint)
        paint.color = 0xFF9C793B.toInt()
        canvas.drawCircle(16f, 15.5f, 14.5f, paint)
        paint.color = 0xFFF5D98A.toInt()
        canvas.drawCircle(16f, 15f, 13f, paint)
        paint.shader = android.graphics.LinearGradient(0f, 3f, 0f, 28f, top, bottom, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawCircle(16f, 15.5f, 11.8f, paint)
        paint.shader = null
        paint.color = 0x55FFFFFF
        canvas.drawOval(8f, 5f, 24f, 11f, paint)
        when {
            name.contains("lightning") || name.contains("thunder") -> {
                // Three golden triangles, like a sacred inventory emblem.
                paint.color = 0xFFFFE6A0.toInt()
                for ((x, y) in arrayOf(16f to 7f, 11.5f to 15f, 20.5f to 15f)) {
                    val triangle = android.graphics.Path().apply {
                        moveTo(x, y); lineTo(x - 4.5f, y + 8f); lineTo(x + 4.5f, y + 8f); close()
                    }
                    canvas.drawPath(triangle, paint)
                }
            }
            else -> {
                glyph?.let {
                    DrawableCompat.setTint(it, 0xFF243021.toInt())
                    it.setBounds(8, 8, 24, 24)
                    it.draw(canvas)
                    DrawableCompat.setTint(it, 0xFFFFF1C7.toInt())
                    it.setBounds(8, 7, 24, 23)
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
