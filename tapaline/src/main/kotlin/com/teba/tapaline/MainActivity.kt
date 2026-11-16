package com.teba.tapaline

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random

class MainActivity : Activity(), BoardView.Listener {

    private enum class Mode { VS_CPU, TWO_PLAYERS }

    private lateinit var boardView: BoardView
    private lateinit var titleText: TextView
    private lateinit var modeText: TextView
    private lateinit var turnBanner: TextView
    private lateinit var phaseHint: TextView
    private lateinit var cpuQuip: TextView
    private lateinit var streakText: TextView
    private lateinit var homeScreen: LinearLayout
    private lateinit var gameScreen: View
    private lateinit var homeVsCpu: TextView
    private lateinit var homeTwoPlayers: TextView
    private lateinit var homeSound: TextView

    private lateinit var drawerPanel: LinearLayout
    private lateinit var drawerScrim: View
    private lateinit var btnOpenDrawer: View
    private lateinit var drawerPlay: TextView
    private lateinit var drawerRules: TextView
    private lateinit var drawerRecords: TextView
    private var drawerOpen = false
    private var homeVisible = true

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private val random = Random.Default
    private lateinit var recordsStore: RecordsStore

    private var mode: Mode = Mode.VS_CPU
    private var state: GameState = GameEngine.initialState()
    private var cpuPending = false
    private var cpuGeneration = 0
    private var cpuMoveRunnable: Runnable? = null
    private var gameStarted = false
    private var soundEnabled = true
    private var toneGenerator: ToneGenerator? = null
    private var streak = 0
    private var lastWinner: Player? = null
    private var lastTurnBannerKey: String? = null
    private var lastTapAt = 0L
    private var edgeTracking = false
    private var edgeSwipeConsumed = false
    private var edgeDownX = 0f
    private var edgeDownY = 0f

    companion object {
        private const val PREFS = "tapaline_prefs"
        private const val KEY_MODE = "last_mode"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_STREAK = "streak"
        private const val KEY_LAST_WINNER = "last_winner"
        private const val STATE_GAME = "state_game"
        private const val STATE_MODE = "state_mode"
        private const val STATE_CPU_PENDING = "state_cpu_pending"
        private const val STATE_GAME_STARTED = "state_game_started"
        private const val STATE_GEN = "state_gen"
        private const val STATE_DRAWER_OPEN = "state_drawer_open"
        private const val STATE_STREAK = "state_streak"
        private const val STATE_LAST_WINNER = "state_last_winner"
        private const val STATE_HOME_VISIBLE = "state_home_visible"
        private const val STATE_SELECTED_POINT = "state_selected_point"
        private const val STATE_RULE_VERSION = "state_rule_version"
        private const val RULE_VERSION = 4
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        recordsStore = RecordsStore.getInstance(this)
        setContentView(R.layout.activity_main)
        applySystemBarInsets()
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        bindViews()
        wireEvents()
        initializeDrawer()
        loadPreferences()

        if (savedInstanceState != null) {
            restoreState(savedInstanceState)
            drawerOpen = savedInstanceState.getBoolean(STATE_DRAWER_OPEN, false)
            homeVisible = savedInstanceState.getBoolean(STATE_HOME_VISIBLE, false)
            homeScreen.visibility = if (homeVisible) View.VISIBLE else View.GONE
            gameScreen.visibility = if (homeVisible) View.GONE else View.VISIBLE
            updateDrawerForRestoredState()
        } else {
            homeVisible = true
            homeScreen.visibility = View.VISIBLE
            gameScreen.visibility = View.GONE
        }
        renderAll()
        if (!homeVisible) maybeScheduleCpuIfNeeded()
    }

