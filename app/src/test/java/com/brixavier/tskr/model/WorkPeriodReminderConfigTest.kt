package com.brixavier.tskr.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WorkPeriodReminderConfigTest {
    private val zone = ZoneId.of("America/New_York")
    private val day = LocalDate.of(2027, 11, 7)

    @Test fun dateOnlyRequiresExplicitTimeAndRejectsDuplicateOrReversedAlerts() {
        val range = WorkPeriod.DateOnly(day, day)
        assertNull(WorkPeriodReminderConfig().localTimes(range, zone))
        val nine = LocalTime.of(9, 0)
        assertNull(WorkPeriodReminderConfig(startEnabled = true, startTime = nine, endTime = nine).localTimes(range, zone))
        assertNull(WorkPeriodReminderConfig(startEnabled = true, startTime = nine, endTime = nine.minusMinutes(1)).localTimes(range, zone))
        assertEquals(mapOf(WorkPeriodReminderPurpose.END to day.atTime(nine)),
            WorkPeriodReminderConfig(endTime = nine).localTimes(range, zone))
        assertNotNull(WorkPeriodReminderConfig(endTime = nine, checkIn = day.atTime(16, 0))
            .localTimes(range, zone))
        assertEquals(emptyMap<WorkPeriodReminderPurpose, Any>(),
            WorkPeriodReminderConfig(endEnabled = false).localTimes(range, zone))
    }

    @Test fun timedDefaultsEndToBoundaryAndChecksIntermediate() {
        val start = day.atTime(1, 15)
        val end = start.plusHours(2)
        val range = WorkPeriod.Timed(start, end)
        assertEquals(mapOf(WorkPeriodReminderPurpose.END to end), WorkPeriodReminderConfig().localTimes(range, zone))
        assertNull(WorkPeriodReminderConfig(checkIn = end).localTimes(range, zone))
        val config = WorkPeriodReminderConfig(startEnabled = true, checkIn = start.plusMinutes(15))
        assertEquals(3, config.localTimes(range, zone)?.size)
        assertEquals("-04:00", start.workPeriodInstant(zone)!!.atZone(zone).offset.toString())
        assertNull(config.localTimes(WorkPeriod.Timed(start, start.plusMinutes(10)), zone))
    }

    @Test fun dateOnlyTimesInGapAreRejected() {
        val spring = LocalDate.of(2027, 3, 14)
        assertNull(WorkPeriodReminderConfig(endTime = LocalTime.of(2, 15))
            .localTimes(WorkPeriod.DateOnly(spring, spring), zone))
    }
}
