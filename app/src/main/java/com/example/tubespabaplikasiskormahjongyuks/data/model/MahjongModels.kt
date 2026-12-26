package com.example.tubespabaplikasiskormahjongyuks.data.model

enum class UserRole(val label: String) {
    ADMIN("Admin Panitia"),
    USER("Pemain Terdaftar"),
    GUEST("Pengunjung (Guest)"),
}

data class UserProfile(
    val id: Long,
    val name: String,
    val email: String,
    val role: UserRole,
    val avatarUri: String? = null,
)

enum class EventStatus(val apiValue: String, val label: String) {
    ONGOING("ongoing", "Berlangsung"),
    UPCOMING("upcoming", "Akan Datang"),
    FINISHED("finished", "Selesai"),
}

data class MahjongEvent(
    val id: Long,
    val createdBy: Long,
    val title: String,
    val eventDate: String,
    val startTime: String = "13:00",
    val endTime: String = "16:00",
    val totalTables: Int = 1,
    val location: String,
    val bannerUri: String? = null,
    val minFan: Int = 3,
    val maxFan: Int = 10,
    val status: EventStatus = EventStatus.UPCOMING,
    val createdAt: String = "Baru dibuat",
) {
    val timeRangeLabel: String
        get() = "$startTime - $endTime"

    val scheduleLabel: String
        get() = "$eventDate · $timeRangeLabel"

    fun effectiveTableCount(playersInEvent: List<EventPlayer>): Int {
        val maxOccupied = playersInEvent.maxOfOrNull { it.tableNumber } ?: 0
        return maxOf(totalTables.coerceAtLeast(1), maxOccupied)
    }
}

enum class SeatWind(val apiValue: String, val kanji: String, val labelId: String) {
    EAST("East", "東", "Timur (East)"),
    SOUTH("South", "南", "Selatan (South)"),
    WEST("West", "西", "Barat (West)"),
    NORTH("North", "北", "Utara (North)"),
}

data class EventPlayer(
    val id: Long,
    val eventId: Long,
    val userId: Long? = null,
    val playerName: String,
    val tableNumber: Int,
    val seatWind: SeatWind,
    val totalScore: Int = 0,
)

enum class WinType(val apiValue: String, val label: String, val shortLabel: String) {
    ZIMO("zimo", "Self-Draw (Zimo)", "Zimo"),
    DISCARD("discard", "Discard (Chut Chung)", "Discard"),
    DRAW("draw", "Seri (Draw)", "Draw"),
}

data class MatchRoundScore(
    val id: Long,
    val eventId: Long,
    val tableNumber: Int,
    val roundNumber: Int,
    val windRound: SeatWind,
    val winnerPlayerId: Long?,
    val discarderPlayerId: Long?,
    val winType: WinType,
    val fanCount: Int,
    val pointsDelta: Int,
    val loserPaymentEach: Int,
    val opponentIdsAtRound: List<Long>,
    val recordedAt: String,
    val winningHands: List<WinningHand> = emptyList(),
)

data class PlayerScoreImpact(
    val playerId: Long,
    val playerName: String,
    val seatWind: SeatWind,
    val delta: Int,
)

enum class UiDataMode(val label: String) {
    NORMAL("Normal"),
    LOADING("Loading"),
    ERROR("Error"),
}

/**
 * Kalkulator resmi poin Mahjong Hong Kong Old Style (HKOS) sesuai tabel konversi PRD FR-08.
 */
object HkosCalculator {

    fun discardBasePoints(fan: Int): Int = when {
        fan <= 0 -> 2
        fan == 1 -> 4
        fan == 2 -> 8
        fan == 3 -> 16
        fan == 4 -> 32
        fan == 5 -> 64
        fan == 6 -> 96
        fan == 7 -> 128
        else -> 256 // 8-13 Fan (Limit)
    }

    fun zimoPerLoserPoints(fan: Int): Int = discardBasePoints(fan) / 2

    val referenceRows: List<Triple<String, Int, Int>> = listOf(
        Triple("3 Fan", 16, 8),
        Triple("4 Fan", 32, 16),
        Triple("5 Fan", 64, 32),
        Triple("6 Fan", 96, 48),
        Triple("7 Fan", 128, 64),
        Triple("8-10 Fan (Limit)", 256, 128),
    )

    fun calculateImpacts(
        tablePlayers: List<EventPlayer>,
        winType: WinType,
        winnerId: Long?,
        discarderId: Long?,
        fanCount: Int,
    ): List<PlayerScoreImpact> {
        if (tablePlayers.isEmpty()) return emptyList()
        return when (winType) {
            WinType.DRAW -> tablePlayers.map { player ->
                PlayerScoreImpact(player.id, player.playerName, player.seatWind, 0)
            }
            WinType.DISCARD -> {
                val base = discardBasePoints(fanCount)
                if (winnerId == null || discarderId == null || winnerId == discarderId) {
                    emptyList()
                } else {
                    tablePlayers.map { player ->
                        val delta = when (player.id) {
                            winnerId -> base
                            discarderId -> -base
                            else -> 0
                        }
                        PlayerScoreImpact(player.id, player.playerName, player.seatWind, delta)
                    }
                }
            }
            WinType.ZIMO -> {
                val perLoser = zimoPerLoserPoints(fanCount)
                val opponents = tablePlayers.filter { it.id != winnerId }
                if (winnerId == null || opponents.isEmpty()) {
                    emptyList()
                } else {
                    val winnerGain = perLoser * opponents.size
                    tablePlayers.map { player ->
                        val delta = if (player.id == winnerId) winnerGain else -perLoser
                        PlayerScoreImpact(player.id, player.playerName, player.seatWind, delta)
                    }
                }
            }
        }
    }
}
