package com.hoangnm27.englishdaily.ui

import kotlin.math.abs
import kotlin.math.roundToLong

/** The decimal separator of the phone's locale ("," in Vietnamese, "." in English). */
expect fun decimalSeparator(): Char

/**
 * [x] with exactly [digits] decimals, rounded half away from zero, with [sep] as the separator. Replaces
 * String.format("%.Nf"), which common code does not have; the default separator follows the phone's locale as
 * String.format did.
 */
fun fmtDecimal(x: Double, digits: Int, sep: Char = decimalSeparator()): String {
    var scale = 1L
    repeat(digits) { scale *= 10 }
    val n = (abs(x) * scale).roundToLong()
    val whole = n / scale
    val frac = (n % scale).toString().padStart(digits, '0')
    val sign = if (x < 0) "-" else "" // String.format keeps the sign of a value that rounds to zero: "-0.0"
    return if (digits == 0) "$sign$whole" else "$sign$whole$sep$frac"
}

fun fmtDecimal(x: Float, digits: Int, sep: Char = decimalSeparator()): String = fmtDecimal(x.toDouble(), digits, sep)

/** Two-digit number, as "%02d" did. */
fun twoDigits(n: Int): String = n.toString().padStart(2, '0')
