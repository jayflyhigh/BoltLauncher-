package app.olauncher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import app.olauncher.helper.getColorFromAttr
import app.olauncher.R

/** Bottom-aligns the measured content and animates the outline without relaying out rows. */
class SearchPanelLayout(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private lateinit var results: DockResultsView
    private lateinit var calculator: View
    private lateinit var rename: View
    private lateinit var status: View
    private lateinit var moveModeHint: View
    private lateinit var dock: View

    private val themePrefs = app.olauncher.data.Prefs(context)
    private var surfaceOpacity = (255 * (100 - themePrefs.themeTransparency) / 100)

    fun setTransparencyPreview(percent: Int) {
        surfaceOpacity = 255 * (100 - percent.coerceIn(0, 100)) / 100
        invalidate()
    }
    private val wallpaperColors = WallpaperThemeColors.from(context)
    private val surface = wallpaperColors?.panel ?: context.getColorFromAttr(R.attr.boltPanelColor)
    private val surfaceEnd = wallpaperColors?.panelEnd ?: context.getColorFromAttr(R.attr.boltPanelEndColor)
    private var panelGradient: LinearGradient? = null
    private var glassDockTint: LinearGradient? = null
    private var glassRim: LinearGradient? = null
    private val outline = wallpaperColors?.outline ?: context.getColorFromAttr(R.attr.boltPanelOutlineColor)
    private val radius = context.obtainStyledAttributes(intArrayOf(R.attr.boltPanelCornerRadius)).let {
        try {
            it.getDimension(0, resources.getDimension(R.dimen.bolt_search_corner_radius))
        } finally {
            it.recycle()
        }
    }
    private val dockTopColor = context.getColorFromAttr(R.attr.boltDockTopColor)
    private var dockHighlight: LinearGradient? = null
    private var dockHighlightHeight = 0
    private val dockGap = resources.getDimensionPixelSize(R.dimen.bolt_result_dock_gap)
    private val rowInset = resources.getDimensionPixelSize(R.dimen.bolt_search_results_inset)
    private val windows95 = themePrefs.launcherTheme == app.olauncher.data.Prefs.LauncherTheme.WINDOWS_95
    private val neoBrutalism = themePrefs.launcherTheme == app.olauncher.data.Prefs.LauncherTheme.NEO_BRUTALISM
    private val stroke = resources.displayMetrics.density * (if (neoBrutalism) 2f else 1f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glassReflection = context.getColorFromAttr(R.attr.boltGlassReflectionColor)
    private val paperNotebook = app.olauncher.data.Prefs(context).launcherTheme ==
        app.olauncher.data.Prefs.LauncherTheme.PAPER_NOTEBOOK
    private val eInk = app.olauncher.data.Prefs(context).launcherTheme ==
        app.olauncher.data.Prefs.LauncherTheme.E_INK
    private val dockEdge = if (context.getColorFromAttr(R.attr.boltSmokedControlColor) != 0) {
        context.getColorFromAttr(R.attr.boltGlassTopEdgeColor)
    } else {
        outline
    }
    // Cache the gradients. The panel moves with the keyboard and changes height while typing.
    private val glassSheen = if (glassReflection != 0) {
        LinearGradient(0f, 0f, 240f * stroke, 64f * stroke,
            glassReflection, 0x00FFFFFF, Shader.TileMode.CLAMP)
    } else null
    private val glassEdge = if (glassSheen != null) {
        LinearGradient(0f, 0f, 0f, 52f * stroke,
            context.getColorFromAttr(R.attr.boltGlassTopEdgeColor), outline, Shader.TileMode.CLAMP)
    } else null
    private val glassGrain = if (glassSheen != null && surfaceEnd == 0) {
        val size = 64
        val random = kotlin.random.Random(0)
        val pixels = IntArray(size * size) {
            val tone = if (random.nextBoolean()) 255 else 0
            Color.argb(random.nextInt(12), tone, tone, tone)
        }
        val texture = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        BitmapShader(texture, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    } else null
    private val shape = Path()
    private val bounds = RectF()
    private val edgeBounds = RectF()
    private var animator: ValueAnimator? = null
    private var visibleHeight = 0f
    private var targetHeight = 0f
    private var resultsHeight = 0
    private var statusInPanel = false

    var statusIsResult = false
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    private var dockColor = wallpaperColors?.dock ?: context.getColorFromAttr(R.attr.boltDockColor)
    private var dividerAlpha = 255

    fun setDockAppearance(color: Int, thunderProgress: Float) {
        val alpha = ((1f - thunderProgress) * 255).toInt()
        if (dockColor == color && dividerAlpha == alpha) return
        dockColor = color
        dividerAlpha = alpha
        invalidate()
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        results = findViewById(R.id.recyclerView)
        calculator = findViewById(R.id.calculatorPad)
        rename = findViewById(R.id.appRename)
        status = findViewById(R.id.searchStatus)
        moveModeHint = findViewById(R.id.moveModeHint)
        dock = findViewById(R.id.dock)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        dock.measure(exactWidth, MeasureSpec.makeMeasureSpec(
            minOf(dock.layoutParams.height, height), MeasureSpec.EXACTLY
        ))
        var remaining = height - dock.measuredHeight
        statusInPanel = status.visibility == View.VISIBLE && statusIsResult
        val statusInset = if (statusInPanel) rowInset.coerceAtMost(width / 2) else 0
        val statusWidth = MeasureSpec.makeMeasureSpec(width - 2 * statusInset, MeasureSpec.EXACTLY)
        val statusGap = if (statusInPanel) dockGap.coerceAtMost(remaining) else 0
        val statusSpace = if (statusInPanel) (remaining - rowInset - statusGap).coerceAtLeast(0) else remaining
        val statusHeight = measureContent(status, statusWidth, statusSpace)
        remaining -= statusHeight + statusGap
        if (statusInPanel) remaining -= minOf(rowInset, remaining)
        remaining -= measureContent(rename, exactWidth, remaining)
        remaining -= measureContent(moveModeHint, exactWidth, remaining)
        val resultsSpace = if (calculator.visibility == View.VISIBLE || (results.adapter?.itemCount ?: 0) > 0) {
            (remaining - rowInset).coerceAtLeast(0)
        } else {
            0
        }
        val content = if (calculator.visibility == View.VISIBLE) calculator else results
        resultsHeight = measureContent(content, exactWidth, resultsSpace)
        setMeasuredDimension(width, height)
    }

    private fun measureContent(view: View, widthSpec: Int, available: Int): Int {
        if (view.visibility != View.VISIBLE) return 0
        view.measure(widthSpec, MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST))
        return view.measuredHeight
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (surfaceEnd != 0 && w > 0 && w != oldw) {
            val width = w.toFloat()
            panelGradient = LinearGradient(0f, 0f, width, 0f, surface, surfaceEnd, Shader.TileMode.CLAMP)
            glassDockTint = LinearGradient(0f, 0f, width, 0f, 0x004E9DEE, 0x6050BCD8, Shader.TileMode.CLAMP)
            glassRim = LinearGradient(
                0f, 0f, width, 36f * stroke,
                intArrayOf(0xE1E0F3FF.toInt(), 0x5681B7EE, 0xD0A4F4FF.toInt()),
                null, Shader.TileMode.CLAMP,
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val dockTop = height - dock.measuredHeight
        dock.layout(0, dockTop, width, height)
        if (dockTopColor != 0 && dock.measuredHeight != dockHighlightHeight) {
            dockHighlightHeight = dock.measuredHeight
            dockHighlight = if (dockHighlightHeight == 0) null else LinearGradient(
                0f, 0f, 0f, dock.measuredHeight * 0.45f,
                dockTopColor, dockTopColor and 0x00FFFFFF, Shader.TileMode.CLAMP,
            )
        }
        var edge = dockTop
        if (statusInPanel) {
            val inset = (width - status.measuredWidth) / 2
            val statusBottom = (edge - dockGap).coerceAtLeast(0)
            val statusTop = statusBottom - status.measuredHeight
            status.layout(inset, statusTop, width - inset, statusBottom)
            edge = (statusTop - rowInset).coerceAtLeast(0)
        }
        val content = if (calculator.visibility == View.VISIBLE) calculator else results
        content.layout(0, edge - resultsHeight, width, edge)
        edge -= resultsHeight
        if (resultsHeight > 0) edge -= rowInset
        updateHeight((height - edge).toFloat())
        if (!statusInPanel) edge = layoutAbove(status, edge)
        edge = layoutAbove(moveModeHint, edge)
        layoutAbove(rename, edge)
    }

    private fun layoutAbove(view: View, bottom: Int): Int {
        val top = if (view.visibility == View.VISIBLE) bottom - view.measuredHeight else bottom
        view.layout(0, top, width, bottom)
        return top
    }

    private fun updateHeight(target: Float) {
        if (target == targetHeight && visibleHeight <= height) return
        animator?.cancel()
        targetHeight = target
        val start = visibleHeight.coerceIn(dock.measuredHeight.toFloat(), height.toFloat())
        if (!isLaidOut || !LauncherMotion.isEnabled(context) || start == target) {
            visibleHeight = target
            invalidate()
            return
        }
        visibleHeight = start
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = when (themePrefs.launcherTheme) {
                app.olauncher.data.Prefs.LauncherTheme.IOS_SPOTLIGHT -> 290L
                app.olauncher.data.Prefs.LauncherTheme.NOTHING_UI -> 240L
                app.olauncher.data.Prefs.LauncherTheme.NEO_BRUTALISM -> 150L
                app.olauncher.data.Prefs.LauncherTheme.MATERIAL_EXPRESSIVE -> 320L
                app.olauncher.data.Prefs.LauncherTheme.OCARINA -> 280L
                else -> LauncherMotion.MODE_DURATION
            }
            interpolator = when (themePrefs.launcherTheme) {
                app.olauncher.data.Prefs.LauncherTheme.IOS_SPOTLIGHT -> android.view.animation.PathInterpolator(0.18f, 0.85f, 0.25f, 1f)
                app.olauncher.data.Prefs.LauncherTheme.NOTHING_UI -> android.view.animation.PathInterpolator(0.22f, 0f, 0.12f, 1f)
                app.olauncher.data.Prefs.LauncherTheme.NEO_BRUTALISM -> android.view.animation.DecelerateInterpolator(2f)
                app.olauncher.data.Prefs.LauncherTheme.MATERIAL_EXPRESSIVE -> android.view.animation.PathInterpolator(0.16f, 0.7f, 0.15f, 1f)
                else -> LauncherMotion.settle
            }
            addUpdateListener {
                visibleHeight = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (visibleHeight <= stroke || width <= stroke) return
        val panelTop = height - visibleHeight
        val dockTop = dock.top.toFloat()
        if (bounds.top != panelTop || bounds.right != width.toFloat() || bounds.bottom != height.toFloat()) {
            bounds.set(0f, panelTop, width.toFloat(), height.toFloat())
            shape.rewind()
            shape.addRoundRect(bounds, radius, radius, Path.Direction.CW)
            edgeBounds.set(bounds)
            edgeBounds.inset(stroke / 2f, stroke / 2f)
            if (glassEdge != null) edgeBounds.offset(0f, -edgeBounds.top)
        }
        val save = canvas.save()
        canvas.clipPath(shape)
        val surfaceLayer = if (surfaceOpacity < 255) canvas.saveLayerAlpha(bounds, surfaceOpacity) else -1
        if (panelTop < dockTop) {
            paint.color = if (panelGradient == null) surface else Color.WHITE
            paint.shader = panelGradient
            canvas.drawRect(0f, panelTop, width.toFloat(), dockTop, paint)
            paint.shader = null
            drawGlassSheen(canvas, panelTop, dockTop, 200)
        }
        paint.color = dockColor
        canvas.drawRect(0f, dockTop, width.toFloat(), height.toFloat(), paint)
        glassDockTint?.let { tint ->
            paint.color = Color.WHITE
            paint.alpha = dividerAlpha
            paint.shader = tint
            canvas.drawRect(0f, dockTop, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
        }
        dockHighlight?.let { highlight ->
            val highlightSave = canvas.save()
            canvas.translate(0f, dockTop)
            paint.shader = highlight
            paint.alpha = dividerAlpha
            canvas.drawRect(0f, 0f, width.toFloat(), height - dockTop, paint)
            paint.shader = null
            canvas.restoreToCount(highlightSave)
        }
        drawGlassSheen(canvas, dockTop, height.toFloat(), dividerAlpha)
        // In Thunder mode the transition from charcoal to yellow already separates the bar.
        if ((eInk || paperNotebook || dividerAlpha > 0) && (resultsHeight > 0 || statusInPanel)) {
            paint.color = if (paperNotebook) {
                androidx.core.graphics.ColorUtils.blendARGB(dockEdge, Color.BLACK, 1f - dividerAlpha / 255f)
            } else dockEdge
            if (!paperNotebook && !eInk) paint.alpha = paint.alpha * dividerAlpha / 255
            canvas.drawRect(rowInset.toFloat(), dockTop, (width - rowInset).toFloat(), dockTop + stroke, paint)
        }
        if (surfaceLayer != -1) canvas.restoreToCount(surfaceLayer)
        canvas.restoreToCount(save)
        // Fade only result backgrounds, never their text or icons.
        for (index in 0 until results.childCount) {
            results.getChildAt(index).background?.let { if (it.alpha != surfaceOpacity) it.mutate().alpha = surfaceOpacity }
        }
        for (view in listOf(status, moveModeHint, rename, calculator)) {
            view.background?.let { if (it.alpha != surfaceOpacity) it.mutate().alpha = surfaceOpacity }
        }
        super.dispatchDraw(canvas)

        paint.color = outline
        paint.alpha = paint.alpha * surfaceOpacity / 255
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        if (windows95) {
            paint.color = Color.WHITE
            paint.alpha = surfaceOpacity
            canvas.drawLine(edgeBounds.left, edgeBounds.top, edgeBounds.right, edgeBounds.top, paint)
            canvas.drawLine(edgeBounds.left, edgeBounds.top, edgeBounds.left, edgeBounds.bottom, paint)
            paint.color = Color.DKGRAY
            paint.alpha = surfaceOpacity
            canvas.drawLine(edgeBounds.left, edgeBounds.bottom, edgeBounds.right, edgeBounds.bottom, paint)
            canvas.drawLine(edgeBounds.right, edgeBounds.top, edgeBounds.right, edgeBounds.bottom, paint)
        } else if (glassEdge == null) {
            canvas.drawRoundRect(edgeBounds, (radius - stroke / 2f).coerceAtLeast(0f), (radius - stroke / 2f).coerceAtLeast(0f), paint)
        } else {
            // Draw in panel-local coordinates so the bright rim tracks its top edge.
            val edgeSave = canvas.save()
            canvas.translate(0f, panelTop + stroke / 2f)
            paint.color = Color.WHITE
            paint.shader = glassRim ?: glassEdge
            paint.alpha = surfaceOpacity
            canvas.drawRoundRect(edgeBounds, (radius - stroke / 2f).coerceAtLeast(0f), (radius - stroke / 2f).coerceAtLeast(0f), paint)
            paint.shader = null
            canvas.restoreToCount(edgeSave)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawGlassSheen(canvas: Canvas, top: Float, bottom: Float, opacity: Int) {
        val sheen = glassSheen ?: return
        if (opacity == 0) return
        val save = canvas.save()
        canvas.translate(0f, top)
        paint.shader = sheen
        paint.alpha = opacity
        canvas.drawRect(0f, 0f, width.toFloat(), bottom - top, paint)
        glassGrain?.let { grain ->
            paint.shader = grain
            canvas.drawRect(0f, 0f, width.toFloat(), bottom - top, paint)
        }
        paint.shader = null
        canvas.restoreToCount(save)
    }

    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        if (child !== results && child !== calculator && child !== dock && !(child === status && statusInPanel)) {
            return super.drawChild(canvas, child, drawingTime)
        }
        val save = canvas.save()
        canvas.clipPath(shape)
        val needsRedraw = super.drawChild(canvas, child, drawingTime)
        canvas.restoreToCount(save)
        return needsRedraw
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        visibleHeight = targetHeight
        super.onDetachedFromWindow()
    }
}