    private fun bindViews() {
        homeScreen = findViewById(R.id.homeScreen)
        gameScreen = findViewById(R.id.gameScreen)
        homeVsCpu = findViewById(R.id.homeVsCpu)
        homeTwoPlayers = findViewById(R.id.homeTwoPlayers)
        homeSound = findViewById(R.id.homeSound)
        boardView = findViewById(R.id.boardView)
        titleText = findViewById(R.id.titleText)
        modeText = findViewById(R.id.modeText)
        turnBanner = findViewById(R.id.turnBanner)
        phaseHint = findViewById(R.id.phaseHint)
        cpuQuip = findViewById(R.id.cpuQuip)
        streakText = findViewById(R.id.streakText)

        drawerPanel = findViewById(R.id.navigationDrawer)
        drawerScrim = findViewById(R.id.drawerScrim)
        btnOpenDrawer = findViewById(R.id.btnOpenDrawer)
        drawerPlay = findViewById(R.id.drawerPlay)
        drawerRules = findViewById(R.id.drawerRules)
        drawerRecords = findViewById(R.id.drawerRecords)
        boardView.listener = this
    }

    private fun applySystemBarInsets() {
        val root = findViewById<View>(R.id.rootLayout)
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
            }
            insets
        }
        root.requestApplyInsets()
    }

    private fun wireEvents() {
        btnOpenDrawer.setOnClickListener { openDrawer() }
        drawerScrim.setOnClickListener { closeDrawer() }
        drawerPlay.setOnClickListener { closeDrawer { confirmRestart() } }
        drawerRules.setOnClickListener {
            closeDrawer { startActivity(Intent(this, RulesActivity::class.java)) }
        }
        drawerRecords.setOnClickListener {
            closeDrawer { startActivity(Intent(this, RecordsActivity::class.java)) }
        }
        homeVsCpu.setOnClickListener { selectMode(Mode.VS_CPU) }
        homeTwoPlayers.setOnClickListener { selectMode(Mode.TWO_PLAYERS) }
        homeSound.setOnClickListener { toggleSound() }
    }

    private fun selectMode(selectedMode: Mode) {
        mode = selectedMode
        prefs.edit().putString(KEY_MODE, if (mode == Mode.VS_CPU) "CPU" else "TWO").apply()
        homeVisible = false
        homeScreen.visibility = View.GONE
        gameScreen.visibility = View.VISIBLE
        startNewGame()
    }

    private fun initializeDrawer() {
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
        drawerPanel.animate().translationX(0f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        drawerScrim.animate().alpha(0.6f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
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
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction { onClosed?.invoke() }
            .start()
        drawerScrim.animate()
            .alpha(0f)
            .setDuration(220)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction { drawerScrim.visibility = View.GONE }
            .start()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (drawerOpen) {
            closeDrawer()
        } else if (!homeVisible && gameStarted && state.result is GameResult.Ongoing) {
            AlertDialog.Builder(this)
                .setTitle(R.string.confirm_exit_title)
                .setMessage(R.string.confirm_exit_message)
                .setPositiveButton(R.string.btn_confirm) { _, _ -> finish() }
                .setNegativeButton(R.string.btn_cancel, null)
                .show()
        } else {
            super.onBackPressed()
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                edgeSwipeConsumed = false
                edgeDownX = event.x
                edgeDownY = event.y
                val edgeSize = 24f * resources.displayMetrics.density
                val drawerWidth = 280f * resources.displayMetrics.density
                edgeTracking = !homeVisible && ((!drawerOpen && event.x <= edgeSize) || (drawerOpen && event.x <= drawerWidth))
            }
            MotionEvent.ACTION_MOVE -> if (edgeTracking && !edgeSwipeConsumed) {
                val dx = event.x - edgeDownX
                val dy = event.y - edgeDownY
                val threshold = 48f * resources.displayMetrics.density
                if (kotlin.math.abs(dx) > threshold && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                    if (!drawerOpen && dx > 0f) openDrawer()
                    else if (drawerOpen && dx < 0f) closeDrawer()
                    edgeSwipeConsumed = true
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val consume = edgeSwipeConsumed
                edgeTracking = false
                edgeSwipeConsumed = false
                if (consume) return true
            }
        }
        if (edgeSwipeConsumed) return true
        return super.dispatchTouchEvent(event)
    }

    private fun loadPreferences() {
        mode = if (prefs.getString(KEY_MODE, "CPU") == "CPU") Mode.VS_CPU else Mode.TWO_PLAYERS
        soundEnabled = prefs.getBoolean(KEY_SOUND, true)
        streak = prefs.getInt(KEY_STREAK, 0)
        val lastWinnerStr = prefs.getString(KEY_LAST_WINNER, null)
        lastWinner = lastWinnerStr?.let { Player.valueOf(it) }
        updateSoundIcon()
    }

    private fun startNewGame() {
        cancelPendingCpu(incrementGeneration = true)
        state = GameEngine.initialState()
        gameStarted = false
        cpuPending = false
        boardView.clearTransientAnimations()
        boardView.setState(state, animate = false)
        boardView.clearSelection()
        renderAll()
        maybeScheduleCpuIfNeeded()
    }

    private fun confirmRestart() {
        if (gameStarted && state.result is GameResult.Ongoing) {
            AlertDialog.Builder(this)
                .setTitle(R.string.confirm_restart_title)
                .setMessage(R.string.confirm_restart_message)
                .setPositiveButton(R.string.btn_confirm) { _, _ -> startNewGame() }
                .setNegativeButton(R.string.btn_cancel, null)
                .show()
        } else {
            startNewGame()
        }
    }

    private fun toggleSound() {
        soundEnabled = !soundEnabled
        prefs.edit().putBoolean(KEY_SOUND, soundEnabled).apply()
        updateSoundIcon()
        if (soundEnabled) playMoveSound()
    }

    private fun updateSoundIcon() {
        homeSound.text = getString(if (soundEnabled) R.string.sound_on else R.string.sound_off)
        homeSound.setCompoundDrawablesRelativeWithIntrinsicBounds(
            0, 0,
            if (soundEnabled) R.drawable.ic_sound_on else R.drawable.ic_sound_off,
            0
        )
    }

    private fun playTone(tone: Int, durationMs: Int) {
        if (!soundEnabled || isFinishing || isDestroyed) return
        val generator = toneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 55).also { toneGenerator = it }
        generator.startTone(tone, durationMs)
    }

    private fun playMoveSound() {
        playTone(ToneGenerator.TONE_PROP_BEEP, 55)
    }

    private fun playHitSound() {
        playTone(ToneGenerator.TONE_PROP_NACK, 115)
    }

    private fun playWinSound() {
        playTone(ToneGenerator.TONE_PROP_BEEP2, 85)
        handler.postDelayed({ playTone(ToneGenerator.TONE_PROP_ACK, 190) }, 110L)
    }

    private fun playLossSound() {
        playTone(ToneGenerator.TONE_PROP_NACK, 180)
        handler.postDelayed({ playTone(ToneGenerator.TONE_PROP_NACK, 240) }, 230L)
    }

    private fun playMoveResultSound() {
        val winner = (state.result as? GameResult.Won)?.player
        when {
            winner == null -> playMoveSound()
            mode == Mode.VS_CPU && winner == Player.TWO -> playLossSound()
            else -> playWinSound()
        }
    }

    override fun onPointTapped(point: Int) {
        val now = SystemClock.elapsedRealtime()
        if (lastTapAt != 0L && now - lastTapAt < 120L) return
        lastTapAt = now
        if (cpuPending) return
        if (state.result !is GameResult.Ongoing) return
        if (mode == Mode.VS_CPU && state.currentPlayer == Player.TWO) return

        when (state.phase) {
            GamePhase.Placement -> {
                handlePlacementTap(point)
            }
            GamePhase.Movement -> {
                handleMovementTap(point)
            }
        }
    }

    private fun handlePlacementTap(point: Int) {
        val outcome = GameEngine.applyPlacement(state, point)
        when (outcome) {
            is MoveOutcome.Played -> {
                gameStarted = true
                state = outcome.newState
                val win = state.result is GameResult.Won
                boardView.hapticTap()
                playMoveResultSound()
                if (win) boardView.hapticWin()
                boardView.setState(state, animate = true, placed = outcome.to, win = win)
                if (state.result !is GameResult.Ongoing) {
                    onGameEnded()
                }
                renderAll()
                maybeScheduleCpuIfNeeded()
            }
            is MoveOutcome.Illegal -> {
                playHitSound()
                when (outcome.reason) {
                    IllegalReason.OCCUPIED -> showHint(R.string.hint_occupied)
                    IllegalReason.INVALID_POINT -> showHint(R.string.hint_not_adjacent)
                    else -> showHint(R.string.hint_wrong_phase)
                }
                boardView.animateShake(point)
            }
        }
    }

    private fun handleMovementTap(point: Int) {
        val selected = boardView.selectedPoint
        if (selected == -1) {
            // Selecting a piece
            val myPieces = when (state.currentPlayer) {
                Player.ONE -> state.playerOnePieces
                Player.TWO -> state.playerTwoPieces
            }
            if (point in myPieces) {
                val occupied = (state.playerOnePieces + state.playerTwoPieces).toSet()
                val hasMoves = GameEngine.getNeighbours(point).any { it !in occupied }
                if (hasMoves) {
                    boardView.setSelectedPoint(point)
                    boardView.hapticTap()
                } else {
                    boardView.animateShake(point)
                    showHint(R.string.hint_not_adjacent)
                }
            } else if (state.board[point] != null) {
                playHitSound()
                boardView.animateShake(point)
                showHint(R.string.hint_not_your_piece)
            } else {
                playHitSound()
            }
        } else {
            // Trying to move selected piece
            if (point == selected) {
                boardView.clearSelection()
                boardView.hapticTap()
            } else {
                val myPieces = when (state.currentPlayer) {
                    Player.ONE -> state.playerOnePieces
                    Player.TWO -> state.playerTwoPieces
                }
                val occupied = (state.playerOnePieces + state.playerTwoPieces).toSet()
                if (point in GameEngine.getNeighbours(selected) && point !in occupied) {
                    // Valid move
                    boardView.clearSelection()
                    val outcome = GameEngine.applyMove(state, selected, point)
                    if (outcome is MoveOutcome.Played) {
                        gameStarted = true
                        state = outcome.newState
                        val win = state.result is GameResult.Won
                        boardView.hapticTap()
                        playMoveResultSound()
                        if (win) boardView.hapticWin()
                        boardView.setState(state, animate = true, movedFrom = selected, movedTo = point, win = win)
                        if (state.result !is GameResult.Ongoing) {
                            onGameEnded()
                        }
                        renderAll()
                        maybeScheduleCpuIfNeeded()
                    }
                } else if (point in myPieces) {
                    // Switch selection
                    val hasMoves = GameEngine.getNeighbours(point).any { it !in occupied }
                    if (hasMoves) {
                        boardView.setSelectedPoint(point)
                        boardView.hapticTap()
                    } else {
                        boardView.animateShake(point)
                        showHint(R.string.hint_not_adjacent)
                    }
                } else {
                    playHitSound()
                    boardView.animateShake(point)
                    if (point in occupied) {
                        showHint(R.string.hint_occupied)
                    } else {
                        showHint(R.string.hint_not_adjacent)
                    }
                }
            }
        }
    }

    private fun showHint(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
    }

    private fun maybeScheduleCpuIfNeeded() {
        if (state.result is GameResult.Ongoing && state.phase == GamePhase.Movement && !GameEngine.hasLegalMove(state)) {
            val passedState = GameEngine.passTurn(state)
            if (!GameEngine.hasLegalMove(passedState)) {
                state = state.copy(result = GameResult.NoLegalMove)
                onGameEnded()
                return
            }
            state = passedState
            boardView.setState(state)
            renderAll()
        }
        if (mode != Mode.VS_CPU) {
            boardView.inputEnabled = state.result is GameResult.Ongoing
            cpuQuip.visibility = View.GONE
            return
        }
        if (state.result !is GameResult.Ongoing) {
            cpuPending = false
            boardView.inputEnabled = false
            cpuQuip.visibility = View.GONE
            renderAll()
            return
        }
        if (state.currentPlayer == Player.TWO) {
            cpuPending = true
            boardView.inputEnabled = false
            renderAll()
            val gen = cpuGeneration
            val r = Runnable {
                if (gen != cpuGeneration) return@Runnable
                if (state.result !is GameResult.Ongoing) { cpuPending = false; return@Runnable }
                if (mode != Mode.VS_CPU || state.currentPlayer != Player.TWO) { cpuPending = false; return@Runnable }

                if (state.phase == GamePhase.Placement) {
                    CpuPlayer.choosePlacement(state, random)?.let(::applyCpuPlacement)
                } else {
                    CpuPlayer.chooseMove(state, random)?.let(::applyCpuMove)
                }
            }
            cpuMoveRunnable = r
            handler.postDelayed(r, random.nextInt(600, 901).toLong())
        } else {
            cpuPending = false
            boardView.inputEnabled = true
            cpuQuip.visibility = View.GONE
            renderAll()
        }
    }

    private fun applyCpuPlacement(point: Int) {
        val outcome = GameEngine.applyPlacement(state, point)
        if (outcome is MoveOutcome.Played) {
            cpuPending = false
            gameStarted = true
            state = outcome.newState
            val win = state.result is GameResult.Won
            boardView.hapticTap()
            playMoveResultSound()
            if (win) boardView.hapticWin()
            boardView.setState(state, animate = true, placed = point, win = win)
            if (state.result !is GameResult.Ongoing) {
                onGameEnded()
            }
            showCpuQuip()
            renderAll()
            maybeScheduleCpuIfNeeded()
        }
    }

    private fun applyCpuMove(move: Pair<Int, Int>) {
        val (from, to) = move
        val outcome = GameEngine.applyMove(state, from, to)
        if (outcome is MoveOutcome.Played) {
            cpuPending = false
            gameStarted = true
            state = outcome.newState
            val win = state.result is GameResult.Won
            boardView.hapticTap()
            playMoveResultSound()
            if (win) boardView.hapticWin()
            boardView.setState(state, animate = true, movedFrom = from, movedTo = to, win = win)
            if (state.result !is GameResult.Ongoing) {
                onGameEnded()
            }
            showCpuQuip()
            renderAll()
            maybeScheduleCpuIfNeeded()
        }
    }

    private fun showCpuQuip() {
        val quips = arrayOf(
            R.string.cpu_quip_1,
            R.string.cpu_quip_2,
            R.string.cpu_quip_3,
            R.string.cpu_quip_4,
            R.string.cpu_quip_5,
            R.string.cpu_quip_6
        )
        cpuQuip.text = getString(quips[random.nextInt(quips.size)])
        cpuQuip.visibility = View.VISIBLE
        cpuQuip.alpha = 0f
        cpuQuip.animate().alpha(1f).setDuration(200).start()
    }

    private fun onGameEnded() {
        cancelPendingCpu(incrementGeneration = true)
        boardView.inputEnabled = false
        cpuQuip.visibility = View.GONE

        when (val r = state.result) {
            is GameResult.Won -> {
                val winner = r.player
                val isPlayerOne = winner == Player.ONE
                val modeStr = when (mode) {
                    Mode.VS_CPU -> getString(if (isPlayerOne) R.string.player_you else R.string.player_cpu)
                    Mode.TWO_PLAYERS -> getString(if (isPlayerOne) R.string.player_one else R.string.player_two)
                }

                // Calculate winner's moves (their turns only)
                val winnerMoves = calculateWinnerMoves(winner)

                // Update streak
                if (lastWinner == winner) {
                    streak++
                } else {
                    streak = 1
                }
                lastWinner = winner
                prefs.edit()
                    .putInt(KEY_STREAK, streak)
                    .putString(KEY_LAST_WINNER, winner.name)
                    .apply()

                // Save record
                recordsStore.addRecord(WinRecord(
                    moves = winnerMoves,
                    winner = modeStr,
                    mode = when (mode) {
                        Mode.VS_CPU -> getString(R.string.mode_1vscpu)
                        Mode.TWO_PLAYERS -> getString(R.string.mode_1vs1)
                    },
                    timestamp = System.currentTimeMillis()
                ))

                // Show win quip
                val winQuips = arrayOf(
                    R.string.win_quip_1,
                    R.string.win_quip_2,
                    R.string.win_quip_3,
                    R.string.win_quip_4
                )
                cpuQuip.text = getString(winQuips[random.nextInt(winQuips.size)])
                cpuQuip.setTextColor(resources.getColor(R.color.win_green, theme))
                cpuQuip.visibility = View.VISIBLE
                cpuQuip.alpha = 0f
                cpuQuip.animate().alpha(1f).setDuration(300).start()
            }
            GameResult.NoLegalMove -> {
                playLossSound()
            }
            GameResult.Ongoing -> Unit
        }
        renderAll()
    }

    private fun calculateWinnerMoves(winner: Player): Int {
        return if (winner == Player.ONE) state.playerOneTurnCount else state.playerTwoTurnCount
    }

    private fun renderAll() {
        renderMode()
        renderTurnAndPhase()
        renderStreak()
    }

    private fun renderMode() {
        modeText.text = when (mode) {
            Mode.VS_CPU -> getString(R.string.mode_one_vs_cpu)
            Mode.TWO_PLAYERS -> getString(R.string.mode_one_vs_one)
        }
    }

    private fun renderTurnAndPhase() {
        val teal = resources.getColor(R.color.teal_glow, theme)
        val ember = resources.getColor(R.color.ember_glow, theme)
        val grey = resources.getColor(R.color.text_muted, theme)

        when (val r = state.result) {
            GameResult.Ongoing -> {
                val bannerKey = "${mode.name}:${state.currentPlayer.name}"
                if (bannerKey != lastTurnBannerKey) {
                    lastTurnBannerKey = bannerKey
                    val phrases = when {
                        mode == Mode.VS_CPU && state.currentPlayer == Player.ONE -> intArrayOf(
                            R.string.turn_you_1, R.string.turn_you_2, R.string.turn_you_3
                        )
                        mode == Mode.TWO_PLAYERS && state.currentPlayer == Player.ONE -> intArrayOf(
                            R.string.turn_player_one_1, R.string.turn_player_one_2, R.string.turn_player_one_3
                        )
                        mode == Mode.TWO_PLAYERS -> intArrayOf(
                            R.string.turn_player_two_1, R.string.turn_player_two_2, R.string.turn_player_two_3
                        )
                        else -> intArrayOf(R.string.turn_cpu_thinking)
                    }
                    turnBanner.text = getString(phrases[random.nextInt(phrases.size)])
                }
                if (mode == Mode.VS_CPU) {
                    if (state.currentPlayer == Player.ONE) {
                        turnBanner.setTextColor(teal)
                    } else {
                        turnBanner.setTextColor(ember)
                    }
                } else {
                    if (state.currentPlayer == Player.ONE) {
                        turnBanner.setTextColor(teal)
                    } else {
                        turnBanner.setTextColor(ember)
                    }
                }

                // Phase hint
                phaseHint.text = when (state.phase) {
                    GamePhase.Placement -> getString(R.string.phase_placement)
                    GamePhase.Movement -> getString(R.string.phase_movement)
                }
                phaseHint.visibility = View.VISIBLE
            }
            is GameResult.Won -> {
                lastTurnBannerKey = null
                val winner = r.player
                val isPlayerOne = winner == Player.ONE
                if (mode == Mode.VS_CPU) {
                    turnBanner.text = if (isPlayerOne) getString(R.string.result_win_you) else getString(R.string.result_win_cpu)
                    turnBanner.setTextColor(if (isPlayerOne) teal else ember)
                } else {
                    turnBanner.text = if (isPlayerOne) getString(R.string.result_win_player_one) else getString(R.string.result_win_player_two)
                    turnBanner.setTextColor(if (isPlayerOne) teal else ember)
                }
                phaseHint.visibility = View.GONE
            }
            GameResult.NoLegalMove -> {
                turnBanner.text = getString(R.string.result_stalemate)
                turnBanner.setTextColor(grey)
                phaseHint.visibility = View.GONE
            }
        }
    }

    private fun renderStreak() {
        if (streak > 0) {
            streakText.text = getString(R.string.streak_label, streak)
            streakText.visibility = View.VISIBLE
        } else {
            streakText.visibility = View.GONE
        }
    }

    private fun cancelPendingCpu(incrementGeneration: Boolean) {
        cpuMoveRunnable?.let(handler::removeCallbacks)
        cpuMoveRunnable = null
        if (incrementGeneration) cpuGeneration++
        cpuPending = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_GAME, GameEngine.encodeState(state))
        outState.putString(STATE_MODE, mode.name)
        outState.putBoolean(STATE_CPU_PENDING, cpuPending)
        outState.putBoolean(STATE_GAME_STARTED, gameStarted)
        outState.putInt(STATE_GEN, cpuGeneration)
        outState.putBoolean(STATE_DRAWER_OPEN, drawerOpen)
        outState.putInt(STATE_STREAK, streak)
        outState.putBoolean(STATE_HOME_VISIBLE, homeVisible)
        outState.putInt(STATE_SELECTED_POINT, boardView.selectedPoint)
        outState.putInt(STATE_RULE_VERSION, RULE_VERSION)
        lastWinner?.let { outState.putString(STATE_LAST_WINNER, it.name) }
    }

    private fun restoreState(bundle: Bundle) {
        val gameStr = bundle.getString(STATE_GAME)
        val modeStr = bundle.getString(STATE_MODE)
        val pending = bundle.getBoolean(STATE_CPU_PENDING, false)
        val started = bundle.getBoolean(STATE_GAME_STARTED, false)
        cpuGeneration = bundle.getInt(STATE_GEN, 0)
        streak = bundle.getInt(STATE_STREAK, 0)
        val lastWinnerStr = bundle.getString(STATE_LAST_WINNER)
        lastWinner = lastWinnerStr?.let { Player.valueOf(it) }

        val restoredState = gameStr?.let { GameEngine.decodeState(it) }
        val restoredMode = modeStr?.let { Mode.valueOf(it) }
        val rulesChanged = bundle.getInt(STATE_RULE_VERSION, 1) < RULE_VERSION

        if (restoredState == null || restoredMode == null) {
            homeVisible = true
            return
        }

        mode = restoredMode
        state = if (rulesChanged || restoredState.phase == GamePhase.Placement) {
            GameEngine.initialState()
        } else {
            restoredState
        }
        gameStarted = started && !rulesChanged
        cpuPending = false
        boardView.setState(state, animate = false)

        // Restore selection if in movement phase
        if (state.phase == GamePhase.Movement) {
            val selectedPoint = bundle.getInt(STATE_SELECTED_POINT, -1)
            if (selectedPoint in 0..8 && state.board[selectedPoint] == state.currentPlayer) {
                boardView.setSelectedPoint(selectedPoint)
            }
        }

        if (pending && !rulesChanged) {
            cpuPending = true
        }
    }

    override fun onStop() {
        cancelPendingCpu(incrementGeneration = true)
        super.onStop()
    }

    override fun onDestroy() {
        cancelPendingCpu(incrementGeneration = true)
        handler.removeCallbacksAndMessages(null)
        toneGenerator?.release()
        toneGenerator = null
        super.onDestroy()
    }
}
