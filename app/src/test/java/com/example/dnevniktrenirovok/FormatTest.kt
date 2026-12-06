package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {

    @Test
    fun `отдых печатается в минутах`() {
        assertEquals("2 мин", Format.restMinutes(2.0))
        assertEquals("1,5 мин", Format.restMinutes(1.5))
        assertEquals("0,75 мин", Format.restMinutes(0.75))
        assertNull(Format.restMinutes(null))
    }

    @Test
    fun `время подхода печатается в минутах`() {
        assertEquals("1,5 мин", Format.minutesValue(1.5))
        assertEquals("30 мин", Format.minutesValue(30.0))
        assertEquals("0,75 мин", Format.minutesValue(0.75))
        assertNull(Format.minutesValue(null))
    }

    @Test
    fun `длительность тренировки тоже в минутах`() {
        assertEquals("75,5 мин", Format.minutesValue(75.5))
        assertEquals("90 мин", Format.minutesValue(90.0))
    }

    @Test
    fun `секунды остались только для служебных величин`() {
        assertEquals("90 с", Format.seconds(90))
        assertEquals("1:30", Format.duration(90))
        assertEquals("45 с", Format.duration(45))
    }

    @Test
    fun `дистанция переключается на километры`() {
        assertEquals("400 м", Format.distance(400.0))
        assertEquals("5 км", Format.distance(5000.0))
        assertEquals("1,25 км", Format.distance(1250.0))
    }

    @Test
    fun `счётчик строк таблицы склоняется по-русски`() {
        assertEquals("1 строка", Format.rows(1))
        assertEquals("3 строки", Format.rows(3))
        assertEquals("8 строк", Format.rows(8))
        assertEquals("11 строк", Format.rows(11))
        assertEquals("21 строка", Format.rows(21))
        assertEquals("112 строк", Format.rows(112))
    }
}
