package com.example.tubespabaplikasiskormahjongyuks.data.repository

import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Kontrak Repository utama sesuai arsitektur MVVM + Repository Pattern (AGENTS.md & PRD Bagian 6.1).
 * Implementasi aktif di aplikasi menggunakan RemoteMahjongRepository (Retrofit + MySQL),
 * sedangkan InMemoryMahjongRepository digunakan untuk unit test cepat tanpa jaringan.
 */
interface MahjongRepository {
    val currentUser: StateFlow<UserProfile?>
    val registeredUsers: StateFlow<List<UserProfile>>
    val events: StateFlow<List<MahjongEvent>>
    val players: StateFlow<List<EventPlayer>>
    val rounds: StateFlow<List<MatchRoundScore>>

    suspend fun refreshAllData(): Result<Unit>
    suspend fun registerPlayer(name: String, email: String, password: String): Result<UserProfile>
    suspend fun login(email: String, password: String): Result<UserProfile>
    fun loginAsGuest(): UserProfile
    suspend fun logout()
    suspend fun updateProfile(name: String, avatarUri: String?): Result<UserProfile>

    suspend fun upsertEvent(
        id: Long?,
        title: String,
        eventDate: String,
        startTime: String,
        endTime: String,
        totalTables: Int,
        location: String,
        bannerUri: String?,
        removeBanner: Boolean,
        minFan: Int,
        maxFan: Int,
        status: EventStatus,
    ): Result<MahjongEvent>

    suspend fun deleteEvent(eventId: Long): Result<Unit>

    suspend fun upsertPlayer(
        id: Long?,
        eventId: Long,
        playerName: String,
        tableNumber: Int,
        seatWind: SeatWind,
    ): Result<EventPlayer>

    suspend fun deletePlayer(playerId: Long): Result<Unit>

    suspend fun upsertRoundScore(
        id: Long?,
        eventId: Long,
        tableNumber: Int,
        windRound: SeatWind,
        winType: WinType,
        winnerPlayerId: Long?,
        discarderPlayerId: Long?,
        fanCount: Int,
        winningHands: List<WinningHand> = emptyList(),
    ): Result<MatchRoundScore>

    suspend fun deleteRoundScore(roundId: Long): Result<Unit>
}

object InMemoryMahjongRepository : MahjongRepository {

    private var nextUserId = 100L
    private var nextEventId = 4L
    private var nextPlayerId = 10L
    private var nextRoundId = 5L
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val registeredUsersByEmail = mutableMapOf<String, UserProfile>()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _registeredUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    override val registeredUsers: StateFlow<List<UserProfile>> = _registeredUsers.asStateFlow()

    private val _events = MutableStateFlow(seedEvents())
    override val events: StateFlow<List<MahjongEvent>> = _events.asStateFlow()

    private val _rounds = MutableStateFlow(seedRounds())
    override val rounds: StateFlow<List<MatchRoundScore>> = _rounds.asStateFlow()

    private val _players = MutableStateFlow(recalculateScores(seedPlayers(), _rounds.value))
    override val players: StateFlow<List<EventPlayer>> = _players.asStateFlow()

    override suspend fun refreshAllData(): Result<Unit> = Result.success(Unit)

