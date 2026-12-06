package com.example.dnevniktrenirovok.util

import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.MealTypes
import com.example.dnevniktrenirovok.data.Measurement

/**
 * Готовые таблицы дополнительных секций отчёта. Вынесены из репозитория,
 * чтобы состав колонок и форматирование проверялись без базы данных.
 *
 * Секция возвращается даже без записей: пустая таблица с пояснением «нет записей»
 * честнее, чем молча пропавший блок.
 */
object ReportTables {

    fun nutrition(meals: List<Meal>): ExportTable {
        val rows = meals
            .sortedWith(compareBy({ it.date }, { it.time ?: "" }))
            .map { meal ->
                listOf(
                    meal.date,
                    meal.time.orEmpty(),
                    MealTypes.label(meal.mealType).orEmpty(),
                    meal.name.orEmpty(),
                    Numbers.format(meal.grams, 0).orEmpty(),
                    Numbers.format(
                        Nutrition.effectiveKcal(meal.kcal, meal.proteinG, meal.fatG, meal.carbsG),
                        0,
                    ).orEmpty(),
                    Numbers.format(meal.proteinG, 0).orEmpty(),
                    Numbers.format(meal.fatG, 0).orEmpty(),
                    Numbers.format(meal.carbsG, 0).orEmpty(),
                )
            }
        return ExportTable(title = "Питание", headers = Export.nutritionHeaders, rows = rows)
    }

    fun measurements(items: List<Measurement>): ExportTable {
        val rows = items
            .sortedBy { it.date }
            .map { measurement ->
                listOf(
                    measurement.date,
                    Numbers.format(measurement.heightCm, 1).orEmpty(),
                    Numbers.format(measurement.weightKg, 1).orEmpty(),
                    Numbers.format(measurement.neckCm, 1).orEmpty(),
                    Numbers.format(measurement.chestCm, 1).orEmpty(),
                    Numbers.format(measurement.waistCm, 1).orEmpty(),
                    Numbers.format(measurement.abdomenCm, 1).orEmpty(),
                    Numbers.format(measurement.hipsCm, 1).orEmpty(),
                    Numbers.format(measurement.bicepsRelaxedCm, 1).orEmpty(),
                    Numbers.format(measurement.bicepsFlexedCm, 1).orEmpty(),
                    Numbers.format(measurement.forearmCm, 1).orEmpty(),
                    Numbers.format(measurement.wristCm, 1).orEmpty(),
                    Numbers.format(measurement.thighCm, 1).orEmpty(),
                    Numbers.format(measurement.calfCm, 1).orEmpty(),
                    Numbers.format(measurement.ankleCm, 1).orEmpty(),
                    measurement.note.orEmpty(),
                )
            }
        return ExportTable(title = "Замеры", headers = Export.measurementHeaders, rows = rows)
    }

    /**
     * Итоги питания по дням: одна строка на дату. Отдельная секция честнее вставки
     * «Итого» внутрь таблицы приёмов пищи: у строки итогов нет ни продукта, ни БЖУ по позиции.
     */
    fun nutritionTotals(meals: List<Meal>): ExportTable {
        val rows = meals.groupBy { it.date }
            .toSortedMap()
            .map { (date, dayMeals) ->
                val totals = Nutrition.totals(
                    dayMeals.map {
                        Nutrition.Entry(
                            kcal = it.kcal,
                            proteinG = it.proteinG,
                            fatG = it.fatG,
                            carbsG = it.carbsG,
                        )
                    },
                )
                listOf(
                    date,
                    Numbers.format(totals.kcal, 0).orEmpty(),
                    Numbers.format(totals.proteinG, 0).orEmpty(),
                    Numbers.format(totals.fatG, 0).orEmpty(),
                    Numbers.format(totals.carbsG, 0).orEmpty(),
                )
            }
        return ExportTable(title = "Итоги питания", headers = Export.totalsHeaders, rows = rows)
    }
}
