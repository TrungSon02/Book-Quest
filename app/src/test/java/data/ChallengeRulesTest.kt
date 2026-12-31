package data

import data.entity.DailyChallengeEntity
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChallengeRulesTest {

    private val pool = (1L..4L).map { id ->
        DailyChallengeEntity(
            id = id,
            name = "Challenge $id",
            description = "Description $id",
            requirement = 3,
            rewardCoins = 30
        )
    }

    @Test
    fun anEmptyPoolPicksNothing() {
        assertNull(ChallengeRules.pick(emptyList(), Random(1)))
    }

    // AC-partial: UC-014/AC-1
    @Test
    fun theSamePickComesFromThePool() {
        val chosen = ChallengeRules.pick(pool, Random(7))

        assertEquals(true, chosen in pool)
    }

    // AC-partial: UC-014/AC-1
    @Test
    fun everyChallengeCanBePicked() {
        val random = Random(42)
        val picked = (1..300).mapNotNull { ChallengeRules.pick(pool, random)?.id }.toSet()

        assertEquals(setOf(1L, 2L, 3L, 4L), picked)
    }

    @Test
    fun fractionIsLimitedBetweenZeroAndOne() {
        assertEquals(0f, ChallengeRules.fraction(0, 3), 0.001f)
        assertEquals(0.5f, ChallengeRules.fraction(450, 900), 0.001f)
        assertEquals(1f, ChallengeRules.fraction(9, 3), 0.001f)
        assertEquals(0f, ChallengeRules.fraction(2, 0), 0.001f)
    }

    // AC-partial: UC-014/AC-2
    @Test
    fun questionLabelShowsCountAndTarget() {
        assertEquals("2 / 3", ChallengeRules.progressLabel(ChallengeType.ANSWER_QUESTIONS, 2, 3))
    }

    // AC-partial: UC-014/AC-2
    @Test
    fun wordLabelShowsWords() {
        assertEquals("120 / 500 words", ChallengeRules.progressLabel(ChallengeType.READ_WORDS, 120, 500))
    }

    // AC-partial: UC-014/AC-2
    @Test
    fun sessionLabelShowsMinutesAndSeconds() {
        assertEquals("7:30 / 15:00", ChallengeRules.progressLabel(ChallengeType.LONG_SESSION, 450, 900))
        assertEquals("0:05 / 15:00", ChallengeRules.progressLabel(ChallengeType.LONG_SESSION, 5, 900))
    }

    @Test
    fun labelNeverShowsMoreThanTheTarget() {
        assertEquals("3 / 3", ChallengeRules.progressLabel(ChallengeType.ANSWER_QUESTIONS, 8, 3))
    }

    // AC-partial: UC-014/AC-3, UC-014/AC-6
    @Test
    fun addingProgressStopsAtTheTarget() {
        assertEquals(2, ChallengeRules.addCapped(1, 1, 3))
        assertEquals(3, ChallengeRules.addCapped(2, 5, 3))
        assertEquals(500, ChallengeRules.addCapped(480, 120, 500))
    }

    // AC-partial: UC-014/AC-6
    @Test
    fun theTargetIsReachedExactlyAtTheRequirement() {
        assertEquals(false, ChallengeRules.isReached(2, 3))
        assertEquals(true, ChallengeRules.isReached(3, 3))
        assertEquals(false, ChallengeRules.isReached(0, 0))
    }

    // AC-partial: UC-014/AC-5
    @Test
    fun bestProgressKeepsTheLongestValue() {
        assertEquals(300, ChallengeRules.bestCapped(0, 300, 900))
        assertEquals(300, ChallengeRules.bestCapped(300, 120, 900))
        assertEquals(900, ChallengeRules.bestCapped(300, 5000, 900))
    }

    // AC-partial: UC-014/AC-5
    @Test
    fun sessionSecondsComesFromTheTwoTimes() {
        assertEquals(900, ChallengeRules.sessionSeconds("2026-12-10 10:00:00", "2026-12-10 10:15:00"))
        assertEquals(0, ChallengeRules.sessionSeconds("2026-12-10 10:15:00", "2026-12-10 10:00:00"))
        assertEquals(0, ChallengeRules.sessionSeconds("nonsense", "2026-12-10 10:00:00"))
    }
}