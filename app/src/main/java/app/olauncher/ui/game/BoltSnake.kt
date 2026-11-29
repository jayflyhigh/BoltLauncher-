package app.olauncher.ui.game

import kotlin.random.Random

internal class BoltSnake(private val random: Random = Random.Default) {
    enum class Direction(val dx: Int, val dy: Int) {
        UP(0, -1), DOWN(0, 1), LEFT(-1, 0), RIGHT(1, 0),
    }

    enum class Step { MOVED, ATE, CRASHED, WON }

    private val segments = mutableListOf(HEIGHT / 2 * WIDTH + 5, HEIGHT / 2 * WIDTH + 4, HEIGHT / 2 * WIDTH + 3)
    val body: List<Int> get() = segments
    private var direction = Direction.RIGHT
    private var pendingTurn: Direction? = null
    var score = 0
        private set
    var food: Int? = pickFood()
        private set
    var finished = false
        private set

    fun turn(next: Direction) {
        if (pendingTurn != null || next == direction) return
        if (next.dx + direction.dx == 0 && next.dy + direction.dy == 0) return
        pendingTurn = next
    }

    fun step(): Step {
        if (finished) return if (food == null) Step.WON else Step.CRASHED
        pendingTurn?.let { direction = it }
        pendingTurn = null
        val head = segments.first()
        val x = head % WIDTH + direction.dx
        val y = head / WIDTH + direction.dy
        val next = y * WIDTH + x
        val eating = next == food
        val collision = next in segments && (eating || next != segments.last())
        if (x !in 0 until WIDTH || y !in 0 until HEIGHT || collision) {
            finished = true
            return Step.CRASHED
        }
        segments.add(0, next)
        if (!eating) {
            segments.removeAt(segments.lastIndex)
            return Step.MOVED
        }
        score++
        food = pickFood()
        finished = food == null
        return if (finished) Step.WON else Step.ATE
    }

    private fun pickFood() = (0 until WIDTH * HEIGHT).filterNot(segments::contains).randomOrNull(random)

    companion object {
        const val WIDTH = 14
        const val HEIGHT = 16
    }
}
