package app.olauncher.ui.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BoltSnakeTest {
    @Test
    fun buffersTwoTurnsAndRejectsReversals() {
        val game = BoltSnake(Random(1))
        val head = game.body.first()
        game.turn(BoltSnake.Direction.LEFT)
        game.turn(BoltSnake.Direction.UP)
        game.turn(BoltSnake.Direction.DOWN)
        game.turn(BoltSnake.Direction.LEFT)
        game.turn(BoltSnake.Direction.DOWN)
        game.step()
        assertEquals(head - BoltSnake.WIDTH, game.body.first())
        game.step()
        assertEquals(head - BoltSnake.WIDTH - 1, game.body.first())
        game.step()
        assertEquals(head - BoltSnake.WIDTH - 2, game.body.first())
    }

    @Test
    fun hittingTheWallEndsTheRunWithoutWrapping() {
        val game = BoltSnake(Random(1))
        repeat(BoltSnake.WIDTH - 6) { game.step() }
        val atWall = game.body.toList()
        assertEquals(BoltSnake.WIDTH - 1, atWall.first() % BoltSnake.WIDTH)
        assertEquals(BoltSnake.Step.CRASHED, game.step())
        assertTrue(game.finished)
        assertEquals(atWall, game.body)
    }

    @Test
    fun eatingGrowsTheSnakeAndPlacesFoodOnAnEmptyCell() {
        val game = BoltSnake(object : Random() {
            override fun nextBits(bitCount: Int) = 0
            override fun nextInt(until: Int) = BoltSnake.WIDTH * (BoltSnake.HEIGHT / 2) + 3
        })
        assertEquals(game.body.first() + 1, game.food)
        assertEquals(BoltSnake.Step.ATE, game.step())
        assertEquals(1, game.score)
        assertEquals(4, game.body.size)
        assertFalse(game.food in game.body)
    }
}
