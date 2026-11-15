package com.arcade.tictactoe

enum class Player {
    X, O;

    fun other(): Player = if (this == X) O else X
}

sealed class GameResult {
    object Ongoing : GameResult()
    data class Won(val player: Player, val line: List<Int>) : GameResult()
    object Draw : GameResult()
}

data class GameState(
    val cells: List<Player?>,
    val xOrder: List<Int>,
    val oOrder: List<Int>,
    val toMove: Player,
    val moveCount: Int,
    val result: GameResult
)

enum class IllegalReason {
    OCCUPIED, ROUND_OVER, OUT_OF_RANGE
}

sealed class MoveOutcome {
    data class Illegal(val reason: IllegalReason) : MoveOutcome()
    data class Played(val newState: GameState, val placed: Int, val vanished: Int?) : MoveOutcome()
}

object GameRules {
    private val lines = listOf(
        listOf(0, 1, 2),
        listOf(3, 4, 5),
        listOf(6, 7, 8),
        listOf(0, 3, 6),
        listOf(1, 4, 7),
        listOf(2, 5, 8),
        listOf(0, 4, 8),
        listOf(2, 4, 6)
    )

    fun initialState(starter: Player): GameState = GameState(
        cells = List(9) { null },
        xOrder = emptyList(),
        oOrder = emptyList(),
        toMove = starter,
        moveCount = 0,
        result = GameResult.Ongoing
    )

    fun legalMoves(state: GameState): List<Int> {
        if (state.result !is GameResult.Ongoing) return emptyList()
        return state.cells.indices.filter { state.cells[it] == null }
    }

    fun apply(state: GameState, cell: Int): MoveOutcome {
        if (state.result !is GameResult.Ongoing) return MoveOutcome.Illegal(IllegalReason.ROUND_OVER)
        if (cell !in 0..8) return MoveOutcome.Illegal(IllegalReason.OUT_OF_RANGE)
        if (state.cells[cell] != null) return MoveOutcome.Illegal(IllegalReason.OCCUPIED)

        val player = state.toMove
        val cells = state.cells.toMutableList()
        val xOrder = state.xOrder.toMutableList()
        val oOrder = state.oOrder.toMutableList()
        val order = if (player == Player.X) xOrder else oOrder
        var vanished: Int? = null
        if (order.size >= 3) {
            vanished = order.removeAt(0)
            cells[vanished] = null
        }
        cells[cell] = player
        order.add(cell)

        val result = when {
            hasWin(cells, player) -> {
                val line = winningLine(cells, player) ?: emptyList()
                GameResult.Won(player, line)
            }
            state.moveCount + 1 >= 30 -> GameResult.Draw
            else -> GameResult.Ongoing
        }

        val newState = GameState(
            cells = cells,
            xOrder = xOrder,
            oOrder = oOrder,
            toMove = player.other(),
            moveCount = state.moveCount + 1,
            result = result
        )
        return MoveOutcome.Played(newState, cell, vanished)
    }

    fun oldestMark(state: GameState, player: Player): Int? {
        val order = if (player == Player.X) state.xOrder else state.oOrder
        return if (order.size >= 3) order.first() else null
    }

    private fun hasWin(cells: List<Player?>, player: Player): Boolean = winningLine(cells, player) != null

    private fun winningLine(cells: List<Player?>, player: Player): List<Int>? =
        lines.firstOrNull { line -> line.all { cells[it] == player } }
}

fun GameState.encode(): String {
    val cellStr = cells.joinToString("") { c ->
        when (c) {
            Player.X -> "X"
            Player.O -> "O"
            null -> "."
        }
    }
    val x = xOrder.joinToString(",")
    val o = oOrder.joinToString(",")
    val res = when (val r = result) {
        GameResult.Ongoing -> "O"
        GameResult.Draw -> "D"
        is GameResult.Won -> "W:${r.player.name}:${r.line.joinToString(",")}"
    }
    return listOf(cellStr, x, o, toMove.name, moveCount.toString(), res).joinToString("|")
}

fun decodeState(s: String): GameState? {
    return try {
        val parts = s.split("|")
        if (parts.size != 6) return null
        val cellStr = parts[0]
        if (cellStr.length != 9) return null
        val cells = cellStr.map { ch ->
            when (ch) {
                'X' -> Player.X
                'O' -> Player.O
                '.' -> null
                else -> return null
            }
        }
        val xOrder = parseIntList(parts[1]) ?: return null
        val oOrder = parseIntList(parts[2]) ?: return null
        val toMove = Player.valueOf(parts[3])
        val moveCount = parts[4].toInt()
        val res = parseResult(parts[5]) ?: return null
        if (xOrder.any { it !in 0..8 } || oOrder.any { it !in 0..8 }) return null
        GameState(cells, xOrder, oOrder, toMove, moveCount, res)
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
        s == "D" -> GameResult.Draw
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
