package com.example.dnevniktrenirovok.ui

import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.util.Numbers

/**
 * Поля антропометрии: ключ совпадает с именем колонки, подпись короткая,
 * чтобы помещаться в половину экрана.
 */
object MeasurementFields {

    const val HEIGHT = "heightCm"
    const val WEIGHT = "weightKg"

    val girths: List<Pair<String, String>> = listOf(
        "neckCm" to "Шея",
        "chestCm" to "Грудь",
        "waistCm" to "Талия",
        "abdomenCm" to "Живот",
        "hipsCm" to "Таз",
        "bicepsRelaxedCm" to "Плечо расслабл.",
        "bicepsFlexedCm" to "Плечо напряж.",
        "forearmCm" to "Предплечье",
        "wristCm" to "Запястье",
        "thighCm" to "Бедро",
        "calfCm" to "Голень",
        "ankleCm" to "Щиколотка",
    )

    fun toMap(measurement: Measurement?): Map<String, String> {
        if (measurement == null) return emptyMap()
        val values = LinkedHashMap<String, String>()
        values[HEIGHT] = Numbers.format(measurement.heightCm, 1).orEmpty()
        values[WEIGHT] = Numbers.format(measurement.weightKg, 1).orEmpty()
        values["neckCm"] = Numbers.format(measurement.neckCm, 1).orEmpty()
        values["chestCm"] = Numbers.format(measurement.chestCm, 1).orEmpty()
        values["waistCm"] = Numbers.format(measurement.waistCm, 1).orEmpty()
        values["abdomenCm"] = Numbers.format(measurement.abdomenCm, 1).orEmpty()
        values["hipsCm"] = Numbers.format(measurement.hipsCm, 1).orEmpty()
        values["bicepsRelaxedCm"] = Numbers.format(measurement.bicepsRelaxedCm, 1).orEmpty()
        values["bicepsFlexedCm"] = Numbers.format(measurement.bicepsFlexedCm, 1).orEmpty()
        values["forearmCm"] = Numbers.format(measurement.forearmCm, 1).orEmpty()
        values["wristCm"] = Numbers.format(measurement.wristCm, 1).orEmpty()
        values["thighCm"] = Numbers.format(measurement.thighCm, 1).orEmpty()
        values["calfCm"] = Numbers.format(measurement.calfCm, 1).orEmpty()
        values["ankleCm"] = Numbers.format(measurement.ankleCm, 1).orEmpty()
        return values
    }

    fun fromMap(
        values: Map<String, String>,
        id: Long,
        athleteId: Long,
        date: String,
        note: String?,
    ): Measurement = Measurement(
        id = id,
        athleteId = athleteId,
        date = date,
        heightCm = number(values, HEIGHT),
        weightKg = number(values, WEIGHT),
        neckCm = number(values, "neckCm"),
        chestCm = number(values, "chestCm"),
        waistCm = number(values, "waistCm"),
        abdomenCm = number(values, "abdomenCm"),
        hipsCm = number(values, "hipsCm"),
        bicepsRelaxedCm = number(values, "bicepsRelaxedCm"),
        bicepsFlexedCm = number(values, "bicepsFlexedCm"),
        forearmCm = number(values, "forearmCm"),
        wristCm = number(values, "wristCm"),
        thighCm = number(values, "thighCm"),
        calfCm = number(values, "calfCm"),
        ankleCm = number(values, "ankleCm"),
        note = note?.trim()?.takeIf { it.isNotEmpty() },
    )

    private fun number(values: Map<String, String>, key: String): Double? =
        Numbers.parseDoubleOrNull(values[key])
}
