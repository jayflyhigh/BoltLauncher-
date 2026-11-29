package app.olauncher.ui.game

import java.io.Serializable

internal class BoltFour(state: State? = null) {
    private val board = state?.board?.copyOf() ?: IntArray(ROWS * COLUMNS)
    var column = state?.column ?: COLUMNS / 2
        private set
    var player = state?.player ?: 1
        private set
    var winningCells = state?.winningCells?.toSet() ?: emptySet()
        private set
    val isDraw get() = winningCells.isEmpty() && (0 until COLUMNS).all { cell(0, it) != 0 }
    val isOver get() = winningCells.isNotEmpty() || isDraw

    fun cell(row: Int, column: Int) = board[row * COLUMNS + column]

    fun shift(step: Int) {
        if (!isOver) column = (column + step).coerceIn(0, COLUMNS - 1)
    }

    fun drop(): Boolean {
        if (isOver) return false
        val row = landingRow(column) ?: return false
        board[row * COLUMNS + column] = player
        winningCells = findWinningCells(row, column, player)
        if (!isOver) player = 3 - player
        return true
    }

    fun cpuColumn(): Int? {
        if (isOver || player != 2) return null
        val legal = CENTER_FIRST.mapNotNull { column -> landingRow(column)?.let { column to it } }
        for (piece in listOf(2, 1)) {
            for ((column, row) in legal) {
                if (findWinningCells(row, column, piece).isNotEmpty()) return column
            }
        }
        return legal.firstOrNull()?.first
    }

    private fun landingRow(column: Int) =
        (ROWS - 1 downTo 0).firstOrNull { cell(it, column) == 0 }

    private fun findWinningCells(row: Int, column: Int, piece: Int): Set<Int> {
        val result = mutableSetOf<Int>()
        for ((dy, dx) in DIRECTIONS) {
            val line = mutableListOf(row * COLUMNS + column)
            for (sign in listOf(-1, 1)) {
                var y = row + dy * sign
                var x = column + dx * sign
                while (y in 0 until ROWS && x in 0 until COLUMNS && cell(y, x) == piece) {
                    line.add(y * COLUMNS + x)
                    y += dy * sign
                    x += dx * sign
                }
            }
            if (line.size >= 4) result.addAll(line)
        }
        return result
    }

    fun snapshot() = State(board.copyOf(), column, player, winningCells.toIntArray())

    data class State(
        val board: IntArray,
        val column: Int,
        val player: Int,
        val winningCells: IntArray,
        val cpu: Boolean = false,
        val choosingMode: Boolean = false,
    ) : Serializable

    companion object {
        const val COLUMNS = 7
        const val ROWS = 6
        private val CENTER_FIRST = listOf(3, 2, 4, 1, 5, 0, 6)
        private val DIRECTIONS = listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)
    }
}
