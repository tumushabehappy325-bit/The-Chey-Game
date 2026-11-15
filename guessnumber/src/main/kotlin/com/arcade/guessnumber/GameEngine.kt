package com.arcade.guessnumber

import kotlin.random.Random

sealed class GuessResult {
    object TooHigh : GuessResult()
    object TooLow : GuessResult()
    data class Win(val tries: Int) : GuessResult()
    data class Lose(val secret: Int) : GuessResult()
    object Duplicate : GuessResult()
    object Invalid : GuessResult()
}

class GameEngine(
    random: Random = Random.Default,
    initialSecret: Int? = null
) {

    var secret: Int = initialSecret ?: random.nextInt(1, 101)
        private set

    var attemptsLeft: Int = MAX_ATTEMPTS
        private set

    val history: MutableList<Int> = mutableListOf()

    var gameOver: Boolean = false
        private set

    fun guess(n: Int): GuessResult {
        if (gameOver) return GuessResult.Lose(secret)
        if (n !in 1..100) return GuessResult.Invalid
        if (n in history) return GuessResult.Duplicate
        history.add(n)
        attemptsLeft--
        return when {
            n == secret -> {
                gameOver = true
                GuessResult.Win(history.size)
            }
            attemptsLeft == 0 -> {
                gameOver = true
                GuessResult.Lose(secret)
            }
            n > secret -> GuessResult.TooHigh
            else -> GuessResult.TooLow
        }
    }

    fun restore(secret: Int, attemptsLeft: Int, history: List<Int>, gameOver: Boolean) {
        this.secret = secret
        this.attemptsLeft = attemptsLeft
        this.history.clear()
        this.history.addAll(history)
        this.gameOver = gameOver
    }

    companion object {
        const val MAX_ATTEMPTS = 8
    }
}