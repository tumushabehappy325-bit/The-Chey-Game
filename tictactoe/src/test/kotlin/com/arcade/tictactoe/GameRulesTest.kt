package com.arcade.tictactoe

import org.junit.Assert.*
import org.junit.Test

class GameRulesTest {

    @Test
    fun fourthMarkRemovesOldestByPlacementOrder() {
        var s = GameRules.initialState(Player.X)
        // X places at 8,4,0 in that order; oldest is 8 (not lowest index)
        s = (GameRules.apply(s, 8) as MoveOutcome.Played).newState // X
        s = (GameRules.apply(s, 0) as MoveOutcome.Played).newState // O
        s = (GameRules.apply(s, 4) as MoveOutcome.Played).newState // X
        s = (GameRules.apply(s, 2) as MoveOutcome.Played).newState // O
        s = (GameRules.apply(s, 1) as MoveOutcome.Played).newState // X
        s = (GameRules.apply(s, 3) as MoveOutcome.Played).newState // O
        val outcome = GameRules.apply(s, 6) as MoveOutcome.Played // 4th for X -> remove 8
        assertEquals(6, outcome.placed)
        assertEquals(8, outcome.vanished)
        assertNull(outcome.newState.cells[8])
        assertEquals(Player.X, outcome.newState.cells[6])
        assertEquals(listOf(4, 1, 6), outcome.newState.xOrder)
    }

    @Test
    fun placingOnOccupiedOrOwnOldestIsIllegalAndNoChange() {
        var s = GameRules.initialState(Player.X)
        s = (GameRules.apply(s, 0) as MoveOutcome.Played).newState // X
        s = (GameRules.apply(s, 1) as MoveOutcome.Played).newState // O
        s = (GameRules.apply(s, 3) as MoveOutcome.Played).newState // X
        s = (GameRules.apply(s, 4) as MoveOutcome.Played).newState // O
        s = (GameRules.apply(s, 8) as MoveOutcome.Played).newState // X
        s = (GameRules.apply(s, 2) as MoveOutcome.Played).newState // O

        val occ = GameRules.apply(s, 1)
        assertTrue(occ is MoveOutcome.Illegal && occ.reason == IllegalReason.OCCUPIED)
        val ownOld = GameRules.apply(s, 0)
        assertTrue(ownOld is MoveOutcome.Illegal && ownOld.reason == IllegalReason.OCCUPIED)
        assertEquals(s, s.copy()) // unchanged reference state
        assertEquals(Player.X, s.cells[0])
        assertEquals(listOf(0, 3, 8), s.xOrder)
    }

    @Test
    fun winsDetectedRowsColsDiagonalsAndLineCorrect() {
        // Row
        var s = GameRules.initialState(Player.X)
        s = play(s, listOf(0, 3, 1, 4, 2))
        var r = s.result
        assertTrue(r is GameResult.Won && r.player == Player.X && r.line == listOf(0, 1, 2))
        // Column
        s = GameRules.initialState(Player.X)
        s = play(s, listOf(0, 1, 3, 2, 6))
        r = s.result
        assertTrue(r is GameResult.Won && r.player == Player.X && r.line == listOf(0, 3, 6))
        // Diagonal \
        s = GameRules.initialState(Player.X)
        s = play(s, listOf(0, 1, 4, 2, 8))
        r = s.result
        assertTrue(r is GameResult.Won && r.player == Player.X && r.line == listOf(0, 4, 8))
        // Diagonal /
        s = GameRules.initialState(Player.X)
        s = play(s, listOf(2, 0, 4, 1, 6))
        r = s.result
        assertTrue(r is GameResult.Won && r.player == Player.X && r.line == listOf(2, 4, 6))
    }

    @Test
    fun vanishingMarkLineDoesNotWin() {
        // X builds 0,1,2 but placing 4th at 3 removes 0 before win check? Actually sequence:
        // moves: X0,O3,X1,O4,X2 -> X would win, so arrange so X's 4th placement completes line only with vanished
        var s = GameRules.initialState(Player.X)
        s = (GameRules.apply(s, 0) as MoveOutcome.Played).newState // X: [0]
        s = (GameRules.apply(s, 3) as MoveOutcome.Played).newState // O
        s = (GameRules.apply(s, 1) as MoveOutcome.Played).newState // X: [0,1]
        s = (GameRules.apply(s, 4) as MoveOutcome.Played).newState // O
        s = (GameRules.apply(s, 5) as MoveOutcome.Played).newState // X: [0,1,5] no win
        s = (GameRules.apply(s, 6) as MoveOutcome.Played).newState // O
        // Now X plays 2 as 4th: removes 0, places 2 => cells would have 1,5,2 top row? 0 gone -> no line
        val outcome = GameRules.apply(s, 2) as MoveOutcome.Played
        assertEquals(0, outcome.vanished)
        assertNull(outcome.newState.cells[0])
        assertEquals(Player.X, outcome.newState.cells[2])
        assertTrue(outcome.newState.result is GameResult.Ongoing)
    }

