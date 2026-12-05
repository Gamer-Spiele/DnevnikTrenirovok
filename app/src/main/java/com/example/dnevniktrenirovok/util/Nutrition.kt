package com.example.dnevniktrenirovok.util

/** Калорийность: введённые ккал главнее, иначе считаем из БЖУ (4/9/4 ккал на грамм). */
object Nutrition {

    const val KCAL_PER_GRAM_PROTEIN = 4.0
    const val KCAL_PER_GRAM_FAT = 9.0
    const val KCAL_PER_GRAM_CARBS = 4.0

    data class Entry(
        val kcal: Double? = null,
        val proteinG: Double? = null,
        val fatG: Double? = null,
        val carbsG: Double? = null,
    )

    data class Totals(
        val kcal: Double = 0.0,
        val proteinG: Double = 0.0,
        val fatG: Double = 0.0,
        val carbsG: Double = 0.0,
    ) {
        val isEmpty: Boolean
            get() = kcal == 0.0 && proteinG == 0.0 && fatG == 0.0 && carbsG == 0.0
    }

    fun kcalFromMacros(proteinG: Double?, fatG: Double?, carbsG: Double?): Double? {
        if (proteinG == null && fatG == null && carbsG == null) return null
        return (proteinG ?: 0.0) * KCAL_PER_GRAM_PROTEIN +
            (fatG ?: 0.0) * KCAL_PER_GRAM_FAT +
            (carbsG ?: 0.0) * KCAL_PER_GRAM_CARBS
    }

    /** Ккал записи: явное значение, иначе расчёт из БЖУ, иначе null (поле не заполнено). */
    fun effectiveKcal(
        kcal: Double?,
        proteinG: Double? = null,
        fatG: Double? = null,
        carbsG: Double? = null,
    ): Double? = kcal ?: kcalFromMacros(proteinG, fatG, carbsG)

    fun totals(entries: List<Entry>): Totals {
        var kcal = 0.0
        var protein = 0.0
        var fat = 0.0
        var carbs = 0.0
        for (entry in entries) {
            kcal += effectiveKcal(entry.kcal, entry.proteinG, entry.fatG, entry.carbsG) ?: 0.0
            protein += entry.proteinG ?: 0.0
            fat += entry.fatG ?: 0.0
            carbs += entry.carbsG ?: 0.0
        }
        return Totals(kcal = kcal, proteinG = protein, fatG = fat, carbsG = carbs)
    }
}
