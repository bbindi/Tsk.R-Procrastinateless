package com.brixavier.tskr.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.brixavier.tskr.model.*
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.YearMonth
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CalendarWorkPeriodsRtlTest {
    @get:Rule val compose = createComposeRule()

    @Test fun backgroundStaysInTheWeekWhenDateSelectionChanges() {
        val month = YearMonth.of(2027, 2)
        val first = month.atDay(1)
        val last = month.atDay(3)
        val selected = mutableStateOf(first)
        val range = WorkPeriod.DateOnly(first, last)
        val state = workPeriodState("coverage", WorkPeriodEligibility.ELIGIBLE, range, Clock.systemUTC())
        val task = Reminder("point", "Point", first.toString(), "10:00")
        val ordinary = CalendarUtils.mapToCalendarItems(listOf(task), emptyList(), emptyList(), first.atStartOfDay(java.time.ZoneOffset.UTC))
        compose.setContent {
            ReminderAppTheme {
                MonthViewGrid(CalendarUtils.generateMonthGrid(month, first, DayOfWeek.MONDAY),
                    selected.value, ordinary, listOf(CalendarWorkPeriod("Connected", range, state)),
                    Locale.US, { selected.value = it }, {}, {})
            }
        }
        val background = compose.onNodeWithTag("calendar-range-background", useUnmergedTree = true)
        val indicator = compose.onNodeWithTag("calendar-period-indicator", useUnmergedTree = true)
        val rangeBounds = background.getUnclippedBoundsInRoot()
        val cell = compose.onNodeWithContentDescription(
            CalendarUtils.getDateCellContentDescription(last, 1, false, false))
        val cellBounds = cell.getUnclippedBoundsInRoot()
        val laneBounds = indicator.getUnclippedBoundsInRoot()
        assertTrue(rangeBounds.top == cellBounds.top && rangeBounds.bottom >= laneBounds.bottom)
        assertTrue(rangeBounds.left < cellBounds.left && rangeBounds.right > cellBounds.left)
        compose.onNodeWithTag("calendar-ordinary-dots", useUnmergedTree = true).assertIsDisplayed()
        cell.performClick()
        assertTrue(rangeBounds == background.getUnclippedBoundsInRoot())
        assertTrue(laneBounds == indicator.getUnclippedBoundsInRoot())
        compose.onNodeWithContentDescription(
            CalendarUtils.getDateCellContentDescription(last, 1, true, false)).assertIsSelected()
    }

    @Test fun rangeSitsUnderItsMirroredDatesAndRemainsClickable() {
        val month = YearMonth.of(2027, 2)
        val first = month.atDay(1)
        val last = month.atDay(3)
        val range = WorkPeriod.DateOnly(first, last)
        val state = workPeriodState("rtl-id", WorkPeriodEligibility.ELIGIBLE, range, Clock.systemUTC())
        var opened: String? = null
        compose.setContent {
            ReminderAppTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MonthViewGrid(CalendarUtils.generateMonthGrid(month, first, DayOfWeek.MONDAY), first, emptyList(),
                        listOf(CalendarWorkPeriod("RTL range", range, state)), Locale.US, {}, {}, { opened = it })
                }
            }
        }
        val bar = compose.onNodeWithContentDescription("RTL range, Work Period", substring = true)
        val start = compose.onNodeWithContentDescription(
            CalendarUtils.getDateCellContentDescription(first, 1, true, true)).getUnclippedBoundsInRoot()
        val end = compose.onNodeWithContentDescription(
            CalendarUtils.getDateCellContentDescription(last, 1, false, false)).getUnclippedBoundsInRoot()
        val bounds = bar.getUnclippedBoundsInRoot()
        val startCenter = start.left + (start.right - start.left) / 2
        val endCenter = end.left + (end.right - end.left) / 2
        assertTrue(startCenter > endCenter)
        assertTrue(bounds.left < endCenter && bounds.right > startCenter)
        bar.performTouchInput { click() }
        compose.runOnIdle { org.junit.Assert.assertEquals("rtl-id", opened) }
    }
}
