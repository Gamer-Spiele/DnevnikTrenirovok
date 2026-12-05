package com.example.dnevniktrenirovok.util

/** Антропометрия: ИМТ и сравнение замеров. */
object Body {

    fun bmi(heightCm: Double?, weightKg: Double?): Double? {
        if (heightCm == null || weightKg == null) return null
        if (heightCm <= 0.0 || weightKg <= 0.0) return null
        val meters = heightCm / 100.0
        return weightKg / (meters * meters)
    }

    fun bmiLabel(bmi: Double?): String? {
        if (bmi == null) return null
        return when {
            bmi < 18.5 -> "недостаточный вес"
            bmi < 25.0 -> "норма"
            bmi < 30.0 -> "избыточный вес"
            else -> "ожирение"
        }
    }

    /** Разница к предыдущему замеру; null, если одного из значений нет. */
    fun delta(current: Double?, previous: Double?): Double? {
        if (current == null || previous == null) return null
        return current - previous
    }

    /** Знаковая запись разницы: «+1,5», «-0,7», «0». */
    fun signedDelta(delta: Double?, unit: String = "см", maxFraction: Int = 1): String? {
        if (delta == null) return null
        val formatted = Numbers.format(delta, maxFraction) ?: return null
        if (delta == 0.0) return "0 $unit"
        val sign = if (delta > 0) "+" else ""
        return "$sign$formatted $unit"
    }

    /** Названия обхватов в порядке отображения: ключ поля и подпись. */
    val girthLabels: List<Pair<String, String>> = listOf(
        "neckCm" to "Шея",
        "chestCm" to "Грудь",
        "waistCm" to "Талия",
        "abdomenCm" to "Живот",
        "hipsCm" to "Бёдра (таз)",
        "bicepsRelaxedCm" to "Плечо расслабленное",
        "bicepsFlexedCm" to "Плечо напряжённое",
        "forearmCm" to "Предплечье",
        "wristCm" to "Запястье",
        "thighCm" to "Бедро",
        "calfCm" to "Голень",
        "ankleCm" to "Щиколотка",
    )
}
