package com.example.dnevniktrenirovok.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Ввод и разбор чисел. Пустая строка означает «не заполнено» и даёт null:
 * дневник не требует обязательных полей.
 */
object Numbers {

    fun parseDoubleOrNull(raw: String?): Double? {
        val text = raw?.trim()?.replace(',', '.') ?: return null
        if (text.isEmpty() || text == "." || text == "-" || text == "-.") return null
        return text.toDoubleOrNull()
    }

    fun parseIntOrNull(raw: String?): Int? {
        val text = raw?.trim() ?: return null
        if (text.isEmpty()) return null
        return text.toIntOrNull()
    }

    fun isNegative(raw: String?): Boolean = parseDoubleOrNull(raw)?.let { it < 0 } ?: false

    /** Оставляет цифры и не больше одного десятичного разделителя. */
    fun filterDecimal(input: String): String {
        val builder = StringBuilder()
        var separatorUsed = false
        for (ch in input) {
            when {
                ch.isDigit() -> builder.append(ch)
                (ch == '.' || ch == ',') && !separatorUsed && builder.isNotEmpty() -> {
                    builder.append(',')
                    separatorUsed = true
                }
            }
        }
        return builder.toString()
    }

    /** Оставляет только цифры. */
    fun filterInt(input: String): String = input.filter { it.isDigit() }

    /** Ввод времени: до четырёх цифр, разделитель ставится автоматически. */
    fun filterTime(input: String): String {
        val digits = input.filter { it.isDigit() }.take(4)
        return when {
            digits.length <= 2 -> digits
            else -> digits.substring(0, 2) + ":" + digits.substring(2)
        }
    }

    /** Корректное время суток вида 09:30. */
    fun isValidTimeOfDay(text: String?): Boolean {
        val value = text?.trim().orEmpty()
        if (value.length != 5 || value[2] != ':') return false
        val hours = value.substring(0, 2).toIntOrNull() ?: return false
        val minutes = value.substring(3).toIntOrNull() ?: return false
        return hours in 0..23 && minutes in 0..59
    }

    /** Число с запятой в качестве разделителя, без лишних нулей. */
    fun format(value: Double?, maxFraction: Int = 1): String? {
        if (value == null || value.isNaN() || value.isInfinite()) return null
        val decimals = maxFraction.coerceIn(0, 3)
        val rounded = BigDecimal.valueOf(value)
            .setScale(decimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return rounded.toPlainString().replace('.', ',')
    }

    fun format(value: Int?): String? = value?.toString()
}
