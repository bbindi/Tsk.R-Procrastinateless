package com.brixavier.tskr.model

import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

internal enum class QuickScheduleChoice { TODAY, TOMORROW, WEEKEND, CUSTOM, LATER }

internal data class QuickSchedule(
    val date: LocalDate,
    val time: LocalTime,
    val notify7Days: Boolean = false,
    val notify24Hours: Boolean = false,
    val notifyDueNow: Boolean = false,
    val selectedZone: ZoneId? = null,
    val shortcutAnchor: LocalDate? = null
) {
    fun isCurrent(now: ZonedDateTime): Boolean =
        (selectedZone == null || selectedZone == now.zone) &&
            (shortcutAnchor == null || shortcutAnchor == now.toLocalDate())

    fun advanceIsFuture(now: ZonedDateTime, days: Long): Boolean =
        isCurrent(now) && ordinaryAdvanceEpoch(date.atTime(time), now.zone, days) > now.toInstant().toEpochMilli()

    fun isConfirmable(clock: Clock): Boolean {
        val now = ZonedDateTime.now(clock)
        return isValid(Clock.fixed(now.toInstant(), now.zone)) &&
            (!notify24Hours || advanceIsFuture(now, 1)) &&
            (!notify7Days || advanceIsFuture(now, 7))
    }

    fun isValid(clock: Clock): Boolean {
        val now = ZonedDateTime.now(clock)
        return isCurrent(now) && time.second == 0 && time.nano == 0 &&
            futureOccurrenceEpoch(date, time, now.toInstant().toEpochMilli(), now.zone) != null
    }
}

internal fun isPointTaskOverdue(point: LocalDateTime?, now: ZonedDateTime): Boolean =
    point?.atZone(now.zone)?.toInstant()?.isBefore(now.toInstant().truncatedTo(ChronoUnit.MINUTES)) == true

internal fun ordinaryAdvanceEpoch(due: LocalDateTime, zone: ZoneId, days: Long): Long =
    due.minusDays(days).atZone(zone).toInstant().toEpochMilli()

internal val defaultWeekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

/** Android ICU numbers days from Sunday=1. This converts full-day regional conventions only. */
internal fun wholeWeekendDays(onset: Int, onsetMillis: Int, cease: Int, ceaseMillis: Int): Set<DayOfWeek> {
    if (onset !in 1..7 || cease !in 1..7 || onsetMillis != 0 ||
        (ceaseMillis != 0 && ceaseMillis != 86_400_000)) return defaultWeekend
    fun day(number: Int) = DayOfWeek.of((number + 5) % 7 + 1)
    val start = day(onset)
    val end = day(cease).let { if (ceaseMillis == 0) it.minus(1) else it }
    val length = (end.value - start.value + 7) % 7 + 1
    if (length == 7) return defaultWeekend
    return (0 until length).mapTo(linkedSetOf()) { start.plus(it.toLong()) }
}

internal fun resolveQuickDates(
    choice: QuickScheduleChoice,
    now: ZonedDateTime,
    weekend: Set<DayOfWeek> = defaultWeekend
): List<LocalDate> {
    val today = now.toLocalDate()
    return when (choice) {
        QuickScheduleChoice.TODAY -> listOf(today)
        QuickScheduleChoice.TOMORROW -> listOf(today.plusDays(1))
        QuickScheduleChoice.WEEKEND -> {
            val days = weekend.ifEmpty { defaultWeekend }
            val first = (0L..13L).asSequence().map(today::plusDays)
                .firstOrNull { it.dayOfWeek in days && hasFutureMinute(it, now) }
            if (first == null) emptyList() else generateSequence(first) { it.plusDays(1) }
                .take(7).takeWhile { it.dayOfWeek in days }
                .filter { hasFutureMinute(it, now) }.toList()
        }
        QuickScheduleChoice.CUSTOM, QuickScheduleChoice.LATER -> emptyList()
    }
}

internal fun hasFutureMinute(date: LocalDate, now: ZonedDateTime): Boolean {
    val last = date.atTime(23, 59)
    val transition = now.zone.rules.getTransition(last)
    val candidate = if (transition?.isGap == true) {
        transition.dateTimeBefore.minusNanos(1).withSecond(0).withNano(0)
    } else last
    return candidate.toLocalDate() == date &&
        futureOccurrenceEpoch(date, candidate.toLocalTime(), now.toInstant().toEpochMilli(), now.zone) != null
}
