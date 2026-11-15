package com.arcade.guessnumber

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var engine: GameEngine
    private lateinit var prefs: SharedPreferences

    private lateinit var bestScoreText: TextView
    private lateinit var attemptsText: TextView
    private lateinit var feedbackBox: FrameLayout
    private lateinit var feedbackText: TextView
    private lateinit var input: EditText
    private lateinit var guessButton: Button
    private lateinit var newGameButton: Button
    private lateinit var historyContainer: FlowLayout

    private enum class FeedbackState {
        START, TOO_HIGH, TOO_LOW, WIN, LOSE, INVALID, DUPLICATE
    }

    private var feedbackState = FeedbackState.START

    companion object {
        private const val PREFS_NAME = "guess_prefs"
        private const val KEY_BEST = "best_tries"
        private const val STATE_KEY = "game_state"
        private const val KEY_SECRET = "secret"
        private const val KEY_ATTEMPTS = "attemptsLeft"
        private const val KEY_HISTORY = "history"
        private const val KEY_GAME_OVER = "gameOver"
        private const val KEY_FEEDBACK = "feedbackState"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bestScoreText = findViewById(R.id.bestScore)
        attemptsText = findViewById(R.id.attempts)
        feedbackBox = findViewById(R.id.feedbackBox)
        feedbackText = findViewById(R.id.feedbackText)
        input = findViewById(R.id.numberInput)
        guessButton = findViewById(R.id.guessButton)
        newGameButton = findViewById(R.id.newGameButton)
        historyContainer = findViewById(R.id.historyContainer)

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        guessButton.setOnClickListener { onGuessClicked() }
        newGameButton.setOnClickListener { startNewGame() }

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onGuessClicked()
                true
            } else {
                false
            }
        }

        if (savedInstanceState != null) {
            restoreState(savedInstanceState)
            render()
        } else {
            startNewGame()
        }
    }

    private fun onGuessClicked() {
        if (engine.gameOver) {
            startNewGame()
            return
        }
        val text = input.text.toString().trim()
        val n = text.toIntOrNull()
        if (n == null) {
            feedbackState = FeedbackState.INVALID
            input.error = null
            render()
            refocusInput()
            return
        }
        val result = engine.guess(n)
        when (result) {
            is GuessResult.TooHigh -> feedbackState = FeedbackState.TOO_HIGH
            is GuessResult.TooLow -> feedbackState = FeedbackState.TOO_LOW
            is GuessResult.Win -> {
                feedbackState = FeedbackState.WIN
                updateBestScore(result.tries)
            }
            is GuessResult.Lose -> feedbackState = FeedbackState.LOSE
            is GuessResult.Duplicate -> feedbackState = FeedbackState.DUPLICATE
            is GuessResult.Invalid -> feedbackState = FeedbackState.INVALID
        }
        input.text.clear()
        input.error = null
        render()
        if (engine.gameOver) {
            hideKeyboard()
        } else {
            refocusInput()
        }
    }

    private fun startNewGame() {
        engine = GameEngine()
        feedbackState = FeedbackState.START
        input.text.clear()
        input.error = null
        input.isEnabled = true
        render()
        refocusInput()
    }

    private fun render() {
        renderBestScore()
        renderAttempts()
        renderFeedback()
        renderHistory()
        renderButtonState()
    }

    private fun renderBestScore() {
        val best = prefs.getInt(KEY_BEST, -1)
        bestScoreText.text = if (best < 0) {
            getString(R.string.best_none)
        } else {
            getString(R.string.best_some, best)
        }
    }

    private fun renderAttempts() {
        val left = engine.attemptsLeft
        attemptsText.text = getString(R.string.attempts_left, left)
        val colorRes = when {
            left <= 1 -> R.color.red
            left <= 3 -> R.color.orange
            else -> R.color.white
        }
        attemptsText.setTextColor(resources.getColor(colorRes, theme))
    }

    private fun renderFeedback() {
        val bgRes = when (feedbackState) {
            FeedbackState.START -> R.drawable.bg_feedback_start
            FeedbackState.TOO_HIGH -> R.drawable.bg_feedback_too_high
            FeedbackState.TOO_LOW -> R.drawable.bg_feedback_too_low
            FeedbackState.WIN -> R.drawable.bg_feedback_win
            FeedbackState.LOSE -> R.drawable.bg_feedback_lose
            FeedbackState.INVALID -> R.drawable.bg_feedback_neutral
            FeedbackState.DUPLICATE -> R.drawable.bg_feedback_neutral
        }
        feedbackBox.setBackgroundResource(bgRes)
        val msg = when (feedbackState) {
            FeedbackState.START -> getString(R.string.feedback_start)
            FeedbackState.TOO_HIGH -> getString(R.string.feedback_too_high)
            FeedbackState.TOO_LOW -> getString(R.string.feedback_too_low)
            FeedbackState.WIN -> getString(R.string.feedback_win, engine.history.size)
            FeedbackState.LOSE -> getString(R.string.feedback_lose, engine.secret)
            FeedbackState.INVALID -> getString(R.string.feedback_invalid)
            FeedbackState.DUPLICATE -> getString(R.string.feedback_duplicate)
        }
        feedbackText.text = msg
        feedbackBox.contentDescription = msg
    }

    private fun renderHistory() {
        historyContainer.removeAllViews()
        for (guess in engine.history) {
            val chip = TextView(this)
            val isWin = engine.gameOver && guess == engine.secret
            val bgRes = when {
                isWin -> R.drawable.bg_chip_win
                guess > engine.secret -> R.drawable.bg_chip_high
                else -> R.drawable.bg_chip_low
            }
            val arrowRes = when {
                isWin -> null
                guess > engine.secret -> R.string.arrow_down
                else -> R.string.arrow_up
            }
            chip.setBackgroundResource(bgRes)
            chip.setTextColor(resources.getColor(R.color.white, theme))
            chip.textSize = 16f
            chip.gravity = android.view.Gravity.CENTER
            chip.setPadding(dp(12), dp(6), dp(12), dp(6))
            chip.text = if (arrowRes == null) {
                getString(R.string.chip_win_format, guess)
            } else {
                getString(R.string.chip_format, guess, getString(arrowRes))
            }
            val lp = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.setMargins(dp(4), dp(4), dp(4), dp(4))
            chip.layoutParams = lp
            historyContainer.addView(chip)
        }
    }

    private fun renderButtonState() {
        if (engine.gameOver) {
            guessButton.text = getString(R.string.play_again)
            guessButton.contentDescription = getString(R.string.play_again)
            input.isEnabled = false
        } else {
            guessButton.text = getString(R.string.guess)
            guessButton.contentDescription = getString(R.string.guess_button_cd)
            input.isEnabled = true
        }
    }

    private fun updateBestScore(tries: Int) {
        val current = prefs.getInt(KEY_BEST, -1)
        if (current < 0 || tries < current) {
            prefs.edit().putInt(KEY_BEST, tries).apply()
        }
    }

    private fun refocusInput() {
        input.requestFocus()
        input.post { showKeyboard(input) }
    }

    private fun showKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val view = currentFocus ?: input
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val state = Bundle()
        state.putInt(KEY_SECRET, engine.secret)
        state.putInt(KEY_ATTEMPTS, engine.attemptsLeft)
        state.putIntArray(KEY_HISTORY, engine.history.toIntArray())
        state.putBoolean(KEY_GAME_OVER, engine.gameOver)
        state.putInt(KEY_FEEDBACK, feedbackState.ordinal)
        outState.putBundle(STATE_KEY, state)
    }

    private fun restoreState(savedInstanceState: Bundle) {
        val state = savedInstanceState.getBundle(STATE_KEY)
        if (state == null) {
            startNewGame()
            return
        }
        val secret = state.getInt(KEY_SECRET)
        val attempts = state.getInt(KEY_ATTEMPTS)
        val history = state.getIntArray(KEY_HISTORY) ?: IntArray(0)
        val gameOver = state.getBoolean(KEY_GAME_OVER)
        val fs = state.getInt(KEY_FEEDBACK, FeedbackState.START.ordinal)

        engine = GameEngine()
        engine.restore(secret, attempts, history.toList(), gameOver)
        feedbackState = FeedbackState.values()[fs]
        input.isEnabled = !gameOver
    }
}