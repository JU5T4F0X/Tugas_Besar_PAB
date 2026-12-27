package com.example.tubespabaplikasiskormahjongyuks

import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHand
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHandCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.remote.UserDto
import com.example.tubespabaplikasiskormahjongyuks.data.repository.InMemoryMahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.AuthViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.common.EventDateFormatter
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun dtoAndEmulatorUrlMapping_convertsBackendPayloadsCorrectly() {
        val adminDto = UserDto(
            id = 1L,
            name = "Panitia Mahjongyuks",
            email = "admin@mahjongyuks.id",
            role = "admin",
            avatarUrl = "http://localhost:3000/uploads/avatars/a.png",
        )
        assertEquals(UserRole.ADMIN, adminDto.toDomain().role)
        assertEquals(
            "http://127.0.0.1:3000/uploads/avatars/a.png",
            ImageLoaderHelper.normalizeForEmulator(adminDto.avatarUrl!!),
        )
    }

    @Test
    fun playerRegistration_validatesFieldsAndPreventsAdminOrDuplicateEmail() = runBlocking {
        val vm = AuthViewModel(repository = InMemoryMahjongRepository)

        vm.onRegisterNameChanged("Raka Pratama")
        vm.onRegisterEmailChanged("raka.admin@gmail.com")
        vm.onRegisterPasswordChanged("rahasia123")
        vm.onRegisterConfirmPasswordChanged("beda123")
        assertFalse(vm.validateRegisterSnapshot())
        assertNotNull(vm.registerState.value.emailError)
        assertNotNull(vm.registerState.value.confirmPasswordError)

        val uniqueEmail = "raka.${System.currentTimeMillis()}@mahjongyuks.id"
        val regResult = InMemoryMahjongRepository.registerPlayer(
            name = "Raka Pratama",
            email = uniqueEmail,
            password = "rahasia123",
        )
        assertTrue(regResult.isSuccess)
        assertEquals(UserRole.USER, regResult.getOrNull()?.role)

        val dupResult = InMemoryMahjongRepository.registerPlayer(
            name = "Raka Kedua",
            email = uniqueEmail,
            password = "rahasia123",
        )
        assertTrue(dupResult.isFailure)
    }

    @Test
    fun hkosCalculator_matchesAccumulativeNoMinusTable() {
        assertEquals(16, HkosCalculator.discardBasePoints(3))
        assertEquals(24, HkosCalculator.zimoTotalPoints(3))
        assertEquals(64, HkosCalculator.discardBasePoints(5))
        assertEquals(96, HkosCalculator.zimoTotalPoints(5))
        assertEquals(256, HkosCalculator.discardBasePoints(8))
        assertEquals(384, HkosCalculator.zimoTotalPoints(10))

        val tablePlayers = listOf(
            EventPlayer(1, 1, playerName = "A", tableNumber = 1, seatWind = SeatWind.EAST),
            EventPlayer(2, 1, playerName = "B", tableNumber = 1, seatWind = SeatWind.SOUTH),
            EventPlayer(3, 1, playerName = "C", tableNumber = 1, seatWind = SeatWind.WEST),
            EventPlayer(4, 1, playerName = "D", tableNumber = 1, seatWind = SeatWind.NORTH),
        )

        val zimoImpacts = HkosCalculator.calculateImpacts(
            tablePlayers = tablePlayers,
            winType = WinType.ZIMO,
            winnerId = 1L,
            discarderId = null,
            fanCount = 3,
        )
        assertEquals(24, zimoImpacts.first { it.playerId == 1L }.delta)
        assertTrue(zimoImpacts.filter { it.playerId != 1L }.all { it.delta == 0 })

        val discardImpacts = HkosCalculator.calculateImpacts(
            tablePlayers = tablePlayers,
            winType = WinType.DISCARD,
            winnerId = 2L,
            discarderId = 4L,
            fanCount = 4,
        )
        assertEquals(32, discardImpacts.first { it.playerId == 2L }.delta)
        assertEquals(0, discardImpacts.first { it.playerId == 4L }.delta)
        assertEquals(0, discardImpacts.first { it.playerId == 1L }.delta)
        assertTrue(discardImpacts.all { it.delta >= 0 })
    }

    @Test
    fun userUiState_filtersEventsAndLeaderboardForMember() {
        val memberProfile = InMemoryMahjongRepository.loginWithKeywordRule("pemain@mahjongyuks.id")
        val memberState = UserUiState(
            currentUser = memberProfile,
            events = InMemoryMahjongRepository.events.value,
            allPlayers = InMemoryMahjongRepository.players.value,
            allRounds = InMemoryMahjongRepository.rounds.value,
            eventSearchQuery = "Dago",
            leaderboardSearchQuery = "Nadia",
        )
        assertEquals(UserRole.USER, memberState.currentUser?.role)
        assertEquals(1, memberState.filteredEvents.size)
        assertTrue(memberState.leaderboardPlayers.all { it.playerName.contains("Nadia") })

        val allEventsState = memberState.copy(eventSearchQuery = "")
        assertTrue(allEventsState.filteredEvents.size >= 3)

        // Uji akumulasi Leaderboard Global lintas event untuk pemain dengan nama sama
        val extraEventPlayer = EventPlayer(
            id = 99L,
            eventId = 2L,
            playerName = "Hendra Tan",
            tableNumber = 1,
            seatWind = SeatWind.SOUTH,
            totalScore = 96,
        )
        val globalState = memberState.copy(
            allPlayers = InMemoryMahjongRepository.players.value + extraEventPlayer,
            leaderboardSearchQuery = "",
        )
        val hendraGlobal = globalState.globalLeaderboard.first { it.playerName == "Hendra Tan" }
        assertEquals(2, hendraGlobal.eventsPlayed)
        assertTrue(hendraGlobal.totalScore >= 120)
        assertEquals(1, hendraGlobal.rank)

        // Pencarian mempertahankan peringkat global asli pemain
        val filteredGlobal = globalState.copy(leaderboardSearchQuery = "Meilin").globalLeaderboard
        assertEquals(1, filteredGlobal.size)
        assertTrue(filteredGlobal.first().rank > 1)
    }

    @Test
    fun eventDateFormatter_standardizesCalendarUtcDatesAndRejectsFreeText() {
        val jan10Utc = LocalDate.of(2027, 1, 10)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        assertEquals("10 Jan 2027", EventDateFormatter.formatUtcMillis(jan10Utc))
        assertEquals(jan10Utc, EventDateFormatter.parseToUtcMillisOrNull("10 Jan 2027"))
        assertEquals("05 Agu 2027", EventDateFormatter.normalizeOrNull("5 Agustus 2027"))
        assertEquals("26 Des 2026", EventDateFormatter.normalizeOrNull("2026-12-26"))
        assertNull(EventDateFormatter.normalizeOrNull("10"))
        assertNull(EventDateFormatter.normalizeOrNull("besok malam"))
    }

    @Test
    fun time24hAndPerTableRoundScoring_validatesScheduleAndIndependentTableTempo() = runBlocking {
        assertEquals("09:05", EventDateFormatter.formatTime24h(9, 5))
        assertTrue(EventDateFormatter.isValidTimeRange("13:00", "16:00"))
        assertFalse(EventDateFormatter.isValidTimeRange("16:00", "13:00"))
        assertFalse(EventDateFormatter.isValidTimeRange("14:00", "14:00"))

        // Event 2 di InMemoryMahjongRepository hanya punya 1 pemain di Meja 1 -> harus ditolak sebelum 4 pemain lengkap
        val incompleteTableAttempt = InMemoryMahjongRepository.upsertRoundScore(
            id = null,
            eventId = 2L,
            tableNumber = 1,
            windRound = SeatWind.EAST,
            winType = WinType.ZIMO,
            winnerPlayerId = 9L,
            discarderPlayerId = null,
            fanCount = 3,
        )
        assertTrue(incompleteTableAttempt.isFailure)

        // Event 1 punya 4 pemain di Meja 1 (sudah 2 ronde) dan 4 pemain di Meja 2 (sudah 1 ronde)
        val table1Round3 = InMemoryMahjongRepository.upsertRoundScore(
            id = null,
            eventId = 1L,
            tableNumber = 1,
            windRound = SeatWind.EAST,
            winType = WinType.ZIMO,
            winnerPlayerId = 1L,
            discarderPlayerId = null,
            fanCount = 3,
        )
        assertTrue(table1Round3.isSuccess)
        assertEquals(3, table1Round3.getOrNull()?.roundNumber)

        val table2Round2 = InMemoryMahjongRepository.upsertRoundScore(
            id = null,
            eventId = 1L,
            tableNumber = 2,
            windRound = SeatWind.EAST,
            winType = WinType.DISCARD,
            winnerPlayerId = 5L,
            discarderPlayerId = 7L,
            fanCount = 4,
        )
        assertTrue(table2Round2.isSuccess)
        assertEquals(2, table2Round2.getOrNull()?.roundNumber)
    }

    @Test
    fun winningHandCalculator_sumsCheatsheetHandsAndResolvesConflicts() {
        var selected = emptySet<WinningHand>()
        selected = WinningHandCalculator.toggle(selected, WinningHand.ALL_TRIPLETS)
        selected = WinningHandCalculator.toggle(selected, WinningHand.DRAGON_RED)
        selected = WinningHandCalculator.toggle(selected, WinningHand.SEAT_WIND)
        assertEquals(5, WinningHandCalculator.rawFan(selected))
        assertEquals(5, WinningHandCalculator.effectiveFan(selected, 10))

        // All Sequences melepas kombinasi pong/triplet yang bertentangan
        selected = WinningHandCalculator.toggle(selected, WinningHand.ALL_SEQUENCES)
        assertEquals(setOf(WinningHand.ALL_SEQUENCES), selected)
        assertEquals(1, WinningHandCalculator.rawFan(selected))

        // Full Flush (7) + Big 3 Dragons (8) = 15 Fan mentah, dibatasi limit event 10 Fan
        var limitHands = emptySet<WinningHand>()
        limitHands = WinningHandCalculator.toggle(limitHands, WinningHand.FULL_FLUSH)
        limitHands = WinningHandCalculator.toggle(limitHands, WinningHand.BIG_THREE_DRAGONS)
        assertEquals(15, WinningHandCalculator.rawFan(limitHands))
        assertEquals(10, WinningHandCalculator.effectiveFan(limitHands, 10))
        assertTrue(WinningHandCalculator.isLimit(limitHands, 10))

        // Chicken Hand berdiri sendiri (0 Fan)
        val chicken = WinningHandCalculator.toggle(limitHands, WinningHand.CHICKEN)
        assertEquals(setOf(WinningHand.CHICKEN), chicken)
        assertEquals(0, WinningHandCalculator.rawFan(chicken))

        // Serialisasi dan parsing kode ke/dari backend
        val codes = WinningHandCalculator.toCodes(limitHands)
        assertEquals(limitHands.sortedBy { it.ordinal }, WinningHand.parseCodes(codes))
    }

    @Test
    fun adminDashboardMonitoredEvents_excludesFinishedAndCapsAtThreeLatestActive() {
        val sampleEvents = listOf(
            MahjongEvent(1L, 1L, "Event Lama Selesai", "20 Des 2026", location = "A", status = EventStatus.FINISHED),
            MahjongEvent(2L, 1L, "Upcoming 1", "27 Des 2026", location = "A", status = EventStatus.UPCOMING),
            MahjongEvent(3L, 1L, "Ongoing 1", "26 Des 2026", location = "A", status = EventStatus.ONGOING),
            MahjongEvent(4L, 1L, "Upcoming 2", "28 Des 2026", location = "A", status = EventStatus.UPCOMING),
            MahjongEvent(5L, 1L, "Upcoming 3 Terbaru", "29 Des 2026", location = "A", status = EventStatus.UPCOMING),
            MahjongEvent(6L, 1L, "Baru Selesai", "26 Des 2026", location = "A", status = EventStatus.FINISHED),
        )
        val adminState = AdminUiState(events = sampleEvents)
        val monitored = adminState.monitoredDashboardEvents

        assertEquals(3, monitored.size)
        assertTrue(monitored.none { it.status == EventStatus.FINISHED })
        assertEquals(listOf(3L, 5L, 4L), monitored.map { it.id })
    }
}
