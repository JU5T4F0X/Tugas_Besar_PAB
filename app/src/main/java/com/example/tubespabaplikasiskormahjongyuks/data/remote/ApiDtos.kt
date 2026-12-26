package com.example.tubespabaplikasiskormahjongyuks.data.remote

import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHand
import com.google.gson.annotations.SerializedName

/**
 * Pembungkus respons JSON seragam dari backend Express (PRD Bagian 6.2).
 */
data class ApiResponse<T>(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("data") val data: T?,
)

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
)

data class RegisterRequest(
    @SerializedName("name") val name: String,
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
)

data class UpdateProfileRequest(
    @SerializedName("name") val name: String,
)

data class PlayerUpsertRequest(
    @SerializedName("player_name") val playerName: String,
    @SerializedName("table_number") val tableNumber: Int,
    @SerializedName("seat_wind") val seatWind: String,
)

data class ScoreUpsertRequest(
    @SerializedName("table_number") val tableNumber: Int,
    @SerializedName("wind_round") val windRound: String,
    @SerializedName("win_type") val winType: String,
    @SerializedName("winner_player_id") val winnerPlayerId: Long?,
    @SerializedName("discarder_player_id") val discarderPlayerId: Long?,
    @SerializedName("fan_count") val fanCount: Int,
    @SerializedName("winning_hands") val winningHands: String,
)

data class AuthPayloadDto(
    @SerializedName("token") val token: String,
    @SerializedName("user") val user: UserDto,
)

data class UserDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("email") val email: String,
    @SerializedName("role") val role: String,
    @SerializedName("avatar_url") val avatarUrl: String?,
) {
    fun toDomain(): UserProfile = UserProfile(
        id = id,
        name = name,
        email = email,
        role = if (role.equals("admin", ignoreCase = true)) UserRole.ADMIN else UserRole.USER,
        avatarUri = avatarUrl,
    )
}

data class EventDto(
    @SerializedName("id") val id: Long,
    @SerializedName("created_by") val createdBy: Long,
    @SerializedName("title") val title: String,
    @SerializedName("event_date") val eventDate: String,
    @SerializedName("start_time") val startTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    @SerializedName("total_tables") val totalTables: Int? = null,
    @SerializedName("location") val location: String,
    @SerializedName("banner_url") val bannerUrl: String?,
    @SerializedName("min_fan") val minFan: Int,
    @SerializedName("max_fan") val maxFan: Int,
    @SerializedName("status") val status: String,
    @SerializedName("created_at") val createdAt: String?,
) {
    fun toDomain(): MahjongEvent = MahjongEvent(
        id = id,
        createdBy = createdBy,
        title = title,
        eventDate = eventDate,
        startTime = startTime?.trim()?.ifBlank { "13:00" } ?: "13:00",
        endTime = endTime?.trim()?.ifBlank { "16:00" } ?: "16:00",
        totalTables = (totalTables ?: 1).coerceAtLeast(1),
        location = location,
        bannerUri = bannerUrl,
        minFan = minFan,
        maxFan = maxFan,
        status = when (status.lowercase()) {
            "ongoing" -> EventStatus.ONGOING
            "finished" -> EventStatus.FINISHED
            else -> EventStatus.UPCOMING
        },
        createdAt = createdAt ?: "",
    )
}

data class PlayerDto(
    @SerializedName("id") val id: Long,
    @SerializedName("event_id") val eventId: Long,
    @SerializedName("user_id") val userId: Long?,
    @SerializedName("player_name") val playerName: String,
    @SerializedName("table_number") val tableNumber: Int,
    @SerializedName("seat_wind") val seatWind: String,
    @SerializedName("total_score") val totalScore: Int,
) {
    fun toDomain(): EventPlayer = EventPlayer(
        id = id,
        eventId = eventId,
        userId = userId,
        playerName = playerName,
        tableNumber = tableNumber,
        seatWind = parseSeatWind(seatWind),
        totalScore = totalScore,
    )
}

data class ScoreDto(
    @SerializedName("id") val id: Long,
    @SerializedName("match_id") val matchId: Long,
    @SerializedName("event_id") val eventId: Long,
    @SerializedName("table_number") val tableNumber: Int,
    @SerializedName("round_number") val roundNumber: Int,
    @SerializedName("wind_round") val windRound: String,
    @SerializedName("win_type") val winType: String,
    @SerializedName("winner_player_id") val winnerPlayerId: Long?,
    @SerializedName("discarder_player_id") val discarderPlayerId: Long?,
    @SerializedName("fan_count") val fanCount: Int,
    @SerializedName("points_delta") val pointsDelta: Int,
    @SerializedName("loser_payment_each") val loserPaymentEach: Int,
    @SerializedName("opponent_ids") val opponentIds: List<Long>?,
    @SerializedName("winning_hands") val winningHands: String? = null,
    @SerializedName("created_at") val createdAt: String?,
) {
    fun toDomain(): MatchRoundScore {
        val timePart = createdAt
            ?.substringAfter('T', createdAt)
            ?.substringAfter(' ', createdAt)
            ?.take(5)
            ?.ifBlank { "Baru" }
            ?: "Baru"

        return MatchRoundScore(
            id = id,
            eventId = eventId,
            tableNumber = tableNumber,
            roundNumber = roundNumber,
            windRound = parseSeatWind(windRound),
            winnerPlayerId = winnerPlayerId,
            discarderPlayerId = discarderPlayerId,
            winType = when (winType.lowercase()) {
                "discard" -> WinType.DISCARD
                "draw" -> WinType.DRAW
                else -> WinType.ZIMO
            },
            fanCount = fanCount,
            pointsDelta = pointsDelta,
            loserPaymentEach = loserPaymentEach,
            opponentIdsAtRound = opponentIds ?: emptyList(),
            recordedAt = timePart,
            winningHands = WinningHand.parseCodes(winningHands),
        )
    }
}

data class LeaderboardPayloadDto(
    @SerializedName("event") val event: EventDto?,
    @SerializedName("leaderboard") val leaderboard: List<PlayerDto>,
)

private fun parseSeatWind(raw: String): SeatWind =
    SeatWind.entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) } ?: SeatWind.EAST
