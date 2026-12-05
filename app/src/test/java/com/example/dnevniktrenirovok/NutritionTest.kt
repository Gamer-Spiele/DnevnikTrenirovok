package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Nutrition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionTest {

    @Test
    fun `калории считаются из БЖУ`() {
        assertEquals(165.0, Nutrition.kcalFromMacros(10.0, 5.0, 20.0) ?: 0.0, 0.001)
        assertEquals(36.0, Nutrition.kcalFromMacros(null, 4.0, null) ?: 0.0, 0.001)
        assertNull(Nutrition.kcalFromMacros(null, null, null))
    }

    @Test
    fun `введённые калории главнее расчёта`() {
        assertEquals(200.0, Nutrition.effectiveKcal(200.0, 10.0, 5.0, 20.0) ?: 0.0, 0.001)
        assertEquals(165.0, Nutrition.effectiveKcal(null, 10.0, 5.0, 20.0) ?: 0.0, 0.001)
        assertNull(Nutrition.effectiveKcal(null, null, null, null))
    }

    @Test
    fun `итоги суммируют БЖУ и калории`() {
        val totals = Nutrition.totals(
            listOf(
                Nutrition.Entry(kcal = 300.0, proteinG = 20.0, fatG = 10.0, carbsG = 30.0),
                Nutrition.Entry(kcal = null, proteinG = 10.0, fatG = 5.0, carbsG = 20.0),
                Nutrition.Entry(),
            ),
        )
        assertEquals(465.0, totals.kcal, 0.001)
        assertEquals(30.0, totals.proteinG, 0.001)
        assertEquals(15.0, totals.fatG, 0.001)
        assertEquals(50.0, totals.carbsG, 0.001)
    }

    @Test
    fun `пустые записи не дают калорий`() {
        val totals = Nutrition.totals(listOf(Nutrition.Entry(), Nutrition.Entry()))
        assertTrue(totals.isEmpty)
    }
}
