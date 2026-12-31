package com.example.bookquest.ui.settings

import data.model.ReadingStatistics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ReadingStatisticsStateTest {
    @Test fun zeroHistoryIsSuccessNotError() = runBlocking {
        val zero = ReadingStatistics()
        val states = observeStatisticsState({ flowOf(zero) }, { fail("Unexpected error") }).toList()
        assertEquals(listOf(ReadingStatisticsState.Loading, ReadingStatisticsState.Success(zero)), states)
    }

    @Test fun newResultsAreEmitted() = runBlocking {
        val a = ReadingStatistics(totalWordsRead = 100)
        val b = a.copy(totalWordsRead = 300)
        val states = observeStatisticsState({ flowOf(a, b) }, { fail("Unexpected error") }).toList()
        assertEquals(listOf(ReadingStatisticsState.Loading, ReadingStatisticsState.Success(a),
            ReadingStatisticsState.Success(b)), states)
    }

    // AC-partial: UC-006/AC-4
    @Test fun failedQueryIsErrorNotZero() = runBlocking {
        val errors = mutableListOf<Throwable>()
        val states = observeStatisticsState({ flow { throw IllegalStateException("query failed") } },
            { errors.add(it) }).toList()
        assertEquals(listOf(ReadingStatisticsState.Loading, ReadingStatisticsState.Error), states)
        assertEquals(1, errors.size)
    }

    @Test fun missingUserIsError() = runBlocking {
        val states = observeStatisticsState({ flowOf(null) }, {}).toList()
        assertEquals(listOf(ReadingStatisticsState.Loading, ReadingStatisticsState.Error), states)
    }

    @Test fun sourceInitializationFailureIsHandledAndNewCollectionCanRetry() = runBlocking {
        var attempts = 0
        val source = {
            attempts++
            if (attempts == 1) error("initialization failed")
            flowOf(ReadingStatistics())
        }
        val states = observeStatisticsState(source, {})
        assertEquals(listOf(ReadingStatisticsState.Loading, ReadingStatisticsState.Error), states.toList())
        assertEquals(listOf(ReadingStatisticsState.Loading, ReadingStatisticsState.Success(ReadingStatistics())),
            states.toList())
    }

    @Test fun cancellationIsNotReportedAsDatabaseError() = runBlocking {
        var reported = false
        var cancelled = false
        try {
            observeStatisticsState({ flow { throw CancellationException("cancelled") } },
                { reported = true }).toList()
        } catch (_: CancellationException) { cancelled = true }
        assertTrue(cancelled)
        assertTrue(!reported)
    }
}
