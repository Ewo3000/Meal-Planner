package com.mealplanner.app

import com.mealplanner.app.reminder.WeeklyPlanningReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class WeeklyPlanningReminderSchedulerTest {

    @Test
    fun `schedules same Saturday when before target time`() {
        val saturdayMorning = LocalDateTime.of(2026, 12, 19, 8, 30) // Saturday 08:30
        val delay = WeeklyPlanningReminderScheduler.calculateDelayUntilNextSaturday(
            hour = 9,
            minute = 30,
            now = saturdayMorning
        )
        assertEquals(Duration.ofHours(1), delay)
    }

    @Test
    fun `schedules next week Saturday when at or after target time`() {
        val saturdayAtTarget = LocalDateTime.of(2026, 12, 19, 9, 30) // Saturday 09:30
        val delay = WeeklyPlanningReminderScheduler.calculateDelayUntilNextSaturday(
            hour = 9,
            minute = 30,
            now = saturdayAtTarget
        )
        assertEquals(Duration.ofDays(7), delay)
    }

    @Test
    fun `schedules upcoming Saturday from weekday`() {
        val wednesday = LocalDateTime.of(2026, 12, 16, 9, 30) // Wednesday 09:30
        val delay = WeeklyPlanningReminderScheduler.calculateDelayUntilNextSaturday(
            hour = 9,
            minute = 30,
            now = wednesday
        )
        assertEquals(Duration.ofDays(3), delay)
    }
}
