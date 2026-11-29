package app.olauncher.ui.game

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.olauncher.R
import kotlin.math.roundToInt

internal class BoltSnakeView(context: Context, exit: () -> Unit) : LinearLayout(context) {
    private val ink = 0xFF153A51.toInt()
    private val lcd = 0xFFC0DDE2.toInt()
    private val prefs = context.getSharedPreferences("bolt_snake", Context.MODE_PRIVATE)
    private var best = prefs.getInt("best", 0)
    private var soundOn = prefs.getBoolean("sound", true)
    private var tone: ToneGenerator? = null
    private var game: BoltSnake? = null
    private var running = false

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
            for ((index, cell) in run.body.withIndex()) {
                val x = left + cell % BoltSnake.WIDTH * unit
                val y = top + cell / BoltSnake.WIDTH * unit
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
        }
    }
    private val start = button(R.string.bolt_snake_start, action = ::startOrPause)
    private val sound = button(R.string.bolt_snake_sound, action = ::toggleSound)
    private val tick = object : Runnable {
        override fun run() {
            val run = game ?: return
            if (!running) return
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
            refresh()
            if (running) postDelayed(this, (220L - run.score / 4 * 15L).coerceAtLeast(85L))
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
        addView(LinearLayout(context).apply {
            for (key in listOf(start, sound, button(R.string.bolt_snake_off, action = exit))) {
                addView(key, LayoutParams(0, dp(48), 1f).apply { setMargins(dp(3), dp(6), dp(3), 0) })
            }
        })
        addView(buildDpad(), LayoutParams(-1, -2))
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
        running = true
        refresh()
        postDelayed(tick, 220L)
    }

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
        sound.setTextColor(if (soundOn) ink else 0xFF4A6376.toInt())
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
        if (run != null) stats.text = context.getString(R.string.bolt_snake_stats, run.score, best)
        val prompt = when {
            run == null -> R.string.bolt_snake_start_prompt
            run.finished && run.food == null -> R.string.bolt_snake_won
            run.finished -> R.string.bolt_snake_game_over
            !running -> R.string.thunder_game_paused
            else -> null
        }
        message.visibility = if (prompt == null) View.GONE else View.VISIBLE
        prompt?.let(message::setText)
        start.setText(when {
            running -> R.string.bolt_snake_pause
            run != null && !run.finished -> R.string.thunder_game_resume
            else -> R.string.bolt_snake_start
        })
        start.contentDescription = start.text
        board.invalidate()
    }

    private fun buildDpad() = LinearLayout(context).apply {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val rows = listOf(
            listOf(Triple(BoltSnake.Direction.UP, R.string.bolt_snake_up, "▲")),
            listOf(Triple(BoltSnake.Direction.LEFT, R.string.arcade_left, "◀"),
                Triple(BoltSnake.Direction.RIGHT, R.string.arcade_right, "▶")),
            listOf(Triple(BoltSnake.Direction.DOWN, R.string.bolt_snake_down, "▼")),
        )
        for (row in rows) {
            addView(LinearLayout(context).apply {
                for ((direction, title, symbol) in row) {
                    addView(button(title, symbol) {
                        if (running) game?.turn(direction)
                    }, LayoutParams(dp(54), dp(48)).apply {
                        val inset = dp(if (row.size == 2) 22 else 6)
                        setMargins(inset, dp(3), inset, 0)
                    })
                }
            })
        }
    }

    private fun button(title: Int, caption: String = context.getString(title), action: () -> Unit) =
        Button(context).apply {
            text = caption
            contentDescription = context.getString(title)
            textSize = if (caption.length == 1) 18f else 12f
            setTextColor(ink)
            minWidth = 0
            minimumWidth = 0
            setPadding(0, 0, 0, 0)
            isSoundEffectsEnabled = false
            background = RippleDrawable(
                ColorStateList.valueOf(0x40225292), surface(0xFFF0F7FF.toInt(), 18), null,
            )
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
