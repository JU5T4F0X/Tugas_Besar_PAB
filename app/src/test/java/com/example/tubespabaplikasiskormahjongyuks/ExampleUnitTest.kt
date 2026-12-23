package com.example.tubespabaplikasiskormahjongyuks

import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.repository.InMemoryMahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.AuthViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun loginKeywordDetection_routesAdminAndRegularUser() {
        val adminProfile = InMemoryMahjongRepository.loginWithKeywordRule("panitia.Admin@mahjongyuks.id")
        assertEquals(UserRole.ADMIN, adminProfile.role)

        val userProfile = InMemoryMahjongRepository.loginWithKeywordRule("pemain@mahjongyuks.id")
        assertEquals(UserRole.USER, userProfile.role)
    }

    @Test
    fun playerRegistration_validatesFieldsAndPreventsAdminOrDuplicateEmail() {
        val vm = AuthViewModel()

        // Menolak kata kunci "admin" dan konfirmasi password berbeda
        vm.onRegisterNameChanged("Raka Pratama")
        vm.onRegisterEmailChanged("raka.admin@gmail.com")
        vm.onRegisterPasswordChanged("rahasia123")
        vm.onRegisterConfirmPasswordChanged("beda123")
        assertNull(vm.submitRegister())
        assertNotNull(vm.registerState.value.emailError)
        assertNotNull(vm.registerState.value.confirmPasswordError)

        // Registrasi pemain valid berhasil dan tersimpan di memori
        val uniqueEmail = "raka.${System.currentTimeMillis()}@mahjongyuks.id"
        vm.onRegisterNameChanged("Raka Pratama")
        vm.onRegisterEmailChanged(uniqueEmail)
        vm.onRegisterPasswordChanged("rahasia123")
        vm.onRegisterConfirmPasswordChanged("rahasia123")
        val created = vm.submitRegister()
        assertNotNull(created)
        assertEquals(UserRole.USER, created?.role)
        assertEquals("Raka Pratama", created?.name)

        // Email yang sama tidak boleh didaftarkan dua kali
        vm.onRegisterNameChanged("Raka Kedua")
        vm.onRegisterEmailChanged(uniqueEmail)
        vm.onRegisterPasswordChanged("rahasia123")
        vm.onRegisterConfirmPasswordChanged("rahasia123")
        assertNull(vm.submitRegister())
        assertNotNull(vm.registerState.value.emailError)
    }

    @Test
    fun hkosCalculator_matchesPrdConversionTable() {
        assertEquals(16, HkosCalculator.discardBasePoints(3))
        assertEquals(8, HkosCalculator.zimoPerLoserPoints(3))
        assertEquals(64, HkosCalculator.discardBasePoints(5))
        assertEquals(32, HkosCalculator.zimoPerLoserPoints(5))
        assertEquals(256, HkosCalculator.discardBasePoints(8))
        assertEquals(128, HkosCalculator.zimoPerLoserPoints(10))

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
        assertTrue(zimoImpacts.filter { it.playerId != 1L }.all { it.delta == -8 })
        assertEquals(0, zimoImpacts.sumOf { it.delta })

        val discardImpacts = HkosCalculator.calculateImpacts(
            tablePlayers = tablePlayers,
            winType = WinType.DISCARD,
            winnerId = 2L,
            discarderId = 4L,
            fanCount = 4,
        )
        assertEquals(32, discardImpacts.first { it.playerId == 2L }.delta)
        assertEquals(-32, discardImpacts.first { it.playerId == 4L }.delta)
        assertEquals(0, discardImpacts.first { it.playerId == 1L }.delta)
        assertEquals(0, discardImpacts.sumOf { it.delta })
    }

    @Test
    fun userUiState_filtersEventsAndLeaderboardAndDetectsGuestMode() {
        val guestProfile = InMemoryMahjongRepository.loginAsGuest()
        val guestState = UserUiState(
            currentUser = guestProfile,
            events = InMemoryMahjongRepository.events.value,
            allPlayers = InMemoryMahjongRepository.players.value,
            allRounds = InMemoryMahjongRepository.rounds.value,
            eventSearchQuery = "Dago",
            leaderboardSearchQuery = "Nadia",
        )
        assertTrue(guestState.isGuest)
        assertEquals(1, guestState.filteredEvents.size)
        assertTrue(guestState.leaderboardPlayers.all { it.playerName.contains("Nadia") })

        val memberProfile = InMemoryMahjongRepository.loginWithKeywordRule("pemain@mahjongyuks.id")
        val memberState = guestState.copy(currentUser = memberProfile, eventSearchQuery = "")
        assertFalse(memberState.isGuest)
        assertTrue(memberState.filteredEvents.size >= 3)
    }
}
