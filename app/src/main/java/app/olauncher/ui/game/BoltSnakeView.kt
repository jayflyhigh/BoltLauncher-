package app.olauncher.ui.game

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.olauncher.R
import app.olauncher.ui.LauncherMotion
import kotlin.math.roundToInt

internal class BoltSnakeView(
    context: Context,
    private val gameplayPreview: Boolean = false,
    exit: () -> Unit,
) : LinearLayout(context) {
    private val ink = 0xFF153A51.toInt()
    private val lcd = 0xFFC0DDE2.toInt()
    private val prefs = context.getSharedPreferences("bolt_snake", Context.MODE_PRIVATE)
    private var best = prefs.getInt("best", 0)
    private var soundOn = prefs.getBoolean("sound", true)
    private var tone: ToneGenerator? = null
    private var game: BoltSnake? = if (gameplayPreview) BoltSnake.gameplayPreview() else null
    private var running = false
    private var smoothMovement = false
    private var previousBody: List<Int> = emptyList()
    private var motionStarted = 0L
    private var motionDuration = 1L

    private val message = label(15f).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val stats = label(12f)
    private val board = object : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val run = game ?: return
            val unit = minOf(width / (BoltSnake.WIDTH + 1f), height / (BoltSnake.HEIGHT + 1f))
            val left = (width - BoltSnake.WIDTH * unit) / 2
            val top = (height - BoltSnake.HEIGHT * unit) / 2
            paint.color = 0x8091BCC2.toInt()
            for (row in 0 until BoltSnake.HEIGHT) {
                for (col in 0 until BoltSnake.WIDTH) {
                    canvas.drawCircle(left + (col + .5f) * unit, top + (row + .5f) * unit, unit * .075f, paint)
                }
            }
            val progress = if (running && previousBody.isNotEmpty()) {
                ((SystemClock.uptimeMillis() - motionStarted).toFloat() / motionDuration).coerceIn(0f, 1f)
            } else 1f
            for (index in run.body.indices) {
                val cell = run.body[index]
                val origin = previousBody.getOrNull(index) ?: cell
                val fromX = origin % BoltSnake.WIDTH
                val fromY = origin / BoltSnake.WIDTH
                val x = left + (fromX + (cell % BoltSnake.WIDTH - fromX) * progress) * unit
                val y = top + (fromY + (cell / BoltSnake.WIDTH - fromY) * progress) * unit
                paint.color = ink
                canvas.drawRoundRect(x + .07f * unit, y + .07f * unit, x + .93f * unit, y + .93f * unit,
                    unit * .15f, unit * .15f, paint)
                if (index != 0) {
                    paint.color = lcd
                    canvas.drawCircle(x + .5f * unit, y + .5f * unit, unit * .16f, paint)
                }
            }
            run.food?.let { cell ->
                paint.color = ink
                canvas.drawCircle(left + (cell % BoltSnake.WIDTH + .5f) * unit,
                    top + (cell / BoltSnake.WIDTH + .5f) * unit, unit * .32f, paint)
            }
            if (progress < 1f) postInvalidateOnAnimation()
        }
    }
    private val start = button(R.string.bolt_snake_start, action = ::startOrPause)
    private val sound = button(R.string.bolt_snake_sound, action = ::toggleSound)
    private val tick = object : Runnable {
        override fun run() {
            val run = game ?: return
            if (!running) return
            previousBody = if (smoothMovement) run.body.toList() else emptyList()
            when (run.step()) {
                BoltSnake.Step.MOVED -> Unit
                BoltSnake.Step.ATE -> beep(ToneGenerator.TONE_PROP_BEEP)
                BoltSnake.Step.CRASHED, BoltSnake.Step.WON -> {
                    running = false
                    beep(ToneGenerator.TONE_PROP_ACK)
                }
            }
            if (run.score > best) {
                best = run.score
                prefs.edit().putInt("best", best).apply()
            }
            motionStarted = SystemClock.uptimeMillis()
            motionDuration = (tickDelay(run.score) * 3 / 4).coerceAtMost(145L)
            refresh()
            if (running) scheduleTick(run.score)
        }
    }

    init {
        orientation = VERTICAL
        setPadding(dp(16), dp(10), dp(16), dp(12))
        elevation = dp(16).toFloat()
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF357BEC.toInt(), 0xFF183D9D.toInt()),
        ).apply {
            cornerRadius = dp(27).toFloat()
            setStroke(dp(2), 0xFFD0E8F9.toInt())
        }
        addView(label(21f).apply {
            setText(R.string.bolt_snake_title)
            setTextColor(Color.WHITE)
            letterSpacing = .12f
        }, LayoutParams(-1, dp(38)))
        addView(FrameLayout(context).apply {
            background = surface(lcd, 12).apply { setStroke(dp(3), ink) }
            setPadding(dp(5), dp(5), dp(5), dp(5))
            addView(board, FrameLayout.LayoutParams(-1, -1).apply { bottomMargin = dp(25) })
            addView(stats, FrameLayout.LayoutParams(-1, dp(25), Gravity.BOTTOM))
            addView(message, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply {
                setMargins(dp(10), 0, dp(10), 0)
            })
            message.background = surface(lcd, 6)
            message.setPadding(dp(6), dp(8), dp(6), dp(8))
        }, LayoutParams(-1, 0, 1f))
        addView(buildControls(exit), LayoutParams(-1, dp(193)))
        refreshSound()
        refresh()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(minOf(MeasureSpec.getSize(widthMeasureSpec), dp(330)), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(minOf(MeasureSpec.getSize(heightMeasureSpec), dp(560)), MeasureSpec.EXACTLY),
        )
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        running = false
        tone?.release()
        tone = null
        super.onDetachedFromWindow()
    }

    fun pauseGame() {
        if (!running) return
        running = false
        removeCallbacks(tick)
        tone?.stopTone()
        refresh()
    }

    private fun startOrPause() {
        if (running) {
            pauseGame()
            return
        }
        if (game?.finished != false) game = BoltSnake()
        smoothMovement = LauncherMotion.isEnabled(context)
        previousBody = emptyList()
        running = true
        refresh()
        scheduleTick(game?.score ?: 0)
    }

    private fun scheduleTick(score: Int) {
        postDelayed(tick, tickDelay(score))
    }

    private fun tickDelay(score: Int) = (300L - score / 4 * 15L).coerceAtLeast(85L)

    private fun toggleSound() {
        soundOn = !soundOn
        if (!soundOn) tone?.stopTone()
        prefs.edit().putBoolean("sound", soundOn).apply()
        refreshSound()
    }

    private fun refreshSound() {
        sound.isSelected = soundOn
        sound.contentDescription = context.getString(
            if (soundOn) R.string.bolt_snake_sound_on else R.string.bolt_snake_sound_off,
        )
        sound.alpha = if (soundOn) 1f else .72f
    }

    private fun beep(type: Int) {
        if (!soundOn) return
        val player = tone ?: try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 35).also { tone = it }
        } catch (_: RuntimeException) {
            return
        }
        player.startTone(type, 100)
    }

    private fun refresh() {
        val run = game
        board.visibility = if (run == null) View.INVISIBLE else View.VISIBLE
        stats.visibility = board.visibility
        if (run != null) stats.text = context.getString(R.string.bolt_snake_stats, run.score, maxOf(best, run.score))
        val prompt = when {
            gameplayPreview -> null
            run == null -> R.string.bolt_snake_start_prompt
            run.finished && run.food == null -> R.string.bolt_snake_won
            run.finished -> R.string.bolt_snake_game_over
            !running -> R.string.thunder_game_paused
            else -> null
        }
        message.visibility = if (prompt == null) View.GONE else View.VISIBLE
        prompt?.let(message::setText)
        start.contentDescription = context.getString(when {
            running -> R.string.bolt_snake_pause
            run != null && !run.finished -> R.string.thunder_game_resume
            else -> R.string.bolt_snake_start
        })
        board.invalidate()
    }

    private fun buildControls(exit: () -> Unit): View {
        fun caption(title: Int) = label(9f).apply {
            setText(title)
            setAllCaps(true)
            setTextColor(Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun arrow(direction: BoltSnake.Direction, title: Int, symbol: String, x: Float, y: Int): Control {
            val key = button(title, symbol) {
                if (running) game?.turn(direction)
            }
            key.setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        view.drawableHotspotChanged(event.x, event.y)
                        view.isPressed = true
                        view.performClick()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.isPressed = false
                }
                true
            }
            return Control(key, x, y, height = 60, width = 60)
        }

        val controls = listOf(
            Control(start, .12f, 29),
            Control(sound, .31f, 29),
            Control(button(R.string.bolt_snake_off, action = exit), .88f, 29),
            arrow(BoltSnake.Direction.UP, R.string.bolt_snake_up, "▲", .50f, 64),
            arrow(BoltSnake.Direction.LEFT, R.string.arcade_left, "◀", .28f, 112),
            arrow(BoltSnake.Direction.RIGHT, R.string.arcade_right, "▶", .72f, 112),
            arrow(BoltSnake.Direction.DOWN, R.string.bolt_snake_down, "▼", .50f, 160),
            Control(caption(R.string.bolt_snake_start), .12f, 9, height = 14),
            Control(caption(R.string.bolt_snake_pause), .12f, 48, height = 14),
            Control(caption(R.string.bolt_snake_sound), .31f, 9, height = 14),
            Control(caption(R.string.arcade_power_label), .88f, 9, height = 14),
        )
        return object : ViewGroup(context) {
            init {
                for (control in controls) addView(control.view, ViewGroup.LayoutParams(dp(control.width), dp(control.height)))
            }

            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
                for (control in controls) {
                    control.view.measure(
                        MeasureSpec.makeMeasureSpec(dp(control.width), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(dp(control.height), MeasureSpec.EXACTLY),
                    )
                }
            }

            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                for (control in controls) {
                    val view = control.view
                    val x = ((width * control.x).roundToInt() - view.measuredWidth / 2)
                        .coerceIn(0, (width - view.measuredWidth).coerceAtLeast(0))
                    val y = dp(control.y) - view.measuredHeight / 2
                    view.layout(x, y, x + view.measuredWidth, y + view.measuredHeight)
                }
            }
        }
    }

    private data class Control(val view: View, val x: Float, val y: Int, val height: Int = 48, val width: Int = 48)

    private fun button(title: Int, symbol: String = "", action: () -> Unit) = Button(context).apply {
        text = symbol
        contentDescription = context.getString(title)
        textSize = 19f
        gravity = Gravity.CENTER
        includeFontPadding = false
        setTextColor(0xFF426996.toInt())
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        isSoundEffectsEnabled = false
        val face = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFFFFFFF.toInt(), 0xFFCADDF0.toInt()),
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(1), 0xFFE9F4FE.toInt())
        }
        val ripple = RippleDrawable(ColorStateList.valueOf(0x40225292), face, null)
        background = InsetDrawable(ripple, dp(if (symbol.isEmpty()) 14 else 6))
        setPadding(0, 0, 0, 0)
        setOnClickListener { action() }
    }

    private fun label(size: Float) = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = size
        setTextColor(ink)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private fun surface(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}
