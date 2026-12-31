package data

import org.junit.Assert.assertEquals
import org.junit.Test

class CoinRulesTest {

    @Test
    fun streaksShorterThanThreeDaysEarnNothing() {
        assertEquals(0, CoinRules.streakReward(0))
        assertEquals(0, CoinRules.streakReward(1))
        assertEquals(0, CoinRules.streakReward(2))
    }

    // AC-partial: UC-009/AC-1
    @Test
    fun threeToSevenDaysEarnTwentyCoins() {
        assertEquals(20, CoinRules.streakReward(3))
        assertEquals(20, CoinRules.streakReward(7))
    }

    // AC-partial: UC-009/AC-1
    @Test
    fun eightToFourteenDaysEarnFortyCoins() {
        assertEquals(40, CoinRules.streakReward(8))
        assertEquals(40, CoinRules.streakReward(14))
    }

    // AC-partial: UC-009/AC-1
    @Test
    fun fifteenOrMoreDaysEarnSixtyCoins() {
        assertEquals(60, CoinRules.streakReward(15))
        assertEquals(60, CoinRules.streakReward(100))
    }
}