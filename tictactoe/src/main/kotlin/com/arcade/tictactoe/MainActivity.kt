package com.arcade.tictactoe

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

class MainActivity : Activity(), BoardView.Listener {

    private enum class Mode { TWO_PLAYERS, VS_CPU }

    private lateinit var boardView: BoardView
    private lateinit var btnModeTwo: Button
    private lateinit var btnModeCpu: Button
    private lateinit var difficultyRow: LinearLayout
    private lateinit var btnDiffRookie: Button
    private lateinit var btnDiffTactician: Button
    private lateinit var btnDiffOracle: Button
    private lateinit var recordText: TextView
    private lateinit var scoreText: TextView
    private lateinit var roundInfo: TextView
    private lateinit var drawsInfo: TextView
    private lateinit var turnBanner: TextView
    private lateinit var fadeHint: TextView
    private lateinit var resultBanner: TextView
    private lateinit var btnPrimary: Button
    private lateinit var btnHowToPlay: Button
    private lateinit var btnNewMatch: Button
    private lateinit var drawerPanel: LinearLayout
    private lateinit var drawerScrim: View
    private lateinit var btnOpenDrawer: TextView
    private lateinit var drawerPlay: TextView
    private lateinit var drawerRules: TextView
    private lateinit var drawerHistory: TextView
    private var drawerOpen = false

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private val random = Random.Default

    private var mode: Mode = Mode.TWO_PLAYERS
    private var difficulty: Difficulty = Difficulty.ROOKIE
    private var state: GameState = GameRules.initialState(Player.X)
    private var match: MatchEngine = MatchEngine()
    private var cpuGeneration = 0
    private var cpuPending = false
    private var matchStarted = false
    private var cpuMoveRunnable: Runnable? = null

    companion object {
        private const val PREFS = "tictactoe_prefs"
        private const val KEY_MODE = "last_mode"
        private const val KEY_DIFFICULTY = "last_difficulty"
        private const val KEY_SEEN_RULES = "seen_rules"
        private const val KEY_WINS_ROOKIE = "wins_rookie"
        private const val KEY_WINS_TACTICIAN = "wins_tactician"
        private const val KEY_WINS_ORACLE = "wins_oracle"
        private const val STATE_GAME = "state_game"
        private const val STATE_MATCH = "state_match"
        private const val STATE_MODE = "state_mode"
        private const val STATE_DIFFICULTY = "state_difficulty"
        private const val STATE_CPU_PENDING = "state_cpu_pending"
        private const val STATE_MATCH_STARTED = "state_match_started"
        private const val STATE_GEN = "state_gen"
        private const val STATE_DRAWER_OPEN = "state_drawer_open"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        bindViews()
        wireEvents()
        initializeDrawer()
        if (savedInstanceState != null) {
            restoreState(savedInstanceState)
            drawerOpen = savedInstanceState.getBoolean(STATE_DRAWER_OPEN, false)
            updateDrawerForRestoredState()
        } else {
            loadPrefsAndStart()
            if (!prefs.getBoolean(KEY_SEEN_RULES, false)) {
                showRulesDialog(markSeen = true)
            }
        }
        renderAll(animate = false)
        maybeScheduleCpuIfNeeded()
    }

