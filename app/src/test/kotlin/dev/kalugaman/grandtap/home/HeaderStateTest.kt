package dev.kalugaman.grandtap.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class HeaderStateTest {
    private val russian = Locale.forLanguageTag("ru")
    private val thursday = LocalDateTime.of(2026, 12, 24, 15, 10)
    private val morning = LocalDateTime.of(2026, 12, 21, 9, 5)
    private val battery = Battery(percent = 80, charging = false)

    @Test
    fun `shows the time as the phone is set to show it`() {
        assertEquals("15:10", headerState(thursday, battery, russian, is24Hour = true).time)
        assertEquals("09:05", headerState(morning, battery, russian, is24Hour = true).time)
        assertEquals("3:10", headerState(thursday, battery, Locale.US, is24Hour = false).time)
        assertEquals("9:05", headerState(morning, battery, Locale.US, is24Hour = false).time)
    }

    @Test
    fun `shows the full weekday with a capital letter in the language of the phone`() {
        assertEquals("Четверг", headerState(thursday, battery, russian, is24Hour = true).weekday)
        assertEquals("Monday", headerState(morning, battery, Locale.US, is24Hour = true).weekday)
    }

    @Test
    fun `asks for the charger at 20 percent and below`() {
        assertEquals(false, needsCharging(Battery(percent = 21, charging = false)))
        assertEquals(true, needsCharging(Battery(percent = 20, charging = false)))
        assertEquals(true, needsCharging(Battery(percent = 1, charging = false)))
    }

    @Test
    fun `stops asking once the charger is connected`() {
        assertEquals(false, needsCharging(Battery(percent = 5, charging = true)))
    }

    @Test
    fun `asks for nothing while the battery is unknown`() {
        assertEquals(false, needsCharging(null))
    }

    @Test
    fun `reads the battery on whatever scale the phone reports`() {
        assertEquals(Battery(percent = 80, charging = false), batteryOf(level = 80, scale = 100, plugged = 0))
        assertEquals(Battery(percent = 25, charging = true), batteryOf(level = 50, scale = 200, plugged = 2))
    }

    @Test
    fun `treats a battery report without numbers as unknown`() {
        assertNull(batteryOf(level = -1, scale = 100, plugged = 0))
        assertNull(batteryOf(level = 50, scale = 0, plugged = 0))
    }

    @Test
    fun `keeps as many first words of a long name as can be written large`() {
        val names =
            mapOf(
                "Аня" to "Аня",
                "Доктор Иванова" to "Доктор Иванова",
                "Александра Константинова" to "Александра",
                "Анна Сергеевна Константинова" to "Анна Сергеевна",
                "Константинопольская Анна" to "Константинопольская",
                "Константинопольская" to "Константинопольская",
                "+1 555 010 0123" to "+1 555 010 0123",
            )

        assertEquals(names, names.mapValues { shortName(it.key) })
    }

    @Test
    fun `tells the time of a call so that morning and evening differ`() {
        val evening = LocalDateTime.of(2026, 12, 25, 14, 5)
        val night = LocalDateTime.of(2026, 12, 25, 0, 7)

        assertEquals(listOf("14:05", "00:07"), listOf(evening, night).map { timeOfCall(it, Locale.ENGLISH, is24Hour = true) })
        assertEquals(listOf("2:05 PM", "12:07 AM"), listOf(evening, night).map { timeOfCall(it, Locale.ENGLISH, is24Hour = false) })
    }

    private fun needsCharging(battery: Battery?) = headerState(thursday, battery, russian, is24Hour = true).needsCharging
}
