package app.olauncher.ui.game

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.olauncher.R
import kotlin.math.roundToInt

internal class BoltFourView(
    context: Context,
    state: BoltFour.State?,
    back: () -> Unit,
) : LinearLayout(context) {
    private var game = BoltFour(state)
    private var cpu = state?.cpu ?: true
    private var choosingMode = state?.choosingMode ?: true
    private val cpuTurn get() = !choosingMode && cpu && game.player == 2 && !game.isOver
    private val cpuMove = Runnable {
        if (cpuTurn) {
            val column = game.cpuColumn()
            if (column != null) {
                game.shift(column - game.column)
                game.drop()
                refresh()
            }
        }
    }
    private val ink = 0xFF203A32.toInt()
    private val lcd = 0xFFC5D288.toInt()
    private val accent = 0xFF234D92.toInt()
    private val status = label(14f)
    private val cpuOption = modeOption(R.string.bolt_four_cpu)
    private val twoPlayerOption = modeOption(R.string.bolt_four_two_players)
    private val modeOptions = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        for (option in listOf(cpuOption, twoPlayerOption)) {
            addView(option, LayoutParams(0, dp(48), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
    }
    private val legend = label(11f)
    private val board = object : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val unit = minOf(width / 7.6f, height / 7.4f)
            val left = (width - BoltFour.COLUMNS * unit) / 2
            val top = (height - (BoltFour.ROWS + 1) * unit) / 2
            for (row in 0 until BoltFour.ROWS) {
                for (column in 0 until BoltFour.COLUMNS) {
                    val x = left + (column + .5f) * unit
                    val y = top + (row + 1.5f) * unit
                    if (row * BoltFour.COLUMNS + column in game.winningCells) {
                        paint.color = 0xFFF5EC8E.toInt()
                        canvas.drawCircle(x, y, .48f * unit, paint)
                    }
                    val piece = game.cell(row, column)
                    paint.color = if (piece == 0) 0xFFA6BA76.toInt() else ink
                    canvas.drawCircle(x, y, .37f * unit, paint)
                    if (piece == 2) {
                        paint.color = lcd
                        canvas.drawCircle(x, y, .23f * unit, paint)
                    }
                }
            }
            if (!game.isOver) {
                paint.color = ink
                val x = left + (game.column + .5f) * unit
                canvas.drawCircle(x, top + .5f * unit, .30f * unit, paint)
                if (game.player == 2) {
                    paint.color = lcd
                    canvas.drawCircle(x, top + .5f * unit, .18f * unit, paint)
                }
            }
        }
    }

    init {
        orientation = VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFFFFE19A.toInt(), 0xFFEAA83B.toInt()),
        ).apply {
            cornerRadius = dp(36).toFloat()
            setStroke(dp(2), 0xFF9D641E.toInt())
        }
        elevation = dp(16).toFloat()
        addView(label(21f).apply {
            text = context.getString(R.string.bolt_four_title)
            setTextColor(Color.WHITE)
            background = surface(accent, 16)
        }, LayoutParams(-1, dp(43)))

        val screen = LinearLayout(context).apply {
            orientation = VERTICAL
            background = surface(lcd, 14).apply { setStroke(dp(2), ink) }
            setPadding(dp(7), dp(4), dp(7), dp(5))
            addView(status.apply {
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }, LayoutParams(-1, dp(34)))
            addView(modeOptions, LayoutParams(-1, 0, 1f))
            addView(board, LayoutParams(-1, 0, 1f))
            addView(legend, LayoutParams(-1, dp(26)))
        }
        addView(screen, LayoutParams(-1, 0, 1f).apply { setMargins(0, dp(9), 0, dp(8)) })

        addView(keys(
            key(R.string.arcade_left, "◀") { move(-1) },
            key(R.string.arcade_drop_label) { drop() },
            key(R.string.arcade_right, "▶") { move(1) },
        ))
        addView(keys(
            key(R.string.bolt_four_new_game, action = ::chooseMode),
            key(R.string.arcade_power, context.getString(R.string.bolt_four_power), action = back),
        ))
        refresh()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(minOf(MeasureSpec.getSize(widthMeasureSpec), dp(330)), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(minOf(MeasureSpec.getSize(heightMeasureSpec), dp(530)), MeasureSpec.EXACTLY),
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (cpuTurn) postDelayed(cpuMove, 300L)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(cpuMove)
        super.onDetachedFromWindow()
    }

    fun snapshot() = game.snapshot().copy(cpu = cpu, choosingMode = choosingMode)

    private fun chooseMode() {
        removeCallbacks(cpuMove)
        game = BoltFour()
        choosingMode = true
        refresh()
    }

    private fun move(step: Int) {
        if (cpuTurn) return
        if (choosingMode) cpu = step < 0 else game.shift(step)
        refresh()
    }

    private fun drop() {
        if (choosingMode) {
            choosingMode = false
            refresh()
            return
        }
        if (game.isOver || cpuTurn) return
        if (game.drop()) {
            refresh()
            if (cpuTurn) postDelayed(cpuMove, 300L)
        } else {
            status.text = context.getString(R.string.bolt_four_full, game.column + 1)
        }
    }

    private fun refresh() {
        modeOptions.visibility = if (choosingMode) View.VISIBLE else View.GONE
        board.visibility = if (choosingMode) View.GONE else View.VISIBLE
        legend.setText(when {
            choosingMode -> R.string.bolt_four_select_hint
            cpu -> R.string.bolt_four_cpu_legend
            else -> R.string.bolt_four_legend
        })
        if (choosingMode) {
            status.setText(R.string.bolt_four_choose_mode)
            styleMode(cpuOption, cpu)
            styleMode(twoPlayerOption, !cpu)
            return
        }

        status.text = when {
            cpu && game.winningCells.isNotEmpty() ->
                context.getString(if (game.player == 1) R.string.bolt_four_you_win else R.string.bolt_four_cpu_wins)
            game.winningCells.isNotEmpty() -> context.getString(R.string.bolt_four_won, game.player)
            game.isDraw -> context.getString(R.string.bolt_four_draw)
            cpuTurn -> context.getString(R.string.bolt_four_cpu_turn)
            cpu -> context.getString(R.string.bolt_four_your_turn, game.column + 1)
            else -> context.getString(R.string.bolt_four_turn, game.player, game.column + 1)
        }
        board.contentDescription = (0 until BoltFour.ROWS).joinToString("\n") { row ->
            val cells = (0 until BoltFour.COLUMNS).joinToString(", ") { column ->
                context.getString(when (game.cell(row, column)) {
                    1 -> if (cpu) R.string.bolt_four_you else R.string.bolt_four_solid
                    2 -> if (cpu) R.string.bolt_four_cpu else R.string.bolt_four_ring
                    else -> R.string.bolt_four_empty
                })
            }
            context.getString(R.string.bolt_four_row, row + 1, cells)
        }
        board.invalidate()
    }

    private fun modeOption(title: Int) = label(15f).apply { setText(title) }

    private fun styleMode(option: TextView, selected: Boolean) {
        option.isSelected = selected
        option.setTextColor(if (selected) lcd else ink)
        option.background = surface(if (selected) ink else lcd, 8).apply { setStroke(dp(1), ink) }
    }

    private fun keys(vararg buttons: Button) = LinearLayout(context).apply {
        for (button in buttons) {
            addView(button, LayoutParams(0, dp(48), 1f).apply { setMargins(dp(3), dp(3), dp(3), 0) })
        }
    }

    private fun key(description: Int, caption: String = context.getString(description), action: () -> Unit) =
        Button(context).apply {
            text = caption
            textSize = 13f
            setTextColor(Color.WHITE)
            contentDescription = context.getString(description)
            setPadding(dp(4), 0, dp(4), 0)
            minWidth = 0
            minimumWidth = 0
            background = RippleDrawable(
                ColorStateList.valueOf(0x55FFFFFF),
                surface(0xFFA82158.toInt(), 12),
                null,
            )
            setOnClickListener { action() }
        }

    private fun label(size: Float) = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = size
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        setTextColor(ink)
    }

    private fun surface(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}
