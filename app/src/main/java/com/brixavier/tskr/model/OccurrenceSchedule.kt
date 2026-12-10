package com.brixavier.tskr.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

fun futureOccurrenceEpoch(date: LocalDate, time: LocalTime, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    val local = LocalDateTime.of(date, time)
    // Use the same earlier offset as ordinary alarms. A missing local time needs an explicit correction.
    val offset = zone.rules.getValidOffsets(local).firstOrNull() ?: return null
    return local.toInstant(offset).toEpochMilli().takeIf { it > nowMs }
}

fun snoozeAfterMinutes(minutes: Long, nowMs: Long): Long? =
    minutes.takeIf { it > 0 && it <= (Long.MAX_VALUE - nowMs) / 60_000L }?.let { nowMs + it * 60_000L }
