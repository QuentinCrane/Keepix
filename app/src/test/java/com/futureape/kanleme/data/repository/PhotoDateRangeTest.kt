package com.futureape.kanleme.data.repository

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoDateRangeTest {
    @Test
    fun storedRangeRoundTripsAcrossAYearBoundary() {
        val mode = "range:2018-12-31/2019-01-02"
        val range = PhotoDateRange(LocalDate.of(2018, 12, 31), LocalDate.of(2019, 1, 2))

        assertEquals(mode, range.toDateMode())
        assertEquals(range, PhotoDateRange.fromDateMode(mode))
        assertEquals(
            Instant.parse("2018-12-30T16:00:00Z").toEpochMilli() to
                Instant.parse("2019-01-02T16:00:00Z").toEpochMilli(),
            range.queryBounds(ZoneId.of("Asia/Shanghai")),
        )
    }

    @Test
    fun oneDayRangeIncludesAWholeLocalDayAcrossDaylightSavingTime() {
        val day = LocalDate.of(2020, 3, 8)
        val bounds = PhotoDateRange(day, day).queryBounds(ZoneId.of("America/New_York"))

        assertEquals(Instant.parse("2020-03-08T05:00:00Z").toEpochMilli(), bounds.first)
        assertEquals(Instant.parse("2020-03-09T04:00:00Z").toEpochMilli(), bounds.second)
    }

    @Test
    fun rejectsInvalidAndReversedRanges() {
        assertNull(PhotoDateRange.fromDateMode("range:2019-02-29/2019-03-01"))
        assertNull(PhotoDateRange.fromDateMode("range:2019-03-01/2019-02-28"))
        assertNull(PhotoDateRange.fromDateMode("range:2019-03-01"))
        assertNull(PhotoDateRange.fromDateMode("y:2019"))
    }
}