    private fun bindViews() {
        boardView = findViewById(R.id.boardView)
        btnModeTwo = findViewById(R.id.btnModeTwo)
        btnModeCpu = findViewById(R.id.btnModeCpu)
        difficultyRow = findViewById(R.id.difficultyRow)
        btnDiffRookie = findViewById(R.id.btnDiffRookie)
        btnDiffTactician = findViewById(R.id.btnDiffTactician)
        btnDiffOracle = findViewById(R.id.btnDiffOracle)
        recordText = findViewById(R.id.recordText)
        scoreText = findViewById(R.id.scoreText)
        roundInfo = findViewById(R.id.roundInfo)
        drawsInfo = findViewById(R.id.drawsInfo)
        turnBanner = findViewById(R.id.turnBanner)
        fadeHint = findViewById(R.id.fadeHint)
        resultBanner = findViewById(R.id.resultBanner)
        btnPrimary = findViewById(R.id.btnPrimary)
        btnHowToPlay = findViewById(R.id.btnHowToPlay)
        btnNewMatch = findViewById(R.id.btnNewMatch)
        drawerPanel = findViewById(R.id.navigationDrawer)
        drawerScrim = findViewById(R.id.drawerScrim)
        btnOpenDrawer = findViewById(R.id.btnOpenDrawer)
        drawerPlay = findViewById(R.id.drawerPlay)
        drawerRules = findViewById(R.id.drawerRules)
        drawerHistory = findViewById(R.id.drawerHistory)
        boardView.listener = this
    }

    private fun wireEvents() {
        btnModeTwo.setOnClickListener { requestModeChange(Mode.TWO_PLAYERS) }
        btnModeCpu.setOnClickListener { requestModeChange(Mode.VS_CPU) }
        btnDiffRookie.setOnClickListener { requestDifficultyChange(Difficulty.ROOKIE) }
        btnDiffTactician.setOnClickListener { requestDifficultyChange(Difficulty.TACTICIAN) }
        btnDiffOracle.setOnClickListener { requestDifficultyChange(Difficulty.ORACLE) }
        btnPrimary.setOnClickListener { onPrimaryClicked() }
        btnNewMatch.setOnClickListener { confirmNewMatchIfNeeded { startNewMatch(resetPrefsMode = false) } }
        btnHowToPlay.setOnClickListener { showRulesDialog(markSeen = false) }
        btnOpenDrawer.setOnClickListener { openDrawer() }
        drawerScrim.setOnClickListener { closeDrawer() }
        drawerPlay.setOnClickListener { closeDrawer { boardView.requestFocus() } }
        drawerRules.setOnClickListener {
            closeDrawer { startActivity(Intent(this, RulesActivity::class.java)) }
        }
        drawerHistory.setOnClickListener {
            closeDrawer { startActivity(Intent(this, HistoryActivity::class.java)) }
        }
    }

