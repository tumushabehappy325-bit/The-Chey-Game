package com.teba.tapaline

import kotlin.random.Random

enum class Player { ONE, TWO }

sealed class GamePhase {
    object Placement : GamePhase()
    object Movement : GamePhase()
}

sealed class GameResult {
    object Ongoing : GameResult()
    data class Won(val player: Player, val line: List<Int>) : GameResult()
    object NoLegalMove : GameResult()
}

data class GameState(
    val board: List<Player?>,
    val playerOnePieces: List<Int>,
    val playerTwoPieces: List<Int>,
    val currentPlayer: Player,
    val phase: GamePhase,
    val moveCount: Int,
    val result: GameResult,
    val playerOneTurnCount: Int = 0,
    val playerTwoTurnCount: Int = 0
) {
    val playerOnePieceCount: Int get() = playerOnePieces.size
    val playerTwoPieceCount: Int get() = playerTwoPieces.size
    val totalPiecesPlaced: Int get() = playerOnePieceCount + playerTwoPieceCount
}

enum class IllegalReason {
    OCCUPIED,
    NOT_YOUR_PIECE,
    NOT_ADJACENT,
    WRONG_PHASE,
    GAME_OVER,
    INVALID_POINT
}

sealed class MoveOutcome {
    data class Illegal(val reason: IllegalReason) : MoveOutcome()
    data class Played(
        val newState: GameState,
        val from: Int?,
        val to: Int,
        val phaseChanged: Boolean
    ) : MoveOutcome()
}

object GameEngine {
    private val neighbours = mapOf(
        0 to listOf(1, 3, 4),
        1 to listOf(0, 2, 4),
        2 to listOf(1, 5, 4),
        3 to listOf(0, 6, 4),
        4 to listOf(0, 1, 2, 3, 5, 6, 7, 8),
        5 to listOf(2, 8, 4),
        6 to listOf(3, 7, 4),
        7 to listOf(6, 8, 4),
        8 to listOf(5, 7, 4)
    )

    private val winLines = listOf(
        listOf(0, 1, 2),
        listOf(3, 4, 5),
        listOf(6, 7, 8),
        listOf(0, 3, 6),
        listOf(1, 4, 7),
        listOf(2, 5, 8),
        listOf(0, 4, 8),
        listOf(2, 4, 6)
    )

    fun initialState(): GameState {
        val playerOnePieces = listOf(0, 3, 6)
        val playerTwoPieces = listOf(2, 5, 8)
        val board = MutableList<Player?>(9) { null }
        playerOnePieces.forEach { board[it] = Player.ONE }
        playerTwoPieces.forEach { board[it] = Player.TWO }
        return GameState(
            board = board,
            playerOnePieces = playerOnePieces,
            playerTwoPieces = playerTwoPieces,
            currentPlayer = Player.ONE,
            phase = GamePhase.Movement,
            moveCount = 0,
            result = GameResult.Ongoing
        )
    }

    fun getNeighbours(point: Int): List<Int> = neighbours[point] ?: emptyList()

    fun getConnections(): List<Pair<Int, Int>> = neighbours.flatMap { (from, destinations) ->
        destinations.filter { it > from }.map { from to it }
    }

    fun getWinLines(): List<List<Int>> = winLines

    fun checkWin(board: List<Player?>, player: Player): List<Int>? {
        val startingEdge = when (player) {
            Player.ONE -> listOf(0, 3, 6)
            Player.TWO -> listOf(2, 5, 8)
        }
        return winLines.firstOrNull { line ->
            line != startingEdge && line.all { board[it] == player }
        }
    }

    private fun checkWinAndCreateState(state: GameState, player: Player): Pair<GameState, Boolean> {
        val winLine = checkWin(state.board, player)
        if (winLine != null) {
            val newState = state.copy(result = GameResult.Won(player, winLine))
            return newState to true
        }
        return state to false
    }

    fun legalPlacements(state: GameState): List<Int> {
        if (state.result !is GameResult.Ongoing) return emptyList()
        if (state.phase != GamePhase.Placement) return emptyList()
        return state.board.indices.filter { state.board[it] == null }
    }

    fun legalMoves(state: GameState): List<Pair<Int, Int>> {
        if (state.result !is GameResult.Ongoing) return emptyList()
        if (state.phase != GamePhase.Movement) return emptyList()

        val (myPieces, oppPieces) = if (state.currentPlayer == Player.ONE) {
            state.playerOnePieces to state.playerTwoPieces
        } else {
            state.playerTwoPieces to state.playerOnePieces
        }

        val occupied = oppPieces.toSet() + myPieces.toSet()
        val moves = mutableListOf<Pair<Int, Int>>()

        for (from in myPieces) {
            for (to in neighbours[from] ?: emptyList()) {
                if (to !in occupied) {
                    moves.add(from to to)
                }
            }
        }
        return moves
    }

    fun hasLegalMove(state: GameState): Boolean = legalMoves(state).isNotEmpty()

    fun passTurn(state: GameState): GameState {
        if (state.phase != GamePhase.Movement || state.result !is GameResult.Ongoing || hasLegalMove(state)) return state
        val nextPlayer = if (state.currentPlayer == Player.ONE) Player.TWO else Player.ONE
        return state.copy(currentPlayer = nextPlayer)
    }

    fun applyPlacement(state: GameState, point: Int): MoveOutcome {
        if (state.result !is GameResult.Ongoing) return MoveOutcome.Illegal(IllegalReason.GAME_OVER)
        if (state.phase != GamePhase.Placement) return MoveOutcome.Illegal(IllegalReason.WRONG_PHASE)
        if (point !in 0..8) return MoveOutcome.Illegal(IllegalReason.INVALID_POINT)
        if (state.board[point] != null) return MoveOutcome.Illegal(IllegalReason.OCCUPIED)

        val board = state.board.toMutableList()
        val (myPieces, oppPieces) = if (state.currentPlayer == Player.ONE) {
            state.playerOnePieces.toMutableList() to state.playerTwoPieces
        } else {
            state.playerTwoPieces.toMutableList() to state.playerOnePieces
        }

        board[point] = state.currentPlayer
        myPieces.add(point)

        var newPhase = state.phase
        var phaseChanged = false
        if (state.totalPiecesPlaced + 1 == 6) {
            newPhase = GamePhase.Movement
            phaseChanged = true
        }

        val nextPlayer = when (state.currentPlayer) {
            Player.ONE -> Player.TWO
            Player.TWO -> Player.ONE
        }

        val intermediateState = GameState(
            board = board,
            playerOnePieces = if (state.currentPlayer == Player.ONE) myPieces else oppPieces.toMutableList(),
            playerTwoPieces = if (state.currentPlayer == Player.TWO) myPieces else oppPieces.toMutableList(),
            currentPlayer = nextPlayer,
            phase = newPhase,
            moveCount = state.moveCount + 1,
            result = GameResult.Ongoing,
            playerOneTurnCount = state.playerOneTurnCount + if (state.currentPlayer == Player.ONE) 1 else 0,
            playerTwoTurnCount = state.playerTwoTurnCount + if (state.currentPlayer == Player.TWO) 1 else 0
        )

        val (finalState, _) = checkWinAndCreateState(intermediateState, state.currentPlayer)
        return MoveOutcome.Played(finalState, null, point, phaseChanged)
    }

    fun applyMove(state: GameState, from: Int, to: Int): MoveOutcome {
        if (state.result !is GameResult.Ongoing) return MoveOutcome.Illegal(IllegalReason.GAME_OVER)
        if (state.phase != GamePhase.Movement) return MoveOutcome.Illegal(IllegalReason.WRONG_PHASE)
        if (from !in 0..8 || to !in 0..8) return MoveOutcome.Illegal(IllegalReason.INVALID_POINT)
        if (to !in (neighbours[from] ?: emptyList())) return MoveOutcome.Illegal(IllegalReason.NOT_ADJACENT)

        val (myPieces, oppPieces) = if (state.currentPlayer == Player.ONE) {
            state.playerOnePieces to state.playerTwoPieces
        } else {
            state.playerTwoPieces to state.playerOnePieces
        }

        if (from !in myPieces) return MoveOutcome.Illegal(IllegalReason.NOT_YOUR_PIECE)
        if (state.board[to] != null) return MoveOutcome.Illegal(IllegalReason.OCCUPIED)

        val board = state.board.toMutableList()
        val newMyPieces = myPieces.toMutableList()
        newMyPieces.remove(from)
        newMyPieces.add(to)

        board[from] = null
        board[to] = state.currentPlayer

        val nextPlayer = when (state.currentPlayer) {
            Player.ONE -> Player.TWO
            Player.TWO -> Player.ONE
        }

        val intermediateState = GameState(
            board = board,
            playerOnePieces = if (state.currentPlayer == Player.ONE) newMyPieces else oppPieces.toMutableList(),
            playerTwoPieces = if (state.currentPlayer == Player.TWO) newMyPieces else oppPieces.toMutableList(),
            currentPlayer = nextPlayer,
            phase = GamePhase.Movement,
            moveCount = state.moveCount + 1,
            result = GameResult.Ongoing,
            playerOneTurnCount = state.playerOneTurnCount + if (state.currentPlayer == Player.ONE) 1 else 0,
            playerTwoTurnCount = state.playerTwoTurnCount + if (state.currentPlayer == Player.TWO) 1 else 0
        )

        val (finalState, _) = checkWinAndCreateState(intermediateState, state.currentPlayer)
        return MoveOutcome.Played(finalState, from, to, false)
    }

    fun encodeState(state: GameState): String {
        val cellStr = state.board.joinToString("") { c ->
            when (c) {
                Player.ONE -> "1"
                Player.TWO -> "2"
                null -> "."
            }
        }
        val p1 = state.playerOnePieces.joinToString(",")
        val p2 = state.playerTwoPieces.joinToString(",")
        val res = when (val r = state.result) {
            GameResult.Ongoing -> "O"
            is GameResult.Won -> "W:${r.player.name}:${r.line.joinToString(",")}"
            GameResult.NoLegalMove -> "N"
        }
        return listOf(
            cellStr, p1, p2, state.currentPlayer.name, state.phase.javaClass.simpleName,
            state.moveCount.toString(), res, state.playerOneTurnCount.toString(), state.playerTwoTurnCount.toString()
        ).joinToString("|")
    }

