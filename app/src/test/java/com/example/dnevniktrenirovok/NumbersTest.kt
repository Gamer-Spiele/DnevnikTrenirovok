package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Numbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumbersTest {

    @Test
    fun `пустая строка означает отсутствие значения`() {
        assertNull(Numbers.parseDoubleOrNull(null))
        assertNull(Numbers.parseDoubleOrNull(""))
        assertNull(Numbers.parseDoubleOrNull("   "))
        assertNull(Numbers.parseIntOrNull(""))
    }

    @Test
    fun `запятая и точка равнозначны`() {
        assertEquals(82.5, Numbers.parseDoubleOrNull("82,5") ?: 0.0, 0.0001)
        assertEquals(82.5, Numbers.parseDoubleOrNull("82.5") ?: 0.0, 0.0001)
        assertEquals(70, Numbers.parseIntOrNull("70"))
    }

    @Test
    fun `фильтр десятичного ввода оставляет одну запятую`() {
        assertEquals("82,5", Numbers.filterDecimal("82,5"))
        assertEquals("82,5", Numbers.filterDecimal("8a2.5"))
        assertEquals("82,5", Numbers.filterDecimal("82..5"))
        assertEquals("5", Numbers.filterDecimal(",5"))
        assertEquals("100", Numbers.filterInt("1a0.0"))
    }

    @Test
    fun `время вводится цифрами и получает двоеточие`() {
        assertEquals("9", Numbers.filterTime("9"))
        assertEquals("18:30", Numbers.filterTime("1830"))
        assertEquals("18:30", Numbers.filterTime("18:30"))
        assertTrue(Numbers.isValidTimeOfDay("09:05"))
        assertTrue(Numbers.isValidTimeOfDay("23:59"))
        assertFalse(Numbers.isValidTimeOfDay("24:00"))
        assertFalse(Numbers.isValidTimeOfDay("18:70"))
        assertFalse(Numbers.isValidTimeOfDay("1860"))
        assertFalse(Numbers.isValidTimeOfDay(""))
    }

    @Test
    fun `формат чисел без лишних нулей`() {
        assertEquals("82,5", Numbers.format(82.5, 1))
        assertEquals("80", Numbers.format(80.0, 1))
        assertEquals("1,25", Numbers.format(1.25, 2))
        assertEquals("0", Numbers.format(0.0, 1))
        assertEquals("-0,5", Numbers.format(-0.5, 1))
        assertNull(Numbers.format(null, 1))
    }
}
