package com.example.metaforge.core.util

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

/** 0.5768 → "57.7%" */
fun Float.asPercent(digits: Int = 1): String = "${(this * 100).toFixed(digits)}%"

/** A change in win rate in points: 0.061 → "+6.1", -0.043 → "−4.3" */
fun Float.asPoints(): String = (if (this < 0) "−" else "+") + abs(this * 100).toFixed(1)

/** KMP-safe number formatting ("%.1f" exists on the JVM only). */
fun Float.toFixed(digits: Int): String {
    var factor = 1L
    repeat(digits) { factor *= 10 }
    val scaled = round(abs(this).toDouble() * factor).toLong()
    val sign = if (this < 0 && scaled != 0L) "-" else ""
    return if (digits <= 0) "$sign$scaled"
    else "$sign${scaled / factor}.${(scaled % factor).toString().padStart(digits, '0')}"
}

/** 1 → "1st", 12 → "12th", 23 → "23rd" */
fun ordinal(number: Int): String = number.toString() + when {
    number % 100 in 11..13 -> "th"
    number % 10 == 1 -> "st"
    number % 10 == 2 -> "nd"
    number % 10 == 3 -> "rd"
    else -> "th"
}

/**
 * Round values for the lines of a chart that shows everything from [low] to [high], three gaps or
 * a little more apart. Rates that hardly move get a wider frame, so that a tremor is not drawn as a cliff.
 */
fun roundSteps(low: Float, high: Float): List<Float> {
    val span = maxOf((high - low).toDouble(), high * 0.02, 1e-4)
    val raw = span / 3
    val power = 10.0.pow(floor(log10(raw)))
    val step = listOf(1, 2, 5, 10).first { it * power >= raw * 0.999 } * power
    val from = floor(low / step + 1e-4).toLong()
    val to = maxOf(ceil(high / step - 1e-4).toLong(), from + 2)
    return (from..to).map { (it * step).toFloat() }
}

/** How many digits percentages need so that [steps] differ from each other. */
fun digitsFor(steps: List<Float>): Int {
    val step = (steps[1] - steps[0]) * 100.0
    return if (step >= 0.999) 0 else ceil(-log10(step) - 1e-3).toInt()
}