    override suspend fun registerPlayer(
        name: String,
        email: String,
        password: String,
    ): Result<UserProfile> {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val emailKey = cleanEmail.lowercase()

        if (cleanEmail.contains("admin", ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("Kata \"admin\" dicadangkan untuk sistem. Gunakan email pribadi Anda.")
            )
        }
        if (registeredUsersByEmail.containsKey(emailKey)) {
            return Result.failure(
                IllegalArgumentException("Email $cleanEmail sudah terdaftar. Silakan masuk ke akun Anda.")
            )
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password minimal 6 karakter."))
        }

        val created = UserProfile(
            id = nextUserId++,
            name = cleanName,
            email = cleanEmail,
            role = UserRole.USER,
            avatarUri = null,
        )
        registeredUsersByEmail[emailKey] = created
        _registeredUsers.value = registeredUsersByEmail.values.sortedBy { it.name }
        return Result.success(created)
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password minimal 6 karakter."))
        }
        return Result.success(loginWithKeywordRule(email))
    }

    fun loginWithKeywordRule(email: String): UserProfile {
        val trimmed = email.trim()
        val existingRegistered = registeredUsersByEmail[trimmed.lowercase()]
        if (existingRegistered != null) {
            _currentUser.value = existingRegistered
            return existingRegistered
        }

        val isAdmin = trimmed.contains("admin", ignoreCase = true)
        val localPart = trimmed.substringBefore("@").replace('.', ' ').replace('_', ' ')
        val displayName = localPart.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
            .ifBlank { if (isAdmin) "Admin Mahjongyuks" else "Pemain Mahjongyuks" }

        val profile = UserProfile(
            id = if (isAdmin) 1L else 2L,
            name = if (isAdmin) "Panitia ($displayName)" else displayName,
            email = trimmed,
            role = if (isAdmin) UserRole.ADMIN else UserRole.USER,
            avatarUri = null,
        )
        _currentUser.value = profile
        return profile
    }

    override fun loginAsGuest(): UserProfile {
        val guest = UserProfile(
            id = 0L,
            name = "Pengunjung",
            email = "guest@mahjongyuks.local",
            role = UserRole.GUEST,
        )
        _currentUser.value = guest
        return guest
    }

    override suspend fun logout() {
        _currentUser.value = null
    }

    override suspend fun updateProfile(name: String, avatarUri: String?): Result<UserProfile> {
        val current = _currentUser.value
            ?: return Result.failure(IllegalStateException("Tidak ada sesi pengguna aktif."))
        val updated = current.copy(
            name = name.trim().ifBlank { current.name },
            avatarUri = avatarUri,
        )
        _currentUser.value = updated
        return Result.success(updated)
    }

    override suspend fun upsertEvent(
        id: Long?,
        title: String,
        eventDate: String,
        startTime: String,
        endTime: String,
        totalTables: Int,
        location: String,
        bannerUri: String?,
        removeBanner: Boolean,
        minFan: Int,
        maxFan: Int,
        status: EventStatus,
    ): Result<MahjongEvent> {
        val authorId = _currentUser.value?.id ?: 1L
        val finalBanner = if (removeBanner) null else bannerUri
        if (id == null) {
            val created = MahjongEvent(
                id = nextEventId++,
                createdBy = authorId,
                title = title.trim(),
                eventDate = eventDate.trim(),
                startTime = startTime.trim(),
                endTime = endTime.trim(),
                totalTables = totalTables.coerceIn(1, 30),
                location = location.trim(),
                bannerUri = finalBanner,
                minFan = minFan,
                maxFan = maxFan,
                status = status,
                createdAt = "Simulasi lokal",
            )
            _events.update { listOf(created) + it }
            return Result.success(created)
        } else {
            val maxOccupied = _players.value
                .filter { it.eventId == id }
                .maxOfOrNull { it.tableNumber } ?: 0
            if (totalTables < maxOccupied) {
                return Result.failure(
                    IllegalArgumentException(
                        "Jumlah meja tidak dapat dikurangi menjadi $totalTables karena sudah ada pemain di Meja $maxOccupied."
                    )
                )
            }

            var updatedEvent: MahjongEvent? = null
            _events.update { current ->
                current.map { item ->
                    if (item.id == id) {
                        item.copy(
                            title = title.trim(),
                            eventDate = eventDate.trim(),
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            totalTables = totalTables.coerceIn(1, 30),
                            location = location.trim(),
                            bannerUri = finalBanner,
                            minFan = minFan,
                            maxFan = maxFan,
                            status = status,
                        ).also { updatedEvent = it }
                    } else {
                        item
                    }
                }
            }
            return updatedEvent?.let { Result.success(it) }
                ?: Result.failure(IllegalArgumentException("Event tidak ditemukan."))
        }
    }

    override suspend fun deleteEvent(eventId: Long): Result<Unit> {
        _events.update { list -> list.filterNot { it.id == eventId } }
        _rounds.update { list -> list.filterNot { it.eventId == eventId } }
        _players.update { list -> list.filterNot { it.eventId == eventId } }
        return Result.success(Unit)
    }

    override suspend fun upsertPlayer(
        id: Long?,
        eventId: Long,
        playerName: String,
        tableNumber: Int,
        seatWind: SeatWind,
    ): Result<EventPlayer> {
        val currentPlayers = _players.value
        val seatTaken = currentPlayers.firstOrNull {
            it.eventId == eventId &&
                it.tableNumber == tableNumber &&
                it.seatWind == seatWind &&
                it.id != id
        }
        if (seatTaken != null) {
            return Result.failure(
                IllegalArgumentException(
                    "Kursi ${seatWind.kanji} ${seatWind.labelId} di Meja $tableNumber sudah ditempati oleh ${seatTaken.playerName}."
                )
            )
        }
        val duplicateName = currentPlayers.firstOrNull {
            it.eventId == eventId &&
                it.playerName.equals(playerName.trim(), ignoreCase = true) &&
                it.id != id
        }
        if (duplicateName != null) {
            return Result.failure(
                IllegalArgumentException(
                    "Pemain bernama ${duplicateName.playerName} sudah terdaftar di event ini (Meja ${duplicateName.tableNumber})."
                )
            )
        }

        val saved: EventPlayer
        val nextList = if (id == null) {
            saved = EventPlayer(
                id = nextPlayerId++,
                eventId = eventId,
                playerName = playerName.trim(),
                tableNumber = tableNumber,
                seatWind = seatWind,
                totalScore = 0,
            )
            currentPlayers + saved
        } else {
            val existing = currentPlayers.firstOrNull { it.id == id }
                ?: return Result.failure(IllegalArgumentException("Data pemain tidak ditemukan."))
            saved = existing.copy(
                playerName = playerName.trim(),
                tableNumber = tableNumber,
                seatWind = seatWind,
            )
            currentPlayers.map { if (it.id == id) saved else it }
        }
        _players.value = recalculateScores(nextList, _rounds.value)
        _events.update { list ->
            list.map { ev ->
                if (ev.id == eventId && tableNumber > ev.totalTables) {
                    ev.copy(totalTables = tableNumber)
                } else {
                    ev
                }
            }
        }
        return Result.success(_players.value.first { it.id == saved.id })
    }

    override suspend fun deletePlayer(playerId: Long): Result<Unit> {
        val updatedPlayers = _players.value.filterNot { it.id == playerId }
        val updatedRounds = _rounds.value.filterNot { round ->
            round.winnerPlayerId == playerId ||
                round.discarderPlayerId == playerId ||
                playerId in round.opponentIdsAtRound
        }
        _rounds.value = updatedRounds
        _players.value = recalculateScores(updatedPlayers, updatedRounds)
        return Result.success(Unit)
    }

    override suspend fun upsertRoundScore(
        id: Long?,
        eventId: Long,
        tableNumber: Int,
        windRound: SeatWind,
        winType: WinType,
        winnerPlayerId: Long?,
        discarderPlayerId: Long?,
        fanCount: Int,
        winningHands: List<WinningHand>,
    ): Result<MatchRoundScore> {
        val event = _events.value.firstOrNull { it.id == eventId }
            ?: return Result.failure(IllegalArgumentException("Pilih event terlebih dahulu."))

        val tablePlayers = _players.value.filter { it.eventId == eventId && it.tableNumber == tableNumber }
        if (tablePlayers.size < 4) {
            return Result.failure(
                IllegalArgumentException(
                    "Meja $tableNumber harus terisi lengkap 4 pemain (Timur, Selatan, Barat, Utara) sebelum mencatat skor ronde."
                )
            )
        }

        if (winType != WinType.DRAW) {
            if (winnerPlayerId == null || tablePlayers.none { it.id == winnerPlayerId }) {
                return Result.failure(IllegalArgumentException("Pilih pemenang dari pemain di Meja $tableNumber."))
            }
            if (fanCount < event.minFan || fanCount > event.maxFan) {
                return Result.failure(
                    IllegalArgumentException("Jumlah Fan harus berada di rentang ${event.minFan} sampai ${event.maxFan} Fan.")
                )
            }
            if (winType == WinType.DISCARD) {
                if (discarderPlayerId == null || tablePlayers.none { it.id == discarderPlayerId }) {
                    return Result.failure(IllegalArgumentException("Pilih pemain yang membuang ubin (Discarder)."))
                }
                if (discarderPlayerId == winnerPlayerId) {
                    return Result.failure(IllegalArgumentException("Pemenang dan Discarder tidak boleh pemain yang sama."))
                }
            }
        }

        val effectiveFan = if (winType == WinType.DRAW) 0 else fanCount
        val opponents = when (winType) {
            WinType.DRAW -> emptyList()
            WinType.DISCARD -> listOfNotNull(discarderPlayerId)
            WinType.ZIMO -> tablePlayers.filter { it.id != winnerPlayerId }.map { it.id }
        }
        val eachPayment = when (winType) {
            WinType.DRAW -> 0
            WinType.DISCARD -> HkosCalculator.discardBasePoints(effectiveFan)
            WinType.ZIMO -> HkosCalculator.zimoPerLoserPoints(effectiveFan)
        }
        val winnerGain = when (winType) {
            WinType.DRAW -> 0
            WinType.DISCARD -> eachPayment
            WinType.ZIMO -> eachPayment * opponents.size
        }

        val nowLabel = LocalTime.now().format(timeFormatter)
        val currentRounds = _rounds.value
        val saved: MatchRoundScore
        val updatedRounds = if (id == null) {
            val nextNumber = (currentRounds.filter {
                it.eventId == eventId && it.tableNumber == tableNumber
            }.maxOfOrNull { it.roundNumber } ?: 0) + 1
            saved = MatchRoundScore(
                id = nextRoundId++,
                eventId = eventId,
                tableNumber = tableNumber,
                roundNumber = nextNumber,
                windRound = windRound,
                winnerPlayerId = if (winType == WinType.DRAW) null else winnerPlayerId,
                discarderPlayerId = if (winType == WinType.DISCARD) discarderPlayerId else null,
                winType = winType,
                fanCount = effectiveFan,
                pointsDelta = winnerGain,
                loserPaymentEach = eachPayment,
                opponentIdsAtRound = opponents,
                recordedAt = nowLabel,
                winningHands = if (winType == WinType.DRAW) emptyList() else winningHands,
            )
            listOf(saved) + currentRounds
        } else {
            val existing = currentRounds.firstOrNull { it.id == id }
                ?: return Result.failure(IllegalArgumentException("Data ronde tidak ditemukan."))
            saved = existing.copy(
                tableNumber = tableNumber,
                windRound = windRound,
                winnerPlayerId = if (winType == WinType.DRAW) null else winnerPlayerId,
                discarderPlayerId = if (winType == WinType.DISCARD) discarderPlayerId else null,
                winType = winType,
                fanCount = effectiveFan,
                pointsDelta = winnerGain,
                loserPaymentEach = eachPayment,
                opponentIdsAtRound = opponents,
                winningHands = if (winType == WinType.DRAW) emptyList() else winningHands,
            )
            currentRounds.map { if (it.id == id) saved else it }
        }

        _rounds.value = updatedRounds
        _players.value = recalculateScores(_players.value, updatedRounds)
        return Result.success(saved)
    }

    override suspend fun deleteRoundScore(roundId: Long): Result<Unit> {
        val remaining = _rounds.value.filterNot { it.id == roundId }
        _rounds.value = remaining
        _players.value = recalculateScores(_players.value, remaining)
        return Result.success(Unit)
    }

    private fun recalculateScores(
        players: List<EventPlayer>,
        rounds: List<MatchRoundScore>,
    ): List<EventPlayer> {
        val totals = mutableMapOf<Long, Int>()
        for (round in rounds) {
            when (round.winType) {
                WinType.DRAW -> Unit
                WinType.DISCARD -> {
                    val wId = round.winnerPlayerId
                    val dId = round.discarderPlayerId
                    if (wId != null && dId != null) {
                        totals[wId] = (totals[wId] ?: 0) + round.pointsDelta
                        totals[dId] = (totals[dId] ?: 0) - round.loserPaymentEach
                    }
                }
                WinType.ZIMO -> {
                    val wId = round.winnerPlayerId
                    if (wId != null) {
                        totals[wId] = (totals[wId] ?: 0) + round.pointsDelta
                        for (oppId in round.opponentIdsAtRound) {
                            totals[oppId] = (totals[oppId] ?: 0) - round.loserPaymentEach
                        }
                    }
                }
            }
        }
        return players.map { player ->
            player.copy(totalScore = totals[player.id] ?: 0)
        }
    }

    private fun seedEvents(): List<MahjongEvent> = listOf(
        MahjongEvent(
            id = 1L,
            createdBy = 1L,
            title = "Turnamen Akhir Tahun HKOS",
            eventDate = "20 Des 2026",
            startTime = "13:00",
            endTime = "17:00",
            totalTables = 2,
            location = "Mahjongyuks Club, Bandung",
            bannerUri = null,
            minFan = 3,
            maxFan = 10,
            status = EventStatus.ONGOING,
            createdAt = "Data awal",
        ),
        MahjongEvent(
            id = 2L,
            createdBy = 1L,
            title = "Sparring Komunitas Minggu Sore",
            eventDate = "27 Des 2026",
            startTime = "15:00",
            endTime = "18:00",
            totalTables = 2,
            location = "Ruang Jade Lt. 2, Dago",
            bannerUri = null,
            minFan = 3,
            maxFan = 8,
            status = EventStatus.UPCOMING,
            createdAt = "Data awal",
        ),
        MahjongEvent(
            id = 3L,
            createdBy = 1L,
            title = "Kualifikasi Musim Gugur",
            eventDate = "30 Nov 2026",
            startTime = "19:00",
            endTime = "22:00",
            totalTables = 1,
            location = "Mahjongyuks Club, Bandung",
            bannerUri = null,
            minFan = 3,
            maxFan = 10,
            status = EventStatus.FINISHED,
            createdAt = "Data awal",
        ),
    )

    private fun seedPlayers(): List<EventPlayer> = listOf(
        EventPlayer(id = 1L, eventId = 1L, playerName = "Hendra Tan", tableNumber = 1, seatWind = SeatWind.EAST),
        EventPlayer(id = 2L, eventId = 1L, playerName = "Meilin Zhou", tableNumber = 1, seatWind = SeatWind.SOUTH),
        EventPlayer(id = 3L, eventId = 1L, playerName = "Arif Pratama", tableNumber = 1, seatWind = SeatWind.WEST),
        EventPlayer(id = 4L, eventId = 1L, playerName = "Sinta Halim", tableNumber = 1, seatWind = SeatWind.NORTH),
        EventPlayer(id = 5L, eventId = 1L, playerName = "Kevin Wijaya", tableNumber = 2, seatWind = SeatWind.EAST),
        EventPlayer(id = 6L, eventId = 1L, playerName = "Nadia Kusuma", tableNumber = 2, seatWind = SeatWind.SOUTH),
        EventPlayer(id = 7L, eventId = 1L, playerName = "Rizky Saputra", tableNumber = 2, seatWind = SeatWind.WEST),
        EventPlayer(id = 8L, eventId = 1L, playerName = "Clara Gunawan", tableNumber = 2, seatWind = SeatWind.NORTH),
        EventPlayer(id = 9L, eventId = 2L, playerName = "Daniel Lim", tableNumber = 1, seatWind = SeatWind.EAST),
    )

    private fun seedRounds(): List<MatchRoundScore> = listOf(
        MatchRoundScore(
            id = 3L,
            eventId = 1L,
            tableNumber = 2,
            roundNumber = 1,
            windRound = SeatWind.EAST,
            winnerPlayerId = 6L,
            discarderPlayerId = null,
            winType = WinType.ZIMO,
            fanCount = 5,
            pointsDelta = 96,
            loserPaymentEach = 32,
            opponentIdsAtRound = listOf(5L, 7L, 8L),
            recordedAt = "19:40",
        ),
        MatchRoundScore(
            id = 2L,
            eventId = 1L,
            tableNumber = 1,
            roundNumber = 2,
            windRound = SeatWind.EAST,
            winnerPlayerId = 2L,
            discarderPlayerId = 4L,
            winType = WinType.DISCARD,
            fanCount = 4,
            pointsDelta = 32,
            loserPaymentEach = 32,
            opponentIdsAtRound = listOf(4L),
            recordedAt = "19:25",
        ),
        MatchRoundScore(
            id = 1L,
            eventId = 1L,
            tableNumber = 1,
            roundNumber = 1,
            windRound = SeatWind.EAST,
            winnerPlayerId = 1L,
            discarderPlayerId = null,
            winType = WinType.ZIMO,
            fanCount = 3,
            pointsDelta = 24,
            loserPaymentEach = 8,
            opponentIdsAtRound = listOf(2L, 3L, 4L),
            recordedAt = "19:05",
        ),
    )
}
