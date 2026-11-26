package com.example.explit.domain.calculator

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

typealias ShareMap = Map<String, Long>

object ExpenseSplitter {

    const val TOTAL_BASIS_POINTS = 10_000L

    /**
     * Divides [totalAmountCentavos] equally among [participantIds].
     * Any remainder centavos (0..N-1) are distributed 1 centavo each to participants
     * sorted alphabetically by userId, with [paidBy] placed last so the payer never
     * overcharges peers unfairly.
     */
    fun splitEqual(
        totalAmountCentavos: Long,
        participantIds: List<String>,
        paidBy: String
    ): Result<ShareMap> {
        if (totalAmountCentavos <= 0L) {
            return Result.failure(IllegalArgumentException("Expense amount must be greater than ₱0.00."))
        }
        val distinctParticipants = participantIds.distinct()
        if (distinctParticipants.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one participant."))
        }

        val count = distinctParticipants.size.toLong()
        val baseShare = totalAmountCentavos / count
        val remainder = (totalAmountCentavos % count).toInt()

        // Sort alphabetically, placing paidBy last to receive extra centavo remainders
        val ordered = distinctParticipants.sortedWith(
            compareBy<String> { it == paidBy }.thenBy { it }
        )

        val shares = LinkedHashMap<String, Long>(ordered.size)
        ordered.forEachIndexed { index, userId ->
            shares[userId] = if (index < remainder) baseShare + 1L else baseShare
        }
        return Result.success(shares)
    }

    /**
     * Validates and returns exact custom centavo shares assigned per participant.
     */
    fun splitCustom(
        totalAmountCentavos: Long,
        assignedCentavos: ShareMap
    ): Result<ShareMap> {
        if (totalAmountCentavos <= 0L) {
            return Result.failure(IllegalArgumentException("Expense amount must be greater than ₱0.00."))
        }
        if (assignedCentavos.isEmpty()) {
            return Result.failure(IllegalArgumentException("Assign shares to at least one participant."))
        }
        if (assignedCentavos.values.any { it < 0L }) {
            return Result.failure(IllegalArgumentException("Assigned amounts cannot be negative."))
        }

        val sum = assignedCentavos.values.sum()
        if (sum != totalAmountCentavos) {
            return Result.failure(
                IllegalArgumentException("Assigned amounts must sum exactly to the total expense.")
            )
        }

        val activeShares = assignedCentavos.filterValues { it > 0L }
        if (activeShares.isEmpty()) {
            return Result.failure(IllegalArgumentException("At least one participant must have a share greater than ₱0.00."))
        }

        return Result.success(activeShares)
    }

    /**
     * Splits [totalAmountCentavos] using basis points (100.00% = 10,000 bps).
     * Uses Hamilton's largest-remainder method so individual centavo shares always sum
     * to [totalAmountCentavos].
     */
    fun splitByPercentage(
        totalAmountCentavos: Long,
        basisPointsByUser: ShareMap
    ): Result<ShareMap> {
        if (totalAmountCentavos <= 0L) {
            return Result.failure(IllegalArgumentException("Expense amount must be greater than ₱0.00."))
        }
        if (basisPointsByUser.isEmpty()) {
            return Result.failure(IllegalArgumentException("Assign percentages to at least one participant."))
        }
        if (basisPointsByUser.values.any { it < 0L }) {
            return Result.failure(IllegalArgumentException("Percentages cannot be negative."))
        }

        val totalBps = basisPointsByUser.values.sum()
        if (totalBps != TOTAL_BASIS_POINTS) {
            return Result.failure(
                IllegalArgumentException("Percentages must total 100%.")
            )
        }

        data class RemainderEntry(
            val userId: String,
            val floorShare: Long,
            val remainder: Long
        )

        val entries = basisPointsByUser
            .filterValues { it > 0L }
            .map { (userId, bps) ->
                val exactProduct = totalAmountCentavos * bps
                RemainderEntry(
                    userId = userId,
                    floorShare = exactProduct / TOTAL_BASIS_POINTS,
                    remainder = exactProduct % TOTAL_BASIS_POINTS
                )
            }

        val floorSum = entries.sumOf { it.floorShare }
        val shortfall = (totalAmountCentavos - floorSum).toInt()

        val sortedByRemainder = entries.sortedWith(
            compareByDescending<RemainderEntry> { it.remainder }
                .thenBy { it.userId }
        )

        val finalShares = LinkedHashMap<String, Long>(sortedByRemainder.size)
        sortedByRemainder.forEachIndexed { index, entry ->
            finalShares[entry.userId] = if (index < shortfall) {
                entry.floorShare + 1L
            } else {
                entry.floorShare
            }
        }

        return Result.success(finalShares)
    }

    /**
     * Parses a user-entered percentage string (e.g., "33.33" or "40") into basis points (3333L or 4000L).
     */
    fun parsePercentageToBasisPoints(input: String): Long? {
        val cleaned = input.trim().removeSuffix("%").trim()
        if (cleaned.isEmpty()) return null
        return try {
            val decimal = BigDecimal(cleaned)
            if (decimal < BigDecimal.ZERO || decimal > BigDecimal(100)) return null
            if (decimal.scale() > 2) return null
            decimal
                .setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact()
        } catch (e: Exception) {
            null
        }
    }

    fun formatBasisPoints(bps: Long): String {
        val whole = bps / 100L
        val hundredths = bps % 100L
        return if (hundredths == 0L) {
            "$whole%"
        } else {
            String.format(Locale.US, "%d.%02d%%", whole, hundredths)
        }
    }
}