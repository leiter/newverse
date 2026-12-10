package com.together.newverse.ui.kit

/**
 * Formats quantity for display based on whether it's weight-based or piece-based
 */
internal fun formatQuantity(quantity: Double, isWeightBased: Boolean): String {
    return if (isWeightBased) {
        if (quantity == 0.0) {
            "0"
        } else {
            // Format with 3 decimal places and trim trailing zeros
            val formatted = (quantity * 1000).toInt() / 1000.0
            val parts = formatted.toString().split('.')
            if (parts.size == 2) {
                val intPart = parts[0]
                val decPart = parts[1].take(3).trimEnd('0')
                if (decPart.isEmpty()) intPart else "$intPart,$decPart"
            } else {
                parts[0]
            }
        }
    } else {
        quantity.toInt().toString()
    }
}

/**
 * What an amount field holds after the person typed [typed] over [previous], or null
 * to refuse the edit. Keeps digits and one decimal mark; a lone "0" is replaced by
 * the first other digit typed, whichever side of it the caret was on; leading zeros
 * go, except before a decimal mark ("0,5").
 */
fun filterAmountInput(previous: String, typed: String): String? {
    var filtered = typed.filter { it.isDigit() || it == ',' || it == '.' }
    if (previous == "0" && filtered.length == 2) {
        val nonZeroDigit = filtered.firstOrNull { it.isDigit() && it != '0' }
        if (nonZeroDigit != null && filtered.count { it == '0' } == 1) {
            filtered = nonZeroDigit.toString()
        }
    }
    if (filtered.length > 1 && filtered.startsWith("0") && filtered.getOrNull(1)?.isDigit() == true) {
        filtered = filtered.dropWhile { it == '0' }.ifEmpty { "0" }
    }
    return if (filtered.count { it == ',' || it == '.' } <= 1) filtered else null
}

/** The amount an accepted field text stands for; an empty or bare mark is 0. */
fun parseAmount(text: String): Double = text.replace(",", ".").toDoubleOrNull() ?: 0.0
