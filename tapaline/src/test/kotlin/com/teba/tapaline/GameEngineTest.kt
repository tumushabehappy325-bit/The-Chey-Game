package com.teba.tapaline

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun initialStateStartsPlayersOnOppositeShortEdges() {
        val state = GameEngine.initialState()
        assertEquals(Player.ONE, state.currentPlayer)
        assertEquals(GamePhase.Movement, state.phase)
        assertEquals(listOf(0, 3, 6), state.playerOnePieces)
        assertEquals(listOf(2, 5, 8), state.playerTwoPieces)
        assertEquals(6, state.totalPiecesPlaced)
        assertEquals(GameResult.Ongoing, state.result)
        assertTrue(GameEngine.legalMoves(state).isNotEmpty())
    }

    @Test
    fun onlyThePlayersOwnStartingEdgeIsExcluded() {
        val leftEdge = MutableList<Player?>(9) { null }
        listOf(0, 3, 6).forEach { leftEdge[it] = Player.ONE }
        assertNull(GameEngine.checkWin(leftEdge, Player.ONE))
        listOf(0, 3, 6).forEach { leftEdge[it] = Player.TWO }
        assertEquals(listOf(0, 3, 6), GameEngine.checkWin(leftEdge, Player.TWO))

        val rightEdge = MutableList<Player?>(9) { null }
        listOf(2, 5, 8).forEach { rightEdge[it] = Player.TWO }
        assertNull(GameEngine.checkWin(rightEdge, Player.TWO))
        listOf(2, 5, 8).forEach { rightEdge[it] = Player.ONE }
        assertEquals(listOf(2, 5, 8), GameEngine.checkWin(rightEdge, Player.ONE))

        val centerColumn = MutableList<Player?>(9) { null }
        listOf(1, 4, 7).forEach { centerColumn[it] = Player.ONE }
        assertEquals(listOf(1, 4, 7), GameEngine.checkWin(centerColumn, Player.ONE))
    }

    @Test
    fun everyRowColumnAndDiagonalCanBeAWinningLine() {
        assertEquals(
            listOf(
                listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
                listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
                listOf(0, 4, 8), listOf(2, 4, 6)
            ),
            GameEngine.getWinLines()
        )
    }

    @Test
    fun initialWidthEdgesAreNotAlreadyWins() {
        val state = GameEngine.initialState()
        assertNull(GameEngine.checkWin(state.board, Player.ONE))
        assertNull(GameEngine.checkWin(state.board, Player.TWO))
    }

    @Test
    fun movementIsOneStepAlongConnections() {
        val state = GameEngine.initialState()
        val outcome = GameEngine.applyMove(state, 0, 1)
        assertTrue(outcome is MoveOutcome.Played)
        val played = (outcome as MoveOutcome.Played).newState
        assertNull(played.board[0])
        assertEquals(Player.ONE, played.board[1])
        assertEquals(Player.TWO, played.currentPlayer)
        assertEquals(1, played.moveCount)
    }

    @Test
    fun movementRejectsNonAdjacentOccupiedAndOpponentPieces() {
        val state = GameEngine.initialState()
        assertEquals(
            IllegalReason.NOT_ADJACENT,
            (GameEngine.applyMove(state, 0, 8) as MoveOutcome.Illegal).reason
        )
        assertEquals(
            IllegalReason.OCCUPIED,
            (GameEngine.applyMove(state, 0, 3) as MoveOutcome.Illegal).reason
        )
        assertEquals(
            IllegalReason.NOT_YOUR_PIECE,
            (GameEngine.applyMove(state, 2, 1) as MoveOutcome.Illegal).reason
        )
    }

    @Test
    fun lengthwiseRowWinsAfterAMove() {
        val state = stateWith(listOf(0, 1, 4), listOf(3, 5, 6), Player.ONE)
        val outcome = GameEngine.applyMove(state, 4, 2)
        assertTrue(outcome is MoveOutcome.Played)
        val won = (outcome as MoveOutcome.Played).newState.result as GameResult.Won
        assertEquals(Player.ONE, won.player)
        assertEquals(listOf(0, 1, 2), won.line)
    }

    @Test
    fun diagonalWinsAfterAMove() {
        val state = stateWith(listOf(0, 4, 7), listOf(2, 3, 5), Player.ONE)
        val outcome = GameEngine.applyMove(state, 7, 8)
        assertTrue(outcome is MoveOutcome.Played)
        val won = (outcome as MoveOutcome.Played).newState.result as GameResult.Won
        assertEquals(Player.ONE, won.player)
        assertEquals(listOf(0, 4, 8), won.line)
    }

    @Test
    fun centerWidthColumnWinsThroughLegalTurns() {
        var state = GameEngine.initialState()
        state = played(state, 0, 1)
        state = played(state, 2, 4)
        state = played(state, 6, 7)
        state = played(state, 4, 0)
        state = played(state, 3, 4)

        val won = state.result as GameResult.Won
        assertEquals(Player.ONE, won.player)
        assertEquals(listOf(1, 4, 7), won.line)
    }

    @Test
    fun cpuChoosesAWinningMove() {
        val state = stateWith(listOf(3, 5, 6), listOf(0, 1, 4), Player.TWO)
        val move = CpuPlayer.chooseMove(state, Random(1))
        assertNotNull(move)
        val outcome = GameEngine.applyMove(state, move!!.first, move.second) as MoveOutcome.Played
        assertEquals(Player.TWO, (outcome.newState.result as GameResult.Won).player)
    }

    @Test
    fun playerWithNoLegalMovePasses() {
        val state = stateWith(listOf(0, 1, 2), listOf(3, 4, 5), Player.ONE)
        assertFalse(GameEngine.hasLegalMove(state))
        assertEquals(Player.TWO, GameEngine.passTurn(state).currentPlayer)
    }

    @Test
    fun stateRoundTrips() {
        val state = GameEngine.initialState()
        assertEquals(state, GameEngine.decodeState(GameEngine.encodeState(state)))
        assertNull(GameEngine.decodeState("invalid"))
    }

    @Test
    fun neighbourMapRetainsTheDrawnMovementGraph() {
        assertEquals(listOf(1, 3, 4), GameEngine.getNeighbours(0))
        assertEquals(listOf(0, 2, 4), GameEngine.getNeighbours(1))
        assertEquals(listOf(1, 5, 4), GameEngine.getNeighbours(2))
        assertEquals(listOf(0, 6, 4), GameEngine.getNeighbours(3))
        assertEquals(listOf(0, 1, 2, 3, 5, 6, 7, 8), GameEngine.getNeighbours(4))
        assertEquals(listOf(2, 8, 4), GameEngine.getNeighbours(5))
        assertEquals(listOf(3, 7, 4), GameEngine.getNeighbours(6))
        assertEquals(listOf(6, 8, 4), GameEngine.getNeighbours(7))
        assertEquals(listOf(5, 7, 4), GameEngine.getNeighbours(8))
    }

    private fun stateWith(one: List<Int>, two: List<Int>, current: Player): GameState {
        val board = MutableList<Player?>(9) { null }
        one.forEach { board[it] = Player.ONE }
        two.forEach { board[it] = Player.TWO }
        return GameState(
            board = board,
            playerOnePieces = one,
            playerTwoPieces = two,
            currentPlayer = current,
            phase = GamePhase.Movement,
            moveCount = 0,
            result = GameResult.Ongoing
        )
    }

    private fun played(state: GameState, from: Int, to: Int): GameState {
        val outcome = GameEngine.applyMove(state, from, to)
        assertTrue("Expected legal move $from to $to", outcome is MoveOutcome.Played)
        return (outcome as MoveOutcome.Played).newState
    }
}
