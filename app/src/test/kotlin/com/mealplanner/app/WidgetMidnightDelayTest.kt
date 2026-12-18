package com.mealplanner.app

import com.mealplanner.app.widget.WidgetUpdateScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class WidgetMidnightDelayTest {

    @Test
    fun `calculates delay until 00_05 next day`() {
        val lateEvening = LocalDateTime.of(2026, 11, 23, 23, 30)
        assertEquals(
            Duration.ofMinutes(35),
            WidgetUpdateScheduler.calculateDelayUntilNextMidnight(lateEvening)
        )

        val justAfterMidnight = LocalDateTime.of(2026, 11, 24, 0, 1)
        assertEquals(
            Duration.ofHours(24).plusMinutes(4),
            WidgetUpdateScheduler.calculateDelayUntilNextMidnight(justAfterMidnight)
        )
    }
}
