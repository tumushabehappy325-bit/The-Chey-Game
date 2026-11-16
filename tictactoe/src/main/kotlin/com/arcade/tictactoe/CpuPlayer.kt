package com.arcade.tictactoe

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Difficulty { ROOKIE, TACTICIAN, ORACLE }

object CpuPlayer {

    fun chooseMove(state: GameState, difficulty: Difficulty, random: Random): Int {
        val moves = GameRules.legalMoves(state)
        if (moves.isEmpty()) return -1
        return when (difficulty) {
            Difficulty.ROOKIE -> moves[random.nextInt(moves.size)]
            Difficulty.TACTICIAN -> tactician(state, moves, random)
            Difficulty.ORACLE -> oracle(state, moves, random)
        }
    }

    private fun tactician(state: GameState, moves: List<Int>, random: Random): Int {
        val me = state.toMove
        val opp = me.other()

        val winning = moves.filter { isWinningMove(state, it, me) }
        if (winning.isNotEmpty()) return winning[random.nextInt(winning.size)]

        val safeMoves = moves.filter { !isImmediateWinForOpponentAfter(state, it, opp) }
        if (safeMoves.isNotEmpty() && safeMoves.size < moves.size) {
            return safeMoves[random.nextInt(safeMoves.size)]
        }

        val forkMoves = moves.filter { createsTwoThreats(state, it, me) >= 2 }
        if (forkMoves.isNotEmpty()) return forkMoves[random.nextInt(forkMoves.size)]

        val preference = listOf(4, 0, 2, 6, 8, 1, 3, 5, 7)
        val ordered = moves.sortedBy { preference.indexOf(it) }
        val bestPref = preference.indexOf(ordered.first())
        val bestGroup = ordered.filter { preference.indexOf(it) == bestPref }
        if (bestGroup.size > 1 && random.nextInt(100) < 15) {
            return moves[random.nextInt(moves.size)]
        }
        return bestGroup[random.nextInt(bestGroup.size)]
    }

    private fun isWinningMove(state: GameState, move: Int, player: Player): Boolean {
        val outcome = GameRules.apply(state, move)
        if (outcome !is MoveOutcome.Played) return false
        return outcome.newState.result is GameResult.Won && (outcome.newState.result as GameResult.Won).player == player
    }

    private fun isImmediateWinForOpponentAfter(state: GameState, move: Int, opponent: Player): Boolean {
        val outcome = GameRules.apply(state, move)
        if (outcome !is MoveOutcome.Played) return false
        val after = outcome.newState
        if (after.result !is GameResult.Ongoing) return false
        val oppMoves = GameRules.legalMoves(after)
        return oppMoves.any { om ->
            val r = GameRules.apply(after, om)
            r is MoveOutcome.Played && r.newState.result is GameResult.Won && (r.newState.result as GameResult.Won).player == opponent
        }
    }

    private fun createsTwoThreats(state: GameState, move: Int, player: Player): Int {
        val outcome = GameRules.apply(state, move)
        if (outcome !is MoveOutcome.Played) return 0
        val after = outcome.newState
        if (after.result !is GameResult.Ongoing) return 0
        val threats = GameRules.legalMoves(after).count { m2 ->
            val r = GameRules.apply(after, m2)
            r is MoveOutcome.Played && r.newState.result is GameResult.Won && (r.newState.result as GameResult.Won).player == player
        }
        return if (threats >= 2) threats else 0
    }

    private fun oracle(state: GameState, moves: List<Int>, random: Random): Int {
        var bestScore = Int.MIN_VALUE
        var alpha = Int.MIN_VALUE / 2
        val beta = Int.MAX_VALUE / 2
        val bestMoves = mutableListOf<Int>()
        for (m in moves.shuffled(random)) {
            val outcome = GameRules.apply(state, m) as? MoveOutcome.Played ?: continue
            val score = -negamax(outcome.newState, 1, 6, -beta, -alpha, outcome.newState.toMove)
            if (score > bestScore) {
                bestScore = score
                bestMoves.clear()
                bestMoves.add(m)
            } else if (score == bestScore) {
                bestMoves.add(m)
            }
            alpha = max(alpha, score)
        }
        return if (bestMoves.isEmpty()) moves[random.nextInt(moves.size)] else bestMoves[random.nextInt(bestMoves.size)]
    }

    private fun negamax(state: GameState, ply: Int, maxDepth: Int, alphaInit: Int, beta: Int, perspective: Player): Int {
        when (val r = state.result) {
            is GameResult.Won -> return if (r.player == perspective) 1000 - ply else -1000 + ply
            GameResult.Draw -> return 0
            GameResult.Ongoing -> Unit
        }
        if (ply >= maxDepth) return heuristic(state, perspective)

        var alpha = alphaInit
        var best = Int.MIN_VALUE / 2
        val moves = GameRules.legalMoves(state)
        for (m in moves) {
            val outcome = GameRules.apply(state, m) as? MoveOutcome.Played ?: continue
            val score = -negamax(outcome.newState, ply + 1, maxDepth, -beta, -alpha, outcome.newState.toMove)
            if (score > best) best = score
            if (score > alpha) alpha = score
            if (alpha >= beta) break
        }
        return best
    }

    private val allLines = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6)
    )

    private fun heuristic(state: GameState, perspective: Player): Int {
        val opp = perspective.other()
        var score = 0
        for (line in allLines) {
            val mine = line.count { state.cells[it] == perspective }
            val theirs = line.count { state.cells[it] == opp }
            val empty = 3 - mine - theirs
            if (mine == 2 && empty == 1) score += 1
            if (theirs == 2 && empty == 1) score -= 1
            val myOld = GameRules.oldestMark(state, perspective)
            if (myOld != null && myOld in line && mine >= 1) score -= 3
        }
        if (state.cells[4] == perspective) score += 2
        if (state.cells[4] == opp) score -= 2
        return score
    }
}
