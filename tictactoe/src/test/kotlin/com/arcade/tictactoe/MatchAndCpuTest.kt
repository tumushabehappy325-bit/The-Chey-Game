package com.arcade.tictactoe

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MatchAndCpuTest {

    @Test
    fun matchFirstTo3AlternatesAndDrawsDoNotScore() {
        val m = MatchEngine()
        assertEquals(Player.X, m.starter)
        assertEquals(1, m.roundNumber)
        m.recordResult(GameResult.Won(Player.X, listOf(0, 1, 2)))
        m.startNextRound()
        assertEquals(Player.O, m.starter)
        assertEquals(2, m.roundNumber)
        m.recordResult(GameResult.Draw)
        assertEquals(1, m.xWins)
        assertEquals(0, m.oWins)
        assertEquals(1, m.draws)
        m.startNextRound()
        assertEquals(Player.X, m.starter)
        m.recordResult(GameResult.Won(Player.X, listOf(0, 1, 2)))
        m.startNextRound()
        m.recordResult(GameResult.Won(Player.X, listOf(0, 1, 2)))
        assertTrue(m.isMatchOver())
        assertEquals(Player.X, m.matchWinner())
    }

    @Test
    fun tacticianTakesWinBlocksAndAlwaysLegal() {
        // immediate win for X: top row X at 0,1
        var s = stateWith(mapOf(0 to Player.X, 1 to Player.X, 3 to Player.O, 4 to Player.O), Player.X, listOf(0,1), listOf(3,4), 4)
        assertEquals(2, CpuPlayer.chooseMove(s, Difficulty.TACTICIAN, Random(1)))

        // block O immediate win
        s = stateWith(mapOf(0 to Player.O, 1 to Player.O, 3 to Player.X, 7 to Player.X), Player.X, listOf(3,7), listOf(0,1), 4)
        val m = CpuPlayer.chooseMove(s, Difficulty.TACTICIAN, Random(2))
        assertEquals(2, m)

        // always legal over 500 random positions
        val rng = Random(123)
        repeat(500) {
            val rs = randomReachableState(rng, 40)
            if (rs.result is GameResult.Ongoing) {
                val legal = GameRules.legalMoves(rs)
                if (legal.isNotEmpty()) {
                    val move = CpuPlayer.chooseMove(rs, Difficulty.TACTICIAN, Random(rng.nextInt()))
                    assertTrue("move $move not in $legal", move in legal)
                }
            }
        }
    }

    @Test
    fun oracleTakesWinBlocksAndAlwaysLegal() {
        var s = stateWith(mapOf(0 to Player.X, 1 to Player.X, 3 to Player.O, 4 to Player.O), Player.X, listOf(0,1), listOf(3,4), 4)
        assertEquals(2, CpuPlayer.chooseMove(s, Difficulty.ORACLE, Random(1)))

        s = stateWith(mapOf(0 to Player.O, 1 to Player.O, 3 to Player.X, 7 to Player.X), Player.X, listOf(3,7), listOf(0,1), 4)
        assertEquals(2, CpuPlayer.chooseMove(s, Difficulty.ORACLE, Random(2)))

        val rng = Random(321)
        repeat(120) {
            val rs = randomReachableState(rng, 30)
            if (rs.result is GameResult.Ongoing) {
                val legal = GameRules.legalMoves(rs)
                if (legal.isNotEmpty()) {
                    val move = CpuPlayer.chooseMove(rs, Difficulty.ORACLE, Random(rng.nextInt()))
                    assertTrue(move in legal)
                }
            }
        }
    }

    @Test
    fun strengthOracleVsRookieAndTactician() {
        val seedBase = 42
        // Oracle vs Rookie 100 games, Oracle plays both sides, zero losses
        var oracleLossesVsRookie = 0
        for (i in 0 until 100) {
            val oraclePlays = if (i % 2 == 0) Player.X else Player.O
            val res = playGame(Difficulty.ORACLE, Difficulty.ROOKIE, oraclePlays, Random(seedBase + i))
            if (res is GameResult.Won && res.player != oraclePlays) oracleLossesVsRookie++
        }
        assertEquals(0, oracleLossesVsRookie)

        // Oracle vs Tactician 100 games, at most 5 losses
        var oracleLossesVsTac = 0
        for (i in 0 until 100) {
            val oraclePlays = if (i % 2 == 0) Player.X else Player.O
            val res = playGame(Difficulty.ORACLE, Difficulty.TACTICIAN, oraclePlays, Random(seedBase + 1000 + i))
            if (res is GameResult.Won && res.player != oraclePlays) oracleLossesVsTac++
        }
        assertTrue("Oracle losses vs Tactician: $oracleLossesVsTac", oracleLossesVsTac <= 5)
    }

    private fun playGame(oracleDiff: Difficulty, otherDiff: Difficulty, oraclePlays: Player, rng: Random): GameResult {
        var s = GameRules.initialState(Player.X)
        var guard = 0
        while (s.result is GameResult.Ongoing && guard < 200) {
            val diff = if (s.toMove == oraclePlays) oracleDiff else otherDiff
            val move = CpuPlayer.chooseMove(s, diff, rng)
            val o = GameRules.apply(s, move)
            if (o !is MoveOutcome.Played) break
            s = o.newState
            guard++
        }
        return s.result
    }

    private fun stateWith(cellsMap: Map<Int, Player>, toMove: Player, xOrder: List<Int>, oOrder: List<Int>, moveCount: Int): GameState {
        val cells = MutableList<Player?>(9) { null }
        for ((k, v) in cellsMap) cells[k] = v
        return GameState(cells, xOrder, oOrder, toMove, moveCount, GameResult.Ongoing)
    }

    private fun randomReachableState(rng: Random, maxMoves: Int): GameState {
        var s = GameRules.initialState(if (rng.nextBoolean()) Player.X else Player.O)
        val steps = rng.nextInt(maxMoves + 1)
        repeat(steps) {
            if (s.result !is GameResult.Ongoing) return s
            val legal = GameRules.legalMoves(s)
            if (legal.isEmpty()) return s
            val m = legal[rng.nextInt(legal.size)]
            val o = GameRules.apply(s, m) as? MoveOutcome.Played ?: return s
            s = o.newState
        }
        return s
    }
}
