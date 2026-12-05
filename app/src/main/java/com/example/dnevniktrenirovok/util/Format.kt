package com.example.dnevniktrenirovok.util

/** Человекочитаемые значения: длительность, дистанция, вес. */
object Format {

    /** 45 -> «45 с», 90 -> «1:30», 3725 -> «1:02:05». */
    fun duration(totalSeconds: Int?): String? {
        if (totalSeconds == null || totalSeconds < 0) return null
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else if (minutes > 0) {
            "$minutes:${seconds.toString().padStart(2, '0')}"
        } else {
            "$seconds с"
        }
    }

    /** Время подхода в секундах как есть: «90 с». */
    fun seconds(value: Int?): String? = value?.let { "$it с" }

    fun minutes(value: Int?): String? = value?.let { "$it мин" }

    /** Длительность в минутах, дробная часть не теряется: «1,5 мин», «60 мин». */
    fun minutesValue(minutes: Double?): String? =
        minutes?.let { Numbers.format(it, 2) }?.let { "$it мин" }

    /** Отдых в минутах: «1,5 мин», «2 мин». */
    fun restMinutes(minutes: Double?): String? = minutesValue(minutes)

    /** 400 -> «400 м», 1250 -> «1,25 км». */
    fun distance(meters: Double?): String? {
        if (meters == null || meters < 0) return null
        return if (meters >= 1000) {
            Numbers.format(meters / 1000.0, 2)?.let { "$it км" }
        } else {
            Numbers.format(meters, 0)?.let { "$it м" }
        }
    }

    fun weight(kg: Double?): String? = kg?.let { Numbers.format(it, 2) }?.let { "$it кг" }

    fun reps(value: Int?): String? = value?.let { "$it повт." }

    fun sets(count: Int): String {
        val mod10 = count % 10
        val mod100 = count % 100
        val word = when {
            mod10 == 1 && mod100 != 11 -> "подход"
            mod10 in 2..4 && mod100 !in 12..14 -> "подхода"
            else -> "подходов"
        }
        return "$count $word"
    }

    fun exercises(count: Int): String {
        val mod10 = count % 10
        val mod100 = count % 100
        val word = when {
            mod10 == 1 && mod100 != 11 -> "упражнение"
            mod10 in 2..4 && mod100 !in 12..14 -> "упражнения"
            else -> "упражнений"
        }
        return "$count $word"
    }

    fun kcal(value: Double?): String? = value?.let { Numbers.format(it, 0) }?.let { "$it ккал" }

    fun grams(value: Double?): String? = value?.let { Numbers.format(it, 0) }?.let { "$it г" }

    fun centimeters(value: Double?): String? = value?.let { Numbers.format(it, 1) }?.let { "$it см" }

    fun valueWithUnit(value: Double?, unit: String, maxFraction: Int = 1): String? =
        value?.let { Numbers.format(it, maxFraction) }?.let { "$it $unit" }
}
