package com.teba.tapaline

import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {

    @Test
    fun testNeighbourMap() {
        assertEquals(listOf(1, 3, 4), GameEngine.getNeighbours(0))
        assertEquals(listOf(0, 2, 4), GameEngine.getNeighbours(1))
        assertEquals(listOf(1, 5, 4), GameEngine.getNeighbours(2))
        assertEquals(listOf(0, 6, 4), GameEngine.getNeighbours(3))
        assertEquals(listOf(0, 1, 2, 3, 5, 6, 7, 8), GameEngine.getNeighbours(4))
        assertEquals(listOf(2, 8, 4), GameEngine.getNeighbours(5))
        assertEquals(listOf(3, 7, 4), GameEngine.getNeighbours(6))
        assertEquals(listOf(6, 8, 4), GameEngine.getNeighbours(7))
        assertEquals(listOf(5, 7, 4), GameEngine.getNeighbours(8))
        assertTrue(GameEngine.getNeighbours(9).isEmpty())
    }

    @Test
    fun testWinLines() {
        val winLines = GameEngine.getWinLines()
        assertEquals(8, winLines.size)
        assertTrue(winLines.contains(listOf(0, 1, 2)))
        assertTrue(winLines.contains(listOf(3, 4, 5)))
        assertTrue(winLines.contains(listOf(6, 7, 8)))
        assertTrue(winLines.contains(listOf(0, 3, 6)))
        assertTrue(winLines.contains(listOf(1, 4, 7)))
        assertTrue(winLines.contains(listOf(2, 5, 8)))
        assertTrue(winLines.contains(listOf(0, 4, 8)))
        assertTrue(winLines.contains(listOf(2, 4, 6)))
    }

    @Test
    fun testInitialState() {
        val state = GameEngine.initialState()
        assertEquals(Player.ONE, state.currentPlayer)
        assertEquals(GamePhase.Placement, state.phase)
        assertEquals(0, state.moveCount)
        assertEquals(GameResult.Ongoing, state.result)
        assertTrue(state.board.all { it == null })
        assertTrue(state.playerOnePieces.isEmpty())
        assertTrue(state.playerTwoPieces.isEmpty())
        assertEquals(0, state.playerOneTurnCount)
        assertEquals(0, state.playerTwoTurnCount)
    }

    @Test
    fun testPlacementRejectsInvalidPointAndWrongPhase() {
        val initial = GameEngine.initialState()
        assertEquals(IllegalReason.INVALID_POINT, (GameEngine.applyPlacement(initial, -1) as MoveOutcome.Illegal).reason)

        val movementState = listOf(0, 1, 6, 3, 8, 5).fold(initial) { state, point ->
            (GameEngine.applyPlacement(state, point) as MoveOutcome.Played).newState
        }
        assertEquals(IllegalReason.WRONG_PHASE, (GameEngine.applyPlacement(movementState, 2) as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testMovementRejectsInvalidPointAndWrongPhase() {
        val initial = GameEngine.initialState()
        assertEquals(IllegalReason.WRONG_PHASE, (GameEngine.applyMove(initial, 0, 1) as MoveOutcome.Illegal).reason)
        val movementState = listOf(0, 1, 6, 3, 8, 5).fold(initial) { state, point ->
            (GameEngine.applyPlacement(state, point) as MoveOutcome.Played).newState
        }
        assertEquals(IllegalReason.INVALID_POINT, (GameEngine.applyMove(movementState, -1, 1) as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testWinnerTurnCountsIncludePlacementsAndSlides() {
        var state = GameEngine.initialState()
        for (point in listOf(0, 1, 4, 3, 7, 5)) {
            state = (GameEngine.applyPlacement(state, point) as MoveOutcome.Played).newState
        }
        state = (GameEngine.applyMove(state, 7, 8) as MoveOutcome.Played).newState
        assertEquals(4, state.playerOneTurnCount)
        assertEquals(3, state.playerTwoTurnCount)
    }

    @Test
    fun testPlacementOnEmptyPoint() {
        var state = GameEngine.initialState()
        val outcome = GameEngine.applyPlacement(state, 0)
        assertTrue(outcome is MoveOutcome.Played)
        state = (outcome as MoveOutcome.Played).newState
        assertEquals(Player.ONE, state.board[0])
        assertEquals(listOf(0), state.playerOnePieces)
        assertEquals(Player.TWO, state.currentPlayer)
        assertEquals(1, state.moveCount)
    }

    @Test
    fun testPlacementOnOccupiedPointByOpponent() {
        var state = GameEngine.initialState()
        state = (GameEngine.applyPlacement(state, 0) as MoveOutcome.Played).newState
        val outcome = GameEngine.applyPlacement(state, 0)
        assertTrue(outcome is MoveOutcome.Illegal)
        assertEquals(IllegalReason.OCCUPIED, (outcome as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testPlacementOnOccupiedPointByOwn() {
        var state = GameEngine.initialState()
        state = (GameEngine.applyPlacement(state, 0) as MoveOutcome.Played).newState
        state = (GameEngine.applyPlacement(state, 1) as MoveOutcome.Played).newState
        state = (GameEngine.applyPlacement(state, 2) as MoveOutcome.Played).newState
        state = (GameEngine.applyPlacement(state, 3) as MoveOutcome.Played).newState
        state = (GameEngine.applyPlacement(state, 4) as MoveOutcome.Played).newState
        val outcome = GameEngine.applyPlacement(state, 0)
        assertTrue(outcome is MoveOutcome.Illegal)
        assertEquals(IllegalReason.OCCUPIED, (outcome as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testPlacementPhaseEndsAfter6Pieces() {
        var state = GameEngine.initialState()
        val placements = listOf(0, 1, 2, 3, 4, 5)
        for (i in placements.indices) {
            val outcome = GameEngine.applyPlacement(state, placements[i])
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
            if (i == 4) {
                assertEquals(GamePhase.Placement, state.phase)
            } else if (i == 5) {
                assertEquals(GamePhase.Movement, state.phase)
                assertTrue(outcome.phaseChanged)
            }
        }
        assertEquals(6, state.moveCount)
        assertEquals(3, state.playerOnePieceCount)
        assertEquals(3, state.playerTwoPieceCount)
    }

    @Test
    fun testWinDuringPlacement() {
        var state = GameEngine.initialState()
        // Player ONE: 0, 1, 2 (top row)
        // Player TWO: 3, 4, 5 (middle row)
        val placements = listOf(0, 3, 1, 4, 2)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        assertTrue(state.result is GameResult.Won)
        val won = state.result as GameResult.Won
        assertEquals(Player.ONE, won.player)
        assertEquals(listOf(0, 1, 2), won.line)
    }

    @Test
    fun testMovementToAdjacentEmptyPoint() {
        var state = GameEngine.initialState()
        // Place 6 pieces to enter movement phase
        val placements = listOf(0, 1, 2, 3, 4, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        val outcome = GameEngine.applyMove(state, 4, 6)
        assertTrue(outcome is MoveOutcome.Played)
        val movedState = (outcome as MoveOutcome.Played).newState
        assertNull(movedState.board[4])
        assertEquals(Player.ONE, movedState.board[6])
    }

    @Test
    fun testMovementLegalMoves() {
        var state = GameEngine.initialState()
        // Place pieces so there are empty adjacent points
        // ONE: 0, 6, 8  TWO: 1, 3, 5
        val placements = listOf(0, 1, 6, 3, 8, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // Now it's Player ONE's turn, pieces at 0, 6, 8
        // 0 neighbours: 1(TWO), 3(TWO), 4(empty)
        // 6 neighbours: 3(TWO), 7(empty), 4(empty)
        // 8 neighbours: 5(TWO), 7(empty), 4(empty)
        val moves = GameEngine.legalMoves(state)
        assertTrue(moves.contains(0 to 4))
        assertTrue(moves.contains(6 to 7))
        assertTrue(moves.contains(6 to 4))
        assertTrue(moves.contains(8 to 7))
        assertTrue(moves.contains(8 to 4))
    }

    @Test
    fun testMovementNoSkipping() {
        var state = GameEngine.initialState()
        val placements = listOf(0, 1, 6, 3, 8, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // Try to move from 0 to 8 (not adjacent)
        val outcome = GameEngine.applyMove(state, 0, 8)
        assertTrue(outcome is MoveOutcome.Illegal)
        assertEquals(IllegalReason.NOT_ADJACENT, (outcome as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testMovementNotOntoOccupied() {
        var state = GameEngine.initialState()
        val placements = listOf(0, 1, 6, 3, 8, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // Try to move from 0 to 1 (occupied by TWO)
        val outcome = GameEngine.applyMove(state, 0, 1)
        assertTrue(outcome is MoveOutcome.Illegal)
        assertEquals(IllegalReason.OCCUPIED, (outcome as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testMovementNotOpponentPiece() {
        var state = GameEngine.initialState()
        val placements = listOf(0, 1, 6, 3, 8, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // Try to move opponent's piece at 1
        val outcome = GameEngine.applyMove(state, 1, 4)
        assertTrue(outcome is MoveOutcome.Illegal)
        assertEquals(IllegalReason.NOT_YOUR_PIECE, (outcome as MoveOutcome.Illegal).reason)
    }

    @Test
    fun testWinDuringMovement() {
        var state = GameEngine.initialState()
        // Setup: ONE at 0, 6, 7; TWO at 1, 3, 5
        // ONE can win by moving 7 to 8 (diagonal 0-4-8? No, 0,4,8 - 4 is empty)
        // Let's do: ONE at 0, 4, 6; TWO at 1, 3, 5
        // ONE moves 6 to 8 -> 0,4,8 diagonal win
        val placements = listOf(0, 1, 4, 3, 6, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // Player ONE turn, pieces at 0, 4, 6
        // Move 6 to 8 (adjacent? 6 neighbours: 3, 7, 4. 8 is not adjacent to 6!)
        // Let's fix: ONE at 0, 4, 7; TWO at 1, 3, 5
        // Move 7 to 8 -> 0,4,8 diagonal win. 7 neighbours: 6, 8, 4. Yes!
        var state2 = GameEngine.initialState()
        val placements2 = listOf(0, 1, 4, 3, 7, 5)
        for (p in placements2) {
            val outcome = GameEngine.applyPlacement(state2, p)
            assertTrue(outcome is MoveOutcome.Played)
            state2 = (outcome as MoveOutcome.Played).newState
        }
        val moveOutcome = GameEngine.applyMove(state2, 7, 8)
        assertTrue(moveOutcome is MoveOutcome.Played)
        state2 = (moveOutcome as MoveOutcome.Played).newState
        assertTrue(state2.result is GameResult.Won)
        val won = state2.result as GameResult.Won
        assertEquals(Player.ONE, won.player)
        assertEquals(listOf(0, 4, 8), won.line)
    }

    @Test
    fun testPassWhenNoLegalMove() {
        val board = MutableList<Player?>(9) { null }
        listOf(0, 1, 2).forEach { board[it] = Player.ONE }
        listOf(3, 4, 5).forEach { board[it] = Player.TWO }
        val state = GameState(
            board = board,
            playerOnePieces = listOf(0, 1, 2),
            playerTwoPieces = listOf(3, 4, 5),
            currentPlayer = Player.ONE,
            phase = GamePhase.Movement,
            moveCount = 6,
            result = GameResult.Ongoing,
            playerOneTurnCount = 3,
            playerTwoTurnCount = 3
        )
        assertFalse(GameEngine.hasLegalMove(state))
        val passedState = GameEngine.passTurn(state)
        assertEquals(Player.TWO, passedState.currentPlayer)
        assertTrue(GameEngine.hasLegalMove(passedState))
    }

    @Test
    fun testCpuChoosesWinningMove() {
        val random = kotlin.random.Random.Default
        var state = GameEngine.initialState()
        // Setup: TWO has 0, 4; ONE has 1, 3, 5
        // TWO can win by placing at 8 (diagonal 0-4-8)
        // But we're in placement phase with 5 pieces placed
        val placements = listOf(1, 0, 3, 4, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // Now it's TWO's turn (CPU), can place at 8 to win
        val cpuMove = CpuPlayer.choosePlacement(state, random)
        assertEquals(8, cpuMove)
    }

    @Test
    fun testCpuBlocksOpponentWin() {
        val random = kotlin.random.Random.Default
        var state = GameEngine.initialState()
        // ONE has 0, 1; TWO has 3
        // ONE can win by placing at 2 (row 0-1-2)
        val placements = listOf(0, 3, 1)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // TWO's turn, should block at 2
        val cpuMove = CpuPlayer.choosePlacement(state, random)
        assertEquals(2, cpuMove)
    }

    @Test
    fun testCpuTakesCentreDuringPlacement() {
        val random = kotlin.random.Random.Default
        var state = GameEngine.initialState()
        val placements = listOf(0, 1, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        // TWO's turn, centre (4) is available
        val cpuMove = CpuPlayer.choosePlacement(state, random)
        assertEquals(4, cpuMove)
    }

    @Test
    fun testCpuAvoidsMoveAllowingOpponentWin() {
        val board = MutableList<Player?>(9) { null }
        listOf(0, 1, 4).forEach { board[it] = Player.ONE }
        listOf(2, 3, 6).forEach { board[it] = Player.TWO }
        val state = GameState(
            board = board,
            playerOnePieces = listOf(0, 1, 4),
            playerTwoPieces = listOf(2, 3, 6),
            currentPlayer = Player.TWO,
            phase = GamePhase.Movement,
            moveCount = 6,
            result = GameResult.Ongoing,
            playerOneTurnCount = 3,
            playerTwoTurnCount = 3
        )
        assertEquals(6 to 7, CpuPlayer.chooseMove(state, kotlin.random.Random(1)))
    }

    @Test
    fun testEncodeDecodeState() {
        var state = GameEngine.initialState()
        val placements = listOf(0, 1, 2, 3, 4, 5)
        for (p in placements) {
            val outcome = GameEngine.applyPlacement(state, p)
            assertTrue(outcome is MoveOutcome.Played)
            state = (outcome as MoveOutcome.Played).newState
        }
        val encoded = GameEngine.encodeState(state)
        val decoded = GameEngine.decodeState(encoded)
        assertNotNull(decoded)
        assertEquals(state.board, decoded!!.board)
        assertEquals(state.playerOnePieces, decoded.playerOnePieces)
        assertEquals(state.playerTwoPieces, decoded.playerTwoPieces)
        assertEquals(state.currentPlayer, decoded.currentPlayer)
        assertEquals(state.phase, decoded.phase)
        assertEquals(state.moveCount, decoded.moveCount)
        assertEquals(state.result, decoded.result)
        assertEquals(state.playerOneTurnCount, decoded.playerOneTurnCount)
        assertEquals(state.playerTwoTurnCount, decoded.playerTwoTurnCount)
    }

    @Test
    fun testDecodeInvalidState() {
        assertNull(GameEngine.decodeState("invalid"))
        assertNull(GameEngine.decodeState(""))
        assertNull(GameEngine.decodeState("|".repeat(6)))
    }
}
