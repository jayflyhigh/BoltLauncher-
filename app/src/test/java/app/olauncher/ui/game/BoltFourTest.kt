package app.olauncher.ui.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoltFourTest {
    @Test
    fun recognizesFourInEveryDirection() {
        val games = listOf(
            listOf(0, 0, 1, 1, 2, 2, 3),
            listOf(0, 1, 0, 1, 0, 1, 0),
            listOf(0, 1, 1, 2, 4, 2, 2, 3, 4, 3, 5, 3, 3),
            listOf(0, 1, 1, 2, 4, 2, 2, 3, 4, 3, 5, 3, 3).map { 6 - it },
        )
        for (moves in games) {
            val game = BoltFour()
            for (column in moves) dropAt(game, column)
            assertEquals(4, game.winningCells.size)
            assertEquals(1, game.player)
            assertFalse(game.drop())
        }
    }

    @Test
    fun rejectsFullColumnWithoutPassingTheTurn() {
        val game = BoltFour()
        repeat(BoltFour.ROWS) { dropAt(game, 2) }
        val restored = BoltFour(game.snapshot())
        assertEquals(2, restored.column)
        assertEquals(1, restored.player)
        assertFalse(restored.drop())
        assertEquals(1, restored.player)
        dropAt(restored, 3)
        assertEquals(1, restored.cell(5, 3))
        assertEquals(0, game.cell(5, 3))
    }

    @Test
    fun finalMoveWithoutFourIsADraw() {
        val board = IntArray(BoltFour.ROWS * BoltFour.COLUMNS) { index ->
            val row = index / BoltFour.COLUMNS
            val column = index % BoltFour.COLUMNS
            (row + column / 2) % 2 + 1
        }
        board[0] = 0
        val game = BoltFour(BoltFour.State(board, 0, 1, intArrayOf()))
        assertTrue(game.drop())
        assertTrue(game.isDraw)
        assertFalse(game.drop())
    }

    @Test
    fun cpuTakesAWinBeforeBlocking() {
        val game = BoltFour()
        for (column in listOf(0, 6, 0, 6, 0, 6, 2)) dropAt(game, column)
        assertEquals(6, game.cpuColumn())
        assertEquals(2, game.column)
        assertEquals(0, game.cell(2, 6))
    }

    @Test
    fun cpuBlocksAnImmediateWin() {
        val game = BoltFour()
        for (column in listOf(0, 6, 0, 5, 0)) dropAt(game, column)
        assertEquals(0, game.cpuColumn())
    }

    @Test
    fun cpuSkipsAFullCenterColumn() {
        val game = BoltFour()
        repeat(BoltFour.ROWS) { dropAt(game, 3) }
        dropAt(game, 0)
        assertEquals(2, game.cpuColumn())
    }

    private fun dropAt(game: BoltFour, column: Int) {
        game.shift(column - game.column)
        assertTrue(game.drop())
    }
}
