package com.arcade.guessnumber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun winOnCorrectGuess() {
        val engine = GameEngine(initialSecret = 42)
        val result = engine.guess(42)
        assertTrue(result is GuessResult.Win)
        assertEquals(1, (result as GuessResult.Win).tries)
        assertTrue(engine.gameOver)
        assertEquals(1, engine.history.size)
        assertEquals(7, engine.attemptsLeft)
    }

    @Test
    fun tooHighGuess() {
        val engine = GameEngine(initialSecret = 42)
        val result = engine.guess(60)
        assertTrue(result is GuessResult.TooHigh)
        assertEquals(7, engine.attemptsLeft)
        assertFalse(engine.gameOver)
    }

    @Test
    fun tooLowGuess() {
        val engine = GameEngine(initialSecret = 42)
        val result = engine.guess(20)
        assertTrue(result is GuessResult.TooLow)
        assertEquals(7, engine.attemptsLeft)
        assertFalse(engine.gameOver)
    }

    @Test
    fun duplicateDoesNotCostAttempt() {
        val engine = GameEngine(initialSecret = 42)
        engine.guess(20)
        val before = engine.attemptsLeft
        val result = engine.guess(20)
        assertTrue(result is GuessResult.Duplicate)
        assertEquals(before, engine.attemptsLeft)
        assertEquals(1, engine.history.size)
    }

    @Test
    fun invalidZeroAnd101DoNotCostAttempt() {
        val engine = GameEngine(initialSecret = 42)
        val before = engine.attemptsLeft
        assertTrue(engine.guess(0) is GuessResult.Invalid)
        assertTrue(engine.guess(101) is GuessResult.Invalid)
        assertEquals(before, engine.attemptsLeft)
        assertEquals(0, engine.history.size)
    }

    @Test
    fun loseAfterEightWrongGuesses() {
        val engine = GameEngine(initialSecret = 50)
        val guesses = listOf(10, 20, 30, 40, 60, 70, 80, 90)
        var last: GuessResult? = null
        for (g in guesses) last = engine.guess(g)
        assertTrue(last is GuessResult.Lose)
        assertEquals(50, (last as GuessResult.Lose).secret)
        assertTrue(engine.gameOver)
        assertEquals(0, engine.attemptsLeft)
        assertEquals(8, engine.history.size)
    }

    @Test
    fun winOnLastAttempt() {
        val engine = GameEngine(initialSecret = 50)
        val wrong = listOf(10, 20, 30, 40, 60, 70, 80)
        for (g in wrong) engine.guess(g)
        assertEquals(1, engine.attemptsLeft)
        val result = engine.guess(50)
        assertTrue(result is GuessResult.Win)
        assertEquals(8, (result as GuessResult.Win).tries)
        assertTrue(engine.gameOver)
        assertEquals(0, engine.attemptsLeft)
    }

    @Test
    fun guessAfterGameOverReturnsLose() {
        val engine = GameEngine(initialSecret = 42)
        engine.guess(42)
        val result = engine.guess(50)
        assertTrue(result is GuessResult.Lose)
        assertEquals(42, (result as GuessResult.Lose).secret)
        assertEquals(1, engine.history.size)
    }
}