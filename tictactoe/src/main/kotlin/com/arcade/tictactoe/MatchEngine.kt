package com.arcade.tictactoe

class MatchEngine {
    var xWins: Int = 0
        private set
    var oWins: Int = 0
        private set
    var draws: Int = 0
        private set
    var roundNumber: Int = 1
        private set
    var starter: Player = Player.X
        private set
    val targetWins: Int = 3

    fun startNextRound() {
        roundNumber += 1
        starter = starter.other()
    }

    fun recordResult(result: GameResult) {
        when (result) {
            is GameResult.Won -> if (result.player == Player.X) xWins++ else oWins++
            GameResult.Draw -> draws++
            GameResult.Ongoing -> Unit
        }
    }

    fun isMatchOver(): Boolean = xWins >= targetWins || oWins >= targetWins

    fun matchWinner(): Player? = when {
        xWins >= targetWins -> Player.X
        oWins >= targetWins -> Player.O
        else -> null
    }

    fun reset() {
        xWins = 0
        oWins = 0
        draws = 0
        roundNumber = 1
        starter = Player.X
    }

    fun encode(): String = listOf(xWins, oWins, draws, roundNumber, starter.name).joinToString("|")

    companion object {
        fun decode(s: String): MatchEngine? {
            return try {
                val p = s.split("|")
                if (p.size != 5) return null
                val e = MatchEngine()
                e.xWins = p[0].toInt()
                e.oWins = p[1].toInt()
                e.draws = p[2].toInt()
                e.roundNumber = p[3].toInt()
                e.starter = Player.valueOf(p[4])
                e
            } catch (_: Exception) {
                null
            }
        }
    }
}
