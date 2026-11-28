package com.futureape.kanleme.data.repository

import java.time.LocalDate
import java.time.ZoneId

internal data class PhotoDateRange(val start: LocalDate, val endInclusive: LocalDate) {
    init {
        require(start <= endInclusive && start.year >= MIN_YEAR && endInclusive.year <= 9999)
    }

    fun toDateMode(): String = "$PREFIX$start/$endInclusive"

    fun queryBounds(zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> =
        start.atStartOfDay(zone).toInstant().toEpochMilli() to
            endInclusive.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    companion object {
        const val MIN_YEAR = 1900
        const val PREFIX = "range:"
        private val encodedRange = Regex("""range:(\d{4}-\d{2}-\d{2})/(\d{4}-\d{2}-\d{2})""")

        fun fromDateMode(mode: String): PhotoDateRange? {
            val dates = encodedRange.matchEntire(mode)?.groupValues ?: return null
            return runCatching { PhotoDateRange(LocalDate.parse(dates[1]), LocalDate.parse(dates[2])) }.getOrNull()
        }
    }
}
