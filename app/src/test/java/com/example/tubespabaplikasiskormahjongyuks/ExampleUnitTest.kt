package com.example.tubespabaplikasiskormahjongyuks

import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.repository.InMemoryMahjongRepository
import org.junit.Assert.assertEquals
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
}