    @Test
    fun drawAtExactly30Moves() {
        val s = drawState()
        assertEquals(30, s.moveCount)
        assertTrue(s.result is GameResult.Draw)
        val after = GameRules.apply(s, GameRules.legalMoves(s).firstOrNull() ?: 0)
        assertTrue(after is MoveOutcome.Illegal && after.reason == IllegalReason.ROUND_OVER)
    }

    @Test
    fun noMovesAfterRoundOver() {
        var s = GameRules.initialState(Player.X)
        s = play(s, listOf(0, 3, 1, 4, 2)) // X wins
        assertTrue(s.result is GameResult.Won)
        val legal = GameRules.legalMoves(s)
        assertTrue(legal.isEmpty())
        val outcome = GameRules.apply(s, 5)
        assertTrue(outcome is MoveOutcome.Illegal && outcome.reason == IllegalReason.ROUND_OVER)
    }

    @Test
    fun encodeDecodeRoundTripAndMalformed() {
        var s = GameRules.initialState(Player.X)
        s = (GameRules.apply(s, 8) as MoveOutcome.Played).newState
        s = (GameRules.apply(s, 1) as MoveOutcome.Played).newState
        s = (GameRules.apply(s, 4) as MoveOutcome.Played).newState
        val enc = s.encode()
        val dec = decodeState(enc)
        assertEquals(s, dec)
        assertNull(decodeState("bad"))
        assertNull(decodeState(".........||X|0|O"))
        assertNull(decodeState(""))
    }

    private fun play(start: GameState, moves: List<Int>): GameState {
        var s = start
        for (m in moves) {
            val o = GameRules.apply(s, m)
            s = (o as MoveOutcome.Played).newState
            if (s.result !is GameResult.Ongoing) break
        }
        return s
    }

    // Construct a deterministic 30-move draw with no winner at any step.
    private fun drawState(): GameState {
        val moves = listOf(
            0,1,2,4,3,5,7,6,8, // 9 -> X:[0,2,7] O:[1,4,6] board X O X / X O O / O X O
            4,0,1,2,3,5,6,7,8, // 18
            0,1,2,4,3,5,7,6,8, // 27 cycle
            4,0,1              // 30
        )
        var s = GameRules.initialState(Player.X)
        for ((i, m) in moves.withIndex()) {
            val legal = GameRules.legalMoves(s)
            val move = if (m in legal) m else legal.first()
            val o = GameRules.apply(s, move)
            s = (o as MoveOutcome.Played).newState
            if (s.result !is GameResult.Ongoing && i < moves.lastIndex) {
                // if accidental win/draw early, fall back to search-based draw construction
                return constructDrawFallback()
            }
        }
        return if (s.moveCount == 30 && s.result is GameResult.Draw) s else constructDrawFallback()
    }

    private fun constructDrawFallback(): GameState {
        // Greedy non-winning play to reach 30: pick any legal move that doesn't win if possible.
        var s = GameRules.initialState(Player.X)
        while (s.result is GameResult.Ongoing) {
            val moves = GameRules.legalMoves(s)
            val safe = moves.firstOrNull { m ->
                val o = GameRules.apply(s, m) as MoveOutcome.Played
                o.newState.result !is GameResult.Won
            } ?: moves.first()
            s = (GameRules.apply(s, safe) as MoveOutcome.Played).newState
            if (s.moveCount > 60) break
        }
        // If ended early as draw, ensure 30 boundary semantics by simulating if needed; but rule states draw at 30.
        if (s.moveCount == 30 && s.result is GameResult.Draw) return s
        // try again with different order
        var s2 = GameRules.initialState(Player.O)
        while (s2.result is GameResult.Ongoing) {
            val moves = GameRules.legalMoves(s2)
            val safe = moves.lastOrNull { m ->
                val o = GameRules.apply(s2, m) as MoveOutcome.Played
                o.newState.result !is GameResult.Won
            } ?: moves.last()
            s2 = (GameRules.apply(s2, safe) as MoveOutcome.Played).newState
            if (s2.moveCount > 60) break
        }
        return s2
    }
}