    fun decodeState(s: String): GameState? {
        return try {
            val parts = s.split("|")
            if (parts.size != 9) return null
            val cellStr = parts[0]
            if (cellStr.length != 9) return null
            val board = cellStr.map { ch ->
                when (ch) {
                    '1' -> Player.ONE
                    '2' -> Player.TWO
                    '.' -> null
                    else -> return null
                }
            }
            val p1 = parseIntList(parts[1]) ?: return null
            val p2 = parseIntList(parts[2]) ?: return null
            val currentPlayer = Player.valueOf(parts[3])
            val phase = when (parts[4]) {
                "Placement" -> GamePhase.Placement
                "Movement" -> GamePhase.Movement
                else -> return null
            }
            val moveCount = parts[5].toInt()
            val result = parseResult(parts[6]) ?: return null
            val playerOneTurnCount = parts[7].toInt()
            val playerTwoTurnCount = parts[8].toInt()
            if (p1.any { it !in 0..8 } || p2.any { it !in 0..8 }) return null
            if (playerOneTurnCount < 0 || playerTwoTurnCount < 0) return null
            GameState(board, p1, p2, currentPlayer, phase, moveCount, result, playerOneTurnCount, playerTwoTurnCount)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseIntList(s: String): List<Int>? {
        if (s.isEmpty()) return emptyList()
        return try {
            s.split(",").map { it.toInt() }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseResult(s: String): GameResult? {
        return when {
            s == "O" -> GameResult.Ongoing
            s == "N" -> GameResult.NoLegalMove
            s.startsWith("W:") -> {
                val p = s.split(":")
                if (p.size != 3) return null
                val player = Player.valueOf(p[1])
                val line = parseIntList(p[2]) ?: return null
                if (line.size != 3) return null
                GameResult.Won(player, line)
            }
            else -> null
        }
    }
}

object CpuPlayer {
    fun chooseMove(state: GameState, random: Random): Pair<Int, Int>? {
        val moves = GameEngine.legalMoves(state)
        if (moves.isEmpty()) return null

        // Priority 1: Win now
        val winningMoves = moves.filter { (from, to) ->
            val outcome = GameEngine.applyMove(state, from, to)
            outcome is MoveOutcome.Played && outcome.newState.result is GameResult.Won && outcome.newState.result.player == Player.TWO
        }
        if (winningMoves.isNotEmpty()) return winningMoves[random.nextInt(winningMoves.size)]

        // Priority 2: Block opponent's immediate win
        val safeMoves = moves.filter { (from, to) ->
            val outcome = GameEngine.applyMove(state, from, to)
            if (outcome !is MoveOutcome.Played) return@filter false
            val after = outcome.newState
            if (after.result !is GameResult.Ongoing) return@filter true
            val oppMoves = GameEngine.legalMoves(after)
            return@filter oppMoves.none { (of, ot) ->
                val r = GameEngine.applyMove(after, of, ot)
                r is MoveOutcome.Played && r.newState.result is GameResult.Won && r.newState.result.player == Player.ONE
            }
        }
        if (safeMoves.isNotEmpty() && safeMoves.size < moves.size) {
            return safeMoves[random.nextInt(safeMoves.size)]
        }

        // Priority 3: Take centre during placement (handled in placement phase)
        // Priority 4: In movement, avoid moves that let opponent win next turn (done above)
        // Priority 5: Random legal move
        return moves[random.nextInt(moves.size)]
    }

    fun choosePlacement(state: GameState, random: Random): Int? {
        val placements = GameEngine.legalPlacements(state)
        if (placements.isEmpty()) return null

        // Priority 1: Win now
        val winningPlacements = placements.filter { point ->
            val outcome = GameEngine.applyPlacement(state, point)
            outcome is MoveOutcome.Played && outcome.newState.result is GameResult.Won && outcome.newState.result.player == Player.TWO
        }
        if (winningPlacements.isNotEmpty()) return winningPlacements[random.nextInt(winningPlacements.size)]

        // Priority 2: Block opponent's immediate win
        val opponentState = state.copy(currentPlayer = Player.ONE)
        val opponentCanWin = GameEngine.legalPlacements(opponentState).any { point ->
            val outcome = GameEngine.applyPlacement(opponentState, point)
            outcome is MoveOutcome.Played && outcome.newState.result is GameResult.Won && outcome.newState.result.player == Player.ONE
        }
        if (opponentCanWin) {
            val blockingPlacements = placements.filter { point ->
                val outcome = GameEngine.applyPlacement(state, point)
                if (outcome !is MoveOutcome.Played) return@filter false
                GameEngine.legalPlacements(outcome.newState).none { op ->
                    val response = GameEngine.applyPlacement(outcome.newState, op)
                    response is MoveOutcome.Played && response.newState.result is GameResult.Won && response.newState.result.player == Player.ONE
                }
            }
            if (blockingPlacements.isNotEmpty()) return blockingPlacements[random.nextInt(blockingPlacements.size)]
        }

        // Priority 3: Take centre during placement
        if (4 in placements) return 4

        // Priority 4/5: Random
        return placements[random.nextInt(placements.size)]
    }
}