    private fun initializeDrawer() {
        drawerPanel.visibility = View.VISIBLE
        drawerPanel.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            if (right > left) {
                drawerPanel.translationX = if (drawerOpen) 0f else -(right - left).toFloat()
            }
        }
    }

    private fun updateDrawerForRestoredState() {
        drawerPanel.post {
            drawerPanel.animate().cancel()
            drawerPanel.translationX = if (drawerOpen) 0f else -drawerPanel.width.toFloat()
            drawerScrim.animate().cancel()
            drawerScrim.visibility = if (drawerOpen) View.VISIBLE else View.GONE
            drawerScrim.alpha = if (drawerOpen) 0.6f else 0f
        }
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        drawerScrim.visibility = View.VISIBLE
        drawerScrim.alpha = 0f
        drawerPanel.animate().cancel()
        drawerScrim.animate().cancel()
        drawerPanel.animate().translationX(0f).setDuration(220).start()
        drawerScrim.animate().alpha(0.6f).setDuration(220).start()
    }

    private fun closeDrawer(onClosed: (() -> Unit)? = null) {
        if (!drawerOpen) {
            onClosed?.invoke()
            return
        }
        drawerOpen = false
        drawerPanel.animate().cancel()
        drawerScrim.animate().cancel()
        drawerPanel.animate()
            .translationX(-drawerPanel.width.toFloat())
            .setDuration(220)
            .withEndAction { onClosed?.invoke() }
            .start()
        drawerScrim.animate()
            .alpha(0f)
            .setDuration(220)
            .withEndAction { drawerScrim.visibility = View.GONE }
            .start()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (drawerOpen) closeDrawer() else super.onBackPressed()
    }

    private fun loadPrefsAndStart() {
        mode = if (prefs.getString(KEY_MODE, "TWO") == "CPU") Mode.VS_CPU else Mode.TWO_PLAYERS
        difficulty = try {
            Difficulty.valueOf(prefs.getString(KEY_DIFFICULTY, Difficulty.ROOKIE.name) ?: Difficulty.ROOKIE.name)
        } catch (_: Exception) { Difficulty.ROOKIE }
        startNewMatch(resetPrefsMode = false)
    }

    private fun startNewMatch(resetPrefsMode: Boolean) {
        cancelPendingCpu(incrementGeneration = true)
        match.reset()
        state = GameRules.initialState(match.starter)
        matchStarted = false
        cpuPending = false
        boardView.clearTransientAnimations()
        boardView.setState(state, animate = false)
        if (resetPrefsMode) saveModePrefs()
        saveModePrefs()
        renderAll(animate = false)
        maybeScheduleCpuIfNeeded()
    }

    private fun startNextRound() {
        if (match.isMatchOver()) return
        cancelPendingCpu(incrementGeneration = true)
        match.startNextRound()
        state = GameRules.initialState(match.starter)
        cpuPending = false
        boardView.clearTransientAnimations()
        boardView.setState(state, animate = false)
        renderAll(animate = false)
        maybeScheduleCpuIfNeeded()
    }

    private fun requestModeChange(newMode: Mode) {
        if (newMode == mode) return
        confirmNewMatchIfNeeded {
            mode = newMode
            startNewMatch(resetPrefsMode = false)
        }
    }

    private fun requestDifficultyChange(newDiff: Difficulty) {
        if (newDiff == difficulty) return
        confirmNewMatchIfNeeded {
            difficulty = newDiff
            saveModePrefs()
            startNewMatch(resetPrefsMode = false)
        }
    }

    private fun confirmNewMatchIfNeeded(onConfirm: () -> Unit) {
        if (matchStarted || state.moveCount > 0 || match.roundNumber > 1 || match.xWins + match.oWins + match.draws > 0) {
            AlertDialog.Builder(this)
                .setTitle(R.string.confirm_title)
                .setMessage(R.string.confirm_message)
                .setPositiveButton(R.string.confirm_yes) { _, _ -> onConfirm() }
                .setNegativeButton(R.string.confirm_no, null)
                .show()
        } else {
            onConfirm()
        }
    }

    private fun onPrimaryClicked() {
        when {
            match.isMatchOver() -> startNewMatch(resetPrefsMode = false)
            state.result !is GameResult.Ongoing -> startNextRound()
            else -> startNewMatch(resetPrefsMode = false)
        }
    }

    override fun onCellTapped(cell: Int) {
        if (cpuPending) return
        if (state.result !is GameResult.Ongoing) return
        if (mode == Mode.VS_CPU && state.toMove == Player.O) return
        applyMove(cell, byCpu = false)
    }

    private fun applyMove(cell: Int, byCpu: Boolean) {
        val outcome = GameRules.apply(state, cell)
        if (outcome !is MoveOutcome.Played) return
        matchStarted = true
        state = outcome.newState
        if (byCpu) cpuPending = false
        val win = state.result is GameResult.Won
        boardView.hapticTap()
        if (win) boardView.hapticWin()
        boardView.setState(state, animate = true, placed = outcome.placed, vanished = outcome.vanished, win = win)
        if (state.result !is GameResult.Ongoing) {
            onRoundEnded()
        }
        renderAll(animate = false)
        maybeScheduleCpuIfNeeded()
    }

    private fun onRoundEnded() {
        cancelPendingCpu(incrementGeneration = true)
        match.recordResult(state.result)
        if (match.isMatchOver()) {
            HistoryModel(prefs).add(
                MatchHistoryEntry(
                    timestamp = System.currentTimeMillis(),
                    mode = mode.name,
                    difficulty = difficulty.name,
                    xWins = match.xWins,
                    oWins = match.oWins,
                    draws = match.draws,
                    winner = match.matchWinner()?.name.orEmpty()
                )
            )
        }
        if (mode == Mode.VS_CPU && match.isMatchOver() && match.matchWinner() == Player.X) {
            val key = when (difficulty) {
                Difficulty.ROOKIE -> KEY_WINS_ROOKIE
                Difficulty.TACTICIAN -> KEY_WINS_TACTICIAN
                Difficulty.ORACLE -> KEY_WINS_ORACLE
            }
            val current = prefs.getInt(key, 0)
            prefs.edit().putInt(key, current + 1).apply()
        }
    }

    private fun maybeScheduleCpuIfNeeded() {
        if (mode != Mode.VS_CPU) {
            boardView.inputEnabled = state.result is GameResult.Ongoing
            return
        }
        if (state.result !is GameResult.Ongoing) {
            cpuPending = false
            boardView.inputEnabled = false
            renderAll(animate = false)
            return
        }
        if (state.toMove == Player.O) {
            cpuPending = true
            boardView.inputEnabled = false
            renderAll(animate = false)
            val gen = cpuGeneration
            val r = Runnable {
                if (gen != cpuGeneration) return@Runnable
                if (state.result !is GameResult.Ongoing) { cpuPending = false; return@Runnable }
                if (mode != Mode.VS_CPU || state.toMove != Player.O) { cpuPending = false; return@Runnable }
                val move = CpuPlayer.chooseMove(state, difficulty, Random.Default)
                if (move >= 0) applyMove(move, byCpu = true)
            }
            cpuMoveRunnable = r
            handler.postDelayed(r, 600)
        } else {
            cpuPending = false
            boardView.inputEnabled = true
            renderAll(animate = false)
        }
    }

    private fun cancelPendingCpu(incrementGeneration: Boolean) {
        cpuMoveRunnable?.let { handler.removeCallbacks(it) }
        cpuMoveRunnable = null
        cpuPending = false
        if (incrementGeneration) cpuGeneration++
    }

    private fun renderAll(animate: Boolean) {
        renderModeAndDifficulty()
        renderScore()
        renderTurnAndHint()
        renderResult()
        renderPrimaryButton()
        updateBoardContentDescription()
    }

    private fun renderModeAndDifficulty() {
        val navy = resources.getColor(R.color.navy, theme)
        val white = resources.getColor(R.color.white, theme)
        if (mode == Mode.TWO_PLAYERS) {
            btnModeTwo.setBackgroundResource(R.drawable.bg_segment_selected)
            btnModeTwo.setTextColor(navy)
            btnModeCpu.setBackgroundResource(R.drawable.bg_segment_unselected)
            btnModeCpu.setTextColor(white)
            difficultyRow.visibility = View.GONE
        } else {
            btnModeTwo.setBackgroundResource(R.drawable.bg_segment_unselected)
            btnModeTwo.setTextColor(white)
            btnModeCpu.setBackgroundResource(R.drawable.bg_segment_selected)
            btnModeCpu.setTextColor(navy)
            difficultyRow.visibility = View.VISIBLE
            styleDiffButton(btnDiffRookie, difficulty == Difficulty.ROOKIE)
            styleDiffButton(btnDiffTactician, difficulty == Difficulty.TACTICIAN)
            styleDiffButton(btnDiffOracle, difficulty == Difficulty.ORACLE)
            val key = when (difficulty) {
                Difficulty.ROOKIE -> KEY_WINS_ROOKIE
                Difficulty.TACTICIAN -> KEY_WINS_TACTICIAN
                Difficulty.ORACLE -> KEY_WINS_ORACLE
            }
            val wins = prefs.getInt(key, 0)
            val fmt = when (difficulty) {
                Difficulty.ROOKIE -> R.string.record_rookie
                Difficulty.TACTICIAN -> R.string.record_tactician
                Difficulty.ORACLE -> R.string.record_oracle
            }
            recordText.text = getString(fmt, wins)
        }
    }

    private fun styleDiffButton(btn: Button, selected: Boolean) {
        val navy = resources.getColor(R.color.navy, theme)
        val white = resources.getColor(R.color.white, theme)
        btn.setBackgroundResource(if (selected) R.drawable.bg_segment_selected else R.drawable.bg_segment_unselected)
        btn.setTextColor(if (selected) navy else white)
    }

    private fun renderScore() {
        scoreText.text = getString(R.string.scoreboard, match.xWins, match.oWins)
        roundInfo.text = getString(R.string.round_info, match.roundNumber, match.targetWins)
        drawsInfo.text = getString(R.string.draws_info, match.draws)
    }

    private fun renderTurnAndHint() {
        val teal = resources.getColor(R.color.teal, theme)
        val amber = resources.getColor(R.color.amber, theme)
        val grey = resources.getColor(R.color.grey, theme)
        if (state.result is GameResult.Ongoing) {
            if (mode == Mode.VS_CPU) {
                if (state.toMove == Player.X) {
                    turnBanner.text = getString(R.string.turn_you)
                    turnBanner.setTextColor(teal)
                } else {
                    turnBanner.text = getString(R.string.turn_cpu_thinking)
                    turnBanner.setTextColor(amber)
                }
            } else {
                if (state.toMove == Player.X) {
                    turnBanner.text = getString(R.string.turn_player_x)
                    turnBanner.setTextColor(teal)
                } else {
                    turnBanner.text = getString(R.string.turn_player_o)
                    turnBanner.setTextColor(amber)
                }
            }
            val oldest = GameRules.oldestMark(state, state.toMove)
            val showHint = oldest != null && !(mode == Mode.VS_CPU && state.toMove == Player.O)
            fadeHint.text = if (showHint) getString(R.string.fade_hint) else ""
        } else {
            turnBanner.text = ""
            turnBanner.setTextColor(grey)
            fadeHint.text = ""
        }
    }

    private fun renderResult() {
        when (val r = state.result) {
            GameResult.Ongoing -> {
                resultBanner.visibility = View.GONE
            }
            GameResult.Draw -> {
                resultBanner.visibility = View.VISIBLE
                resultBanner.text = getString(R.string.result_draw)
                resultBanner.setTextColor(resources.getColor(R.color.grey, theme))
            }
            is GameResult.Won -> {
                resultBanner.visibility = View.VISIBLE
                val matchOver = match.isMatchOver()
                val textRes = if (mode == Mode.VS_CPU) {
                    if (r.player == Player.X) {
                        if (matchOver) R.string.result_match_you else R.string.result_round_you
                    } else {
                        if (matchOver) R.string.result_match_cpu else R.string.result_round_cpu
                    }
                } else {
                    if (r.player == Player.X) {
                        if (matchOver) R.string.result_match_x else R.string.result_round_x
                    } else {
                        if (matchOver) R.string.result_match_o else R.string.result_round_o
                    }
                }
                resultBanner.text = getString(textRes)
                val color = if (r.player == Player.X) R.color.teal else R.color.amber
                resultBanner.setTextColor(resources.getColor(color, theme))
            }
        }
    }

    private fun renderPrimaryButton() {
        when {
            match.isMatchOver() -> {
                btnPrimary.visibility = View.VISIBLE
                btnPrimary.text = getString(R.string.btn_start_new_match)
            }
            state.result !is GameResult.Ongoing -> {
                btnPrimary.visibility = View.VISIBLE
                btnPrimary.text = getString(R.string.btn_next_round)
            }
            else -> {
                btnPrimary.visibility = View.VISIBLE
                btnPrimary.text = getString(R.string.btn_new_match)
            }
        }
    }

    private fun updateBoardContentDescription() {
        val xCells = mutableListOf<Int>()
        val oCells = mutableListOf<Int>()
        for (i in 0..8) {
            when (state.cells[i]) {
                Player.X -> xCells.add(i)
                Player.O -> oCells.add(i)
                null -> Unit
            }
        }
        val xPart = if (xCells.isEmpty()) getString(R.string.board_cd_none) else xCells.joinToString(", ")
        val oPart = if (oCells.isEmpty()) getString(R.string.board_cd_none) else oCells.joinToString(", ")
        val base = getString(R.string.board_cd_prefix) +
            getString(R.string.board_cd_x_at, xPart) + "; " +
            getString(R.string.board_cd_o_at, oPart)
        val turn = when {
            state.result !is GameResult.Ongoing -> ""
            mode == Mode.VS_CPU && state.toMove == Player.X -> getString(R.string.board_cd_turn_you)
            mode == Mode.VS_CPU && state.toMove == Player.O -> getString(R.string.board_cd_turn_cpu)
            state.toMove == Player.X -> getString(R.string.board_cd_turn_x)
            else -> getString(R.string.board_cd_turn_o)
        }
        boardView.contentDescription = base + turn
    }

    private fun showRulesDialog(markSeen: Boolean) {
        if (markSeen) prefs.edit().putBoolean(KEY_SEEN_RULES, true).apply()
        AlertDialog.Builder(this)
            .setTitle(R.string.rules_title)
            .setMessage(R.string.rules_body)
            .setNeutralButton(R.string.btn_full_rules) { _, _ ->
                startActivity(Intent(this, RulesActivity::class.java))
            }
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun saveModePrefs() {
        prefs.edit()
            .putString(KEY_MODE, if (mode == Mode.VS_CPU) "CPU" else "TWO")
            .putString(KEY_DIFFICULTY, difficulty.name)
            .apply()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        cancelPendingCpu(incrementGeneration = false)
        outState.putString(STATE_GAME, state.encode())
        outState.putString(STATE_MATCH, match.encode())
        outState.putString(STATE_MODE, mode.name)
        outState.putString(STATE_DIFFICULTY, difficulty.name)
        val needCpu = mode == Mode.VS_CPU && state.result is GameResult.Ongoing && state.toMove == Player.O
        outState.putBoolean(STATE_CPU_PENDING, needCpu)
        outState.putBoolean(STATE_MATCH_STARTED, matchStarted)
        outState.putInt(STATE_GEN, cpuGeneration)
        outState.putBoolean(STATE_DRAWER_OPEN, drawerOpen)
        saveModePrefs()
    }

    private fun restoreState(bundle: Bundle) {
        val gameStr = bundle.getString(STATE_GAME)
        val matchStr = bundle.getString(STATE_MATCH)
        val modeStr = bundle.getString(STATE_MODE)
        val diffStr = bundle.getString(STATE_DIFFICULTY)
        val pending = bundle.getBoolean(STATE_CPU_PENDING, false)
        val started = bundle.getBoolean(STATE_MATCH_STARTED, false)
        cpuGeneration = bundle.getInt(STATE_GEN, 0)
        val restoredState = gameStr?.let { decodeState(it) }
        val restoredMatch = matchStr?.let { MatchEngine.decode(it) }
        if (restoredState == null || restoredMatch == null || modeStr == null || diffStr == null) {
            loadPrefsAndStart()
            return
        }
        try {
            mode = Mode.valueOf(modeStr)
            difficulty = Difficulty.valueOf(diffStr)
        } catch (_: Exception) {
            loadPrefsAndStart()
            return
        }
        state = restoredState
        match = restoredMatch
        matchStarted = started
        cpuPending = false
        boardView.setState(state, animate = false)
        if (pending) {
            // will be scheduled after render in onCreate flow
            cpuPending = true
        }
    }

    override fun onStop() {
        cancelPendingCpu(incrementGeneration = true)
        super.onStop()
    }

    override fun onDestroy() {
        cancelPendingCpu(incrementGeneration = true)
        super.onDestroy()
    }
}
