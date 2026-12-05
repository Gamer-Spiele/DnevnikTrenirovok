package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Body
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyTest {

    @Test
    fun `ИМТ считается по росту и весу`() {
        assertEquals(24.69, Body.bmi(180.0, 80.0) ?: 0.0, 0.01)
        assertNull(Body.bmi(null, 80.0))
        assertNull(Body.bmi(180.0, null))
        assertNull(Body.bmi(0.0, 80.0))
    }

    @Test
    fun `категории ИМТ`() {
        assertEquals("недостаточный вес", Body.bmiLabel(18.0))
        assertEquals("норма", Body.bmiLabel(24.69))
        assertEquals("избыточный вес", Body.bmiLabel(27.0))
        assertEquals("ожирение", Body.bmiLabel(31.25))
        assertNull(Body.bmiLabel(null))
    }

    @Test
    fun `разница к предыдущему замеру`() {
        assertEquals(1.5, Body.delta(82.5, 81.0) ?: 0.0, 0.001)
        assertNull(Body.delta(82.5, null))
        assertNull(Body.delta(null, 81.0))
    }

    @Test
    fun `знаковая запись разницы`() {
        assertEquals("+1,5 см", Body.signedDelta(1.5))
        assertEquals("-0,5 см", Body.signedDelta(-0.5))
        assertEquals("0 см", Body.signedDelta(0.0))
        assertEquals("-1,2 кг", Body.signedDelta(-1.2, "кг"))
        assertNull(Body.signedDelta(null))
    }

    @Test
    fun `список обхватов содержит все замеряемые точки`() {
        assertEquals(12, Body.girthLabels.size)
        assertEquals("Шея", Body.girthLabels.first().second)
        assertEquals("Щиколотка", Body.girthLabels.last().second)
    }
}
