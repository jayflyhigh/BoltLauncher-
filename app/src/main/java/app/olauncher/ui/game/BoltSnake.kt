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
    private val pendingTurns = ArrayDeque<Direction>(2)
    var score = 0
        private set
    var food: Int? = pickFood()
        private set
    var finished = false
        private set

    fun turn(next: Direction) {
        if (finished || pendingTurns.size == 2) return
        val previous = pendingTurns.lastOrNull() ?: direction
        if (next == previous) return
        if (next.dx + previous.dx == 0 && next.dy + previous.dy == 0) return
        pendingTurns.addLast(next)
    }

    fun step(): Step {
        if (finished) return if (food == null) Step.WON else Step.CRASHED
        pendingTurns.removeFirstOrNull()?.let { direction = it }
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

        fun gameplayPreview() = BoltSnake(Random(7)).apply {
            segments.clear()
            segments.addAll(listOf(
                5 * WIDTH + 9, 5 * WIDTH + 8, 5 * WIDTH + 7,
                6 * WIDTH + 7, 7 * WIDTH + 7, 8 * WIDTH + 7,
                8 * WIDTH + 6, 8 * WIDTH + 5, 8 * WIDTH + 4,
            ))
            food = 5 * WIDTH + 11
            score = segments.size - 3
        }
    }
}
