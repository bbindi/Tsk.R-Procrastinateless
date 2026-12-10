package com.brixavier.tskr.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** A task's local planning window. */
sealed interface WorkPeriod {
    operator fun contains(date: LocalDate): Boolean

    /** The first and last calendar dates are both included. */
    data class DateOnly(val start: LocalDate, val endInclusive: LocalDate) : WorkPeriod {
        init {
            require(start <= endInclusive) { "A work period must end on or after its start date" }
        }

        override fun contains(date: LocalDate): Boolean = date in start..endInclusive
    }

    /** The window includes its start and ends just before its end boundary. */
    data class Timed(val start: LocalDateTime, val endExclusive: LocalDateTime) : WorkPeriod {
        init {
            require(start < endExclusive) { "A timed work period must end after its start" }
        }

        override fun contains(date: LocalDate): Boolean {
            val endDate = endExclusive.toLocalDate()
            return date >= start.toLocalDate() &&
                (date < endDate || (date == endDate && endExclusive.toLocalTime() != LocalTime.MIDNIGHT))
        }

        /** Checks both endpoints for gaps in the supplied zone. Overlaps have valid local times. */
        fun hasValidLocalTimes(zone: ZoneId): Boolean =
            zone.rules.getValidOffsets(start).isNotEmpty() && zone.rules.getValidOffsets(endExclusive).isNotEmpty()
    }
}
