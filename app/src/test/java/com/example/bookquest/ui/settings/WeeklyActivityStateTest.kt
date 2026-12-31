package com.example.bookquest.ui.settings

import data.model.ReadingDayStatus
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyActivityStateTest {
    private val wednesday = Instant.parse("2026-12-09T12:00:00Z")

    // AC-partial: UC-006/AC-3
    @Test fun emptyHistoryIsSuccess() = runBlocking {
        val states = observeWeeklyActivityState({ flowOf("UTC") }, { _, _ -> flowOf(emptyList()) },
            { error("Unexpected error: $it") }, { flowOf(wednesday) }).toList()
        assertEquals(WeeklyActivityState.Loading, states.first())
        val result = states.last() as WeeklyActivityState.Success
        assertEquals(7, result.activity.days.size)
        assertTrue(result.activity.days.none { it.status == ReadingDayStatus.QUALIFIED })
    }

    @Test fun databaseUpdatesAreEmitted() = runBlocking {
        val states = observeWeeklyActivityState({ flowOf("UTC") }, { _, _ ->
            flowOf(emptyList(), listOf("2026-12-09"))
        }, { error("Unexpected error: $it") }, { flowOf(wednesday) }).toList()
        val results = states.filterIsInstance<WeeklyActivityState.Success>()
        assertEquals(2, results.size)
        assertEquals(ReadingDayStatus.TODAY_PENDING, results.first().activity.days[2].status)
        assertEquals(ReadingDayStatus.QUALIFIED, results.last().activity.days[2].status)
    }

    // AC-partial: UC-006/AC-4
    @Test fun missingUserAndQueryFailureAreErrors() = runBlocking {
        val errors = mutableListOf<Throwable>()
        val absent = observeWeeklyActivityState({ flowOf(null) }, { _, _ -> flowOf(emptyList()) },
            { errors.add(it) }, { flowOf(wednesday) }).toList()
        val failed = observeWeeklyActivityState({ flowOf("UTC") }, { _, _ -> flow { error("SQL failure") } },
            { errors.add(it) }, { flowOf(wednesday) }).toList()
        assertEquals(WeeklyActivityState.Error, absent.last())
        assertEquals(WeeklyActivityState.Error, failed.last())
        assertEquals(2, errors.size)
    }

    @Test fun initializationFailureCanBeRetried() = runBlocking {
        var attempts = 0
        val source = observeWeeklyActivityState({
            if (++attempts == 1) error("initialization failure")
            flowOf("UTC")
        }, { _, _ -> flowOf(emptyList()) }, {}, { flowOf(wednesday) })
        assertEquals(WeeklyActivityState.Error, source.toList().last())
        assertTrue(source.toList().last() is WeeklyActivityState.Success)
    }

    @Test fun localMidnightRequeriesNewWeek() = runBlocking {
        val ranges = mutableListOf<Pair<String, String>>()
        val firstQuery = CompletableDeferred<Unit>()
        val states = observeWeeklyActivityState({ flowOf("Asia/Ho_Chi_Minh") }, { start, end ->
            ranges.add(start to end)
            firstQuery.complete(Unit)
            flowOf(emptyList())
        }, { error("Unexpected error: $it") }, {
            flow {
                emit(Instant.parse("2026-12-13T16:59:59Z"))
                firstQuery.await()
                emit(Instant.parse("2026-12-13T17:00:00Z"))
            }
        }).toList()
        assertEquals(listOf("2026-12-07" to "2026-12-14", "2026-12-14" to "2026-12-21"), ranges)
        assertEquals("2026-12-14", (states.last() as WeeklyActivityState.Success).activity.weekStart.toString())
    }

    @Test fun cancellationIsNotReportedAsFailure() = runBlocking {
        var reported = false
        var cancelled = false
        try {
            observeWeeklyActivityState({ flow { throw CancellationException("cancelled") } },
                { _, _ -> flowOf(emptyList()) }, { reported = true }, { flowOf(wednesday) }).toList()
        } catch (_: CancellationException) { cancelled = true }
        assertTrue(cancelled)
        assertTrue(!reported)
    }
}
