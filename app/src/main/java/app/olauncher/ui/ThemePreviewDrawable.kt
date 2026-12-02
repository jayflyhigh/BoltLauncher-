package app.olauncher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import app.olauncher.R
import app.olauncher.data.Prefs
import kotlin.math.roundToInt

/** A search preview rendered with the candidate theme's surfaces, text and launcher icons. */
internal class ThemePreviewDrawable(context: Context, private val candidate: Prefs.LauncherTheme) : Drawable() {
    var transparency: Int = 0
        set(value) { field = value.coerceIn(0, 100); invalidateSelf() }
    var showBackdrop = true
    private val iosSpotlight = candidate == Prefs.LauncherTheme.IOS_SPOTLIGHT
    private val nothingUi = candidate == Prefs.LauncherTheme.NOTHING_UI
    private val windows95 = candidate == Prefs.LauncherTheme.WINDOWS_95
    private val isOcarinaPreview = candidate == Prefs.LauncherTheme.OCARINA
    private val prefs = Prefs(context)
    private val theme = context.resources.newTheme().apply {
        applyStyle(R.style.AppTheme, true)
        val overlay = prefs.overlayFor(candidate)
        if (overlay != 0) applyStyle(overlay, true)
    }
    private val wallpaper = WallpaperThemeColors.forTheme(prefs, candidate)
    private val density = context.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val panel = wallpaper?.panel ?: color(R.attr.boltPanelColor)
    private val panelEnd = wallpaper?.panelEnd ?: color(R.attr.boltPanelEndColor, panel)
    private val outline = wallpaper?.outline ?: color(R.attr.boltPanelOutlineColor)
    private val row = wallpaper?.row ?: color(R.attr.boltRowColor)
    private val rowEnd = wallpaper?.row ?: color(R.attr.boltRowBottomColor, row)
    private val selected = wallpaper?.accent ?: color(R.attr.boltSelectedRowColor)
    private val selectedEnd = wallpaper?.accent ?: color(R.attr.boltSelectedRowEndColor, selected)
    private val selectedOutline = wallpaper?.accent ?: color(R.attr.boltSelectedRowOutlineColor)
    private val secondary = color(R.attr.boltResultSecondaryColor, color(R.attr.boltResultTextColor))
    private val dock = wallpaper?.dock ?: color(R.attr.boltDockColor)
    private val dockTop = ColorUtils.compositeColors(color(R.attr.boltDockTopColor), dock)
    private val cursor = wallpaper?.accent ?: color(R.attr.boltSearchCursorColor)
    private val text = color(R.attr.boltResultTextColor)
    private val selectedText = if (wallpaper != null) Color.BLACK else color(R.attr.boltSelectedRowTextColor)
    private val previewTypeface = TypedValue().let { value ->
        if (theme.resolveAttribute(R.attr.mainFontFamily, value, true)) {
            Typeface.create(value.string?.toString(), Typeface.NORMAL)
        } else Typeface.DEFAULT
    }
    private val selectedTypeface = Typeface.create(previewTypeface, Typeface.BOLD)
    private val panelRadius = dimension(R.attr.boltPanelCornerRadius, 13f)
    private val selectedRadius = dimension(R.attr.boltSelectedRowCornerRadius, 9f)
    private val panelFill = gradient(panel, panelEnd, 0f, 280f, horizontal = true)
    private val rowFill = gradient(row, rowEnd, 15f, 48f)
    private val selectionFill = gradient(selected, selectedEnd, 8f, 272f, horizontal = true)
    private val dockFill = gradient(dockTop, dock, 105f, 139f)
    private val backdrop = LinearGradient(
        0f, 0f, 280f, 152f, 0xFF4C626E.toInt(), 0xFF18212B.toInt(), Shader.TileMode.CLAMP,
    )
    private val search = icon(context, R.drawable.dock_search, 20, 113, 40, 133)
        ?.apply { if (!iosSpotlight && !nothingUi && !windows95) setTint(secondary) }
    private val resultIcon = icon(context, R.drawable.dock_settings, 22, 22, 41, 41)
        ?.apply { if (!iosSpotlight && !nothingUi && !windows95) setTint(text) }
    private val matchIcon = icon(context, R.drawable.dock_settings, 22, 66, 41, 85)
        ?.apply { if (!iosSpotlight && !nothingUi && !windows95) setTint(selectedText) }
    private val enterArrow = Path().apply {
        moveTo(256f, 71f)
        lineTo(256f, 79f)
        lineTo(246f, 79f)
        moveTo(249f, 76f)
        lineTo(246f, 79f)
        lineTo(249f, 82f)
    }
    private val paperRule = ContextCompat.getColor(context, R.color.bolt_notebook_rule)
    private val palmPilot = candidate == Prefs.LauncherTheme.PALM_PILOT
    private val ocarina = candidate == Prefs.LauncherTheme.OCARINA
    private val paperNotebook = candidate == Prefs.LauncherTheme.PAPER_NOTEBOOK
    private val orchard = if (candidate == Prefs.LauncherTheme.COZY_QUEST) {
        ContextCompat.getDrawable(context, R.drawable.bolt_cozy_orchard)?.apply { setBounds(0, 0, 280, 152) }
    } else null
    private val panelClip = Path().apply {
        addRoundRect(0f, 0f, 280f, 152f, panelRadius, panelRadius, Path.Direction.CW)
    }
    private val web = icon(
        context,
        when (candidate) {
            Prefs.LauncherTheme.LIQUID_GLASS -> R.drawable.liquid_glass_web
            Prefs.LauncherTheme.WINDOWS_XP -> R.drawable.xp_web
            else -> R.drawable.dock_web
        },
        201, 112, 222, 133,
    ).apply {
        if (!iosSpotlight && !nothingUi && !windows95 && candidate != Prefs.LauncherTheme.MATERIAL_EXPRESSIVE && candidate != Prefs.LauncherTheme.NEO_BRUTALISM && candidate != Prefs.LauncherTheme.BLOCKBUSTER && candidate != Prefs.LauncherTheme.LIQUID_GLASS && candidate != Prefs.LauncherTheme.WINDOWS_XP) {
            this?.setTint(wallpaper?.accent ?: color(R.attr.boltResultActionColor))
        }
    }
    private val thunder = icon(
        context,
        when (candidate) {
            Prefs.LauncherTheme.COZY_QUEST -> R.drawable.bolt_cozy_lightning
            Prefs.LauncherTheme.E_INK -> R.drawable.bolt_eink_lightning
            Prefs.LauncherTheme.LIQUID_GLASS -> R.drawable.liquid_glass_bolt
            Prefs.LauncherTheme.SEATTLE_SEAHAWKS -> R.drawable.seahawks_logo
            Prefs.LauncherTheme.OCARINA -> R.drawable.bolt_search_lightning
            Prefs.LauncherTheme.WINDOWS_XP -> R.drawable.xp_lightning
            else -> R.drawable.bolt_search_lightning
        },
        235, 109, 262, 136,
    ).apply {
        val tint = when (candidate) {
            Prefs.LauncherTheme.DEFAULT, Prefs.LauncherTheme.WALLPAPER -> wallpaper?.accent ?: Color.WHITE
            Prefs.LauncherTheme.E_INK, Prefs.LauncherTheme.PALM_PILOT, Prefs.LauncherTheme.PAPER_NOTEBOOK, Prefs.LauncherTheme.OCARINA -> text
            Prefs.LauncherTheme.WII_U -> color(R.attr.boltIconTileGlyphColor)
            else -> null
        }
        if (tint != null) this?.setTint(tint)
    }
    private val normalLabel = previewLabel(context.getString(R.string.bolt_palette_preview_normal_result), 200f)
    private val selectedLabel = previewLabel(
        context.getString(R.string.bolt_theme_preview_selected_result), 180f, selectedTypeface,
    )
    private val searchLabel = previewLabel(context.getString(R.string.bolt_palette_preview_search), 143f)

    override fun getIntrinsicWidth() = (280 * density).roundToInt()
    override fun getIntrinsicHeight() = (152 * density).roundToInt()

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val save = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 280f, bounds.height() / 152f)
        canvas.clipPath(panelClip)
        if (orchard == null) {
            if (showBackdrop) fill(canvas, 0f, 0f, 280f, 152f, panelRadius, Color.WHITE, backdrop)
            fill(canvas, 0f, 0f, 280f, 152f, panelRadius, panel, panelFill, surface = true)
        } else {
            if (showBackdrop) orchard.draw(canvas)
            fill(canvas, 4f, 5f, 276f, 147f, panelRadius, panel, panelFill, surface = true)
        }
        if (nothingUi) {
            paint.color = 0xFFEB4141.toInt()
            for (x in 238..264 step 5) canvas.drawCircle(x.toFloat(), 7f, 1.2f, paint)
        }
        if (paperNotebook) {
            paint.color = paperRule
            for (y in 16..96 step 10) canvas.drawLine(8f, y.toFloat(), 272f, y.toFloat(), paint)
        }
        fill(canvas, 10f, 14f, 270f, 49f, if (windows95) 0f else if (palmPilot) 2f else 9f, row, rowFill, surface = true)
        fill(canvas, 10f, 55f, 270f, 95f, selectedRadius, selected, selectionFill, surface = true)
        outline(canvas, 10.5f, 55.5f, 269.5f, 94.5f, selectedRadius, selectedOutline)
        fill(canvas, 17f, 17f, 46f, 46f, if (windows95) 0f else if (palmPilot) 2f else if (ocarina) 6f else 7f, ColorUtils.setAlphaComponent(text, 20))
        fill(canvas, 17f, 61f, 46f, 90f, if (windows95) 0f else if (palmPilot) 2f else 7f, ColorUtils.setAlphaComponent(selectedText, 28))
        resultIcon?.draw(canvas)
        matchIcon?.draw(canvas)
        label(canvas, normalLabel, 54f, 37f, text)
        label(canvas, selectedLabel, 54f, 80f, selectedText, selectedTypeface)
        paint.color = selectedText
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        canvas.drawPath(enterArrow, paint)
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 1f

        paint.color = outline
        canvas.drawLine(12f, 100f, 268f, 100f, paint)
        fill(canvas, 10f, 106f, 270f, 140f, if (windows95) 0f else if (palmPilot) 2f else 9f, dock, dockFill, surface = true)
        outline(canvas, 10.5f, 106.5f, 269.5f, 139.5f, if (windows95) 0f else if (palmPilot) 2f else 9f, outline)
        search?.draw(canvas)
        val cursorLeft = 51f + label(canvas, searchLabel, 46f, 128f, text)
        fill(canvas, cursorLeft, 113f, cursorLeft + 1.5f, 131f, 0f, cursor)
        paint.color = outline
        canvas.drawLine(229f, 113f, 229f, 133f, paint)
        web?.draw(canvas)
        thunder?.draw(canvas)
        outline(canvas, 0.5f, 0.5f, 279.5f, 151.5f, panelRadius, outline)
        canvas.restoreToCount(save)
    }

    private fun label(
        canvas: Canvas, label: String, x: Float, baseline: Float, color: Int, typeface: Typeface = previewTypeface,
    ): Float {
        paint.color = color
        paint.typeface = typeface
        paint.textSize = 15f
        canvas.drawText(label, x, baseline, paint)
        return paint.measureText(label)
    }

    private fun previewLabel(label: String, maxWidth: Float, typeface: Typeface = previewTypeface): String {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 15f
        }
        return TextUtils.ellipsize(label, textPaint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private fun fill(
        canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float,
        radius: Float, color: Int, shader: Shader? = null, surface: Boolean = false,
    ) {
        paint.color = if (shader == null) color else Color.WHITE
        paint.shader = shader
        if (surface) paint.alpha = paint.alpha * (100 - transparency) / 100
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint)
        paint.shader = null
    }

    private fun outline(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        fill(canvas, left, top, right, bottom, radius, color)
        paint.style = Paint.Style.FILL
    }

    private fun color(attr: Int, fallback: Int = Color.TRANSPARENT): Int {
        val value = TypedValue()
        return if (theme.resolveAttribute(attr, value, true) && value.data != 0) value.data else fallback
    }

    private fun dimension(attr: Int, fallback: Float): Float {
        val value = TypedValue()
        return if (theme.resolveAttribute(attr, value, true)) {
            value.getDimension(theme.resources.displayMetrics) / density
        } else fallback
    }

    private fun gradient(start: Int, end: Int, from: Float, to: Float, horizontal: Boolean = false): Shader? =
        when {
            end == start -> null
            horizontal -> LinearGradient(from, 0f, to, 0f, start, end, Shader.TileMode.CLAMP)
            else -> LinearGradient(0f, from, 0f, to, start, end, Shader.TileMode.CLAMP)
        }

    private fun icon(context: Context, resource: Int, left: Int, top: Int, right: Int, bottom: Int) =
        (if (isOcarinaPreview) OcarinaIconDrawable(context, resource, right - left)
        else if (iosSpotlight) IosSpotlightIconDrawable(context, resource, right - left)
        else if (nothingUi) NothingUiIconDrawable(context, resource, right - left)
        else if (windows95) Windows95IconDrawable(context, resource, right - left)
        else if (candidate == Prefs.LauncherTheme.MATERIAL_EXPRESSIVE) MaterialExpressiveIconDrawable(context, resource, right - left)
        else if (candidate == Prefs.LauncherTheme.NEO_BRUTALISM) NeoBrutalismIconDrawable(context, resource, right - left)
        else if (candidate == Prefs.LauncherTheme.BLOCKBUSTER) BlockbusterIconDrawable(context, resource, right - left)
        else ContextCompat.getDrawable(context, resource)?.mutate())?.apply { setBounds(left, top, right, bottom) }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
