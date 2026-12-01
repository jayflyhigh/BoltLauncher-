package app.olauncher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.olauncher.R
import app.olauncher.data.Prefs

/** Transparent overlay in the launcher window. Android itself renders the wallpaper underneath. */
internal class TransparencyEditor(context: Context, private val prefs: Prefs) : FrameLayout(context) {
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    var transparency = prefs.themeTransparency
        private set
    var onFinish: ((Boolean) -> Unit)? = null
    private var expanded = false
    private var bottomInset = 0
    var onPreviewChanged: ((Boolean, Int) -> Unit)? = null
    var onPreviewInsets: ((Int, Int) -> Unit)? = null
    private var controlsBottom = 0
    private fun keyboardHeight(): Int = if (expanded) minOf(((height - bottomInset).coerceAtLeast(0) * 0.32f).toInt(), dp(280)) else 0
    private fun dispatchPreviewInsets() {
        onPreviewInsets?.invoke(controlsBottom + dp(8), bottomInset + keyboardHeight())
    }
    private val preview = ScreenPreview()
    private val amount = TextView(context)
    private val slider = SeekBar(context)
    private val home = action(R.string.bolt_transparency_home) { expanded = false; refresh() }
    private val search = action(R.string.bolt_transparency_search) { expanded = true; refresh() }

    init {
        isClickable = true
        isFocusableInTouchMode = true
        setBackgroundColor(Color.TRANSPARENT)
        addView(preview, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xF5202226.toInt())
                cornerRadius = dp(20).toFloat()
            }
            addView(TextView(context).apply {
                setText(R.string.bolt_transparency)
                setTextColor(Color.WHITE)
                textSize = 18f
                gravity = Gravity.CENTER
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(home, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(search, LinearLayout.LayoutParams(0, dp(44), 1f))
            })
            amount.gravity = Gravity.CENTER
            amount.setTextColor(Color.WHITE)
            addView(amount)
            slider.max = 100
            slider.progress = transparency
            slider.progressTintList = ColorStateList.valueOf(0xFFFFCC44.toInt())
            slider.thumbTintList = ColorStateList.valueOf(0xFFFFCC44.toInt())
            addView(slider, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(40)))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(action(android.R.string.cancel) { cancel() }, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(action(R.string.bolt_transparency_reset) { slider.progress = 0 }, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(action(R.string.bolt_transparency_apply) { finish(true) }, LinearLayout.LayoutParams(0, dp(44), 1f))
            })
        }
        controls.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ ->
            controlsBottom = bottom
            dispatchPreviewInsets()
        }
        val controlParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
            setMargins(dp(12), dp(12), dp(12), 0)
        }
        addView(controls, controlParams)
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val bars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            controlParams.topMargin = bars.top + dp(12)
            controlParams.leftMargin = bars.left + dp(12)
            controlParams.rightMargin = bars.right + dp(12)
            controls.layoutParams = controlParams
            bottomInset = bars.bottom
            dispatchPreviewInsets()
            preview.invalidate()
            insets
        }
        post {
            ViewCompat.requestApplyInsets(this)
            ViewCompat.getRootWindowInsets(this)?.let { ViewCompat.dispatchApplyWindowInsets(this, it) }
        }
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

    private fun action(label: Int, click: () -> Unit) = AppCompatButton(context).apply {
        setText(label)
        isAllCaps = false
        textSize = 13f
        minWidth = 0
        minimumWidth = 0
        setPadding(dp(4), 0, dp(4), 0)
        setTextColor(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(0xFF383B40.toInt())
        setOnClickListener { click() }
    }

    fun cancel() = finish(false)
    private fun finish(apply: Boolean) {
        val callback = onFinish
        onFinish = null
        callback?.invoke(apply)
    }
    fun updatePreview() = refresh()

    private fun refresh() {
        amount.text = context.getString(R.string.bolt_transparency_percent, transparency)
        home.backgroundTintList = ColorStateList.valueOf(if (!expanded) 0xFF76602C.toInt() else 0xFF383B40.toInt())
        search.backgroundTintList = ColorStateList.valueOf(if (expanded) 0xFF76602C.toInt() else 0xFF383B40.toInt())
        preview.invalidate()
        onPreviewChanged?.invoke(expanded, transparency)
        dispatchPreviewInsets()
    }

    private inner class ScreenPreview : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val keys = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            // Never paint a backdrop here: transparent pixels reveal the actual system wallpaper.
            val w = width.toFloat()
            val h = (height - bottomInset).coerceAtLeast(0).toFloat()
            val keyboardHeight = keyboardHeight().toFloat()
            if (!expanded) return
            paint.color = 0xFF202124.toInt()
            canvas.drawRect(0f, h-keyboardHeight, w, height.toFloat(), paint)
            keys.forEachIndexed { row, line ->
                val kw = w / 10.5f
                val kh = keyboardHeight / 4.5f
                val start = (w - line.length * kw) / 2
                line.forEachIndexed { col, char ->
                    val x = start + col * kw
                    val y = h-keyboardHeight + row * kh + kh * 0.15f
                    paint.color = 0xFF55565A.toInt()
                    canvas.drawRoundRect(x+dp(2),y,x+kw-dp(2),y+kh-dp(4),dp(5).toFloat(),dp(5).toFloat(),paint)
                    paint.color = Color.WHITE
                    paint.textSize = kw * 0.45f
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText(char.toString(),x+kw/2,y+kh*0.63f,paint)
                }
            }
            paint.color = 0xFF55565A.toInt()
            canvas.drawRoundRect(w*0.24f,h-keyboardHeight*0.22f,w*0.76f,h-keyboardHeight*0.05f,dp(5).toFloat(),dp(5).toFloat(),paint)
        }
    }
}
