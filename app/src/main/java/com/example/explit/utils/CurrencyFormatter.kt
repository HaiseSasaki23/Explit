package com.example.explit.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {

    private val phpLocale: Locale = Locale.Builder().setLanguage("en").setRegion("PH").build()

    /**
     * Formats integer centavos into Philippine Peso display format (e.g., 125050L -> "₱1,250.50").
     */
    fun formatCentavos(centavos: Long, showPlusSign: Boolean = false): String {
        val isNegative = centavos < 0
        val absoluteCentavos = abs(centavos)
        val pesos = absoluteCentavos / 100
        val remainingCentavos = absoluteCentavos % 100

        val numberFormatter = NumberFormat.getNumberInstance(phpLocale)
        val formattedPesos = numberFormatter.format(pesos)
        val formattedCentavos = String.format(phpLocale, "%02d", remainingCentavos)

        val prefix = when {
            isNegative -> "-₱"
            showPlusSign && centavos > 0 -> "+₱"
            else -> "₱"
        }
        return "$prefix$formattedPesos.$formattedCentavos"
    }

    /**
     * Safely parses a user-entered decimal string (e.g., "250.75") into integer centavos (25075L).
     * Returns null if the input is blank, non-numeric, negative, or has more than 2 decimal places.
     */
    fun parseToCentavos(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val decimal = BigDecimal(cleaned)
            if (decimal < BigDecimal.ZERO) return null
            // Reject inputs with fractional centavos (e.g., "10.123")
            if (decimal.scale() > 2) return null
            decimal
                .setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact()
        } catch (e: Exception) {
            null
        }
    }
}