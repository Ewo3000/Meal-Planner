package com.mealplanner.app

import com.mealplanner.app.ui.navigation.buildPersonalGreeting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PersonalGreetingTest {

    @Test
    fun `extracts first word from displayName`() {
        val now = LocalDateTime.of(2026, 5, 10, 8, 30)
        val greeting = buildPersonalGreeting(
            displayName = "  Max Mustermann  ",
            email = "max@example.com",
            now = now
        )
        assertTrue(greeting.contains("Max"))
        assertFalse(greeting.contains("Mustermann"))
    }

    @Test
    fun `falls back to capitalized email prefix when displayName is blank`() {
        val now = LocalDateTime.of(2026, 5, 10, 8, 30)
        val greeting = buildPersonalGreeting(
            displayName = "   ",
            email = "anna.schmidt@example.com",
            now = now
        )
        assertTrue(greeting.contains("Anna.schmidt"))
    }

    @Test
    fun `returns nameless greeting without trailing comma when both are null or blank`() {
        val now = LocalDateTime.of(2026, 5, 10, 8, 30)
        val greeting = buildPersonalGreeting(
            displayName = null,
            email = "",
            now = now
        )
        assertFalse(greeting.contains(","))
        assertTrue(greeting in listOf("Guten Morgen", "Startklar für den Tag?", "Kaffee & Wochenplan?"))
    }

    @Test
    fun `selects expected time window variants across boundaries`() {
        val name = "Tim"
        val morningStart = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 5, 0))
        val morningEnd = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 10, 59))
        val lunchStart = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 11, 0))
        val afternoonStart = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 14, 30))
        val eveningStart = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 17, 30))
        val nightStart = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 22, 0))
        val nightEnd = buildPersonalGreeting(name, null, LocalDateTime.of(2026, 5, 10, 4, 59))

        assertTrue(morningStart in listOf("Guten Morgen, Tim", "Startklar für den Tag, Tim?", "Kaffee & Wochenplan, Tim?"))
        assertEquals(morningStart, morningEnd)
        assertTrue(lunchStart in listOf("Was kochen wir heute zu Mittag, Tim?", "Mahlzeit, Tim!", "Schon Hunger, Tim?"))
        assertTrue(afternoonStart in listOf("Hallo Tim, was gibt’s heute Abend?", "Schönen Nachmittag, Tim", "Bereit fürs Abendessen, Tim?"))
        assertTrue(eveningStart in listOf("Guten Abend, Tim", "Ab an den Herd, Tim?", "Lass es dir schmecken, Tim"))
        assertTrue(nightStart in listOf("Noch wach, Tim?", "Später Snack-Check, Tim?", "Planen für morgen, Tim?"))
        assertTrue(nightEnd in listOf("Noch wach, Tim?", "Später Snack-Check, Tim?", "Planen für morgen, Tim?"))
    }

    @Test
    fun `is deterministic for same LocalDateTime`() {
        val now = LocalDateTime.of(2026, 6, 15, 12, 15)
        val first = buildPersonalGreeting("Lea", null, now)
        val second = buildPersonalGreeting("Lea", null, now)
        assertEquals(first, second)
    }
}
