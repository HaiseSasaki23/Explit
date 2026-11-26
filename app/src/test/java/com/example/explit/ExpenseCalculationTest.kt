package com.example.explit

import com.example.explit.domain.calculator.BalanceCalculator
import com.example.explit.domain.calculator.ExpenseSplitter
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.MemberSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseCalculationTest {

    @Test
    fun equalSplit_unevenCentavos_sumsExactlyAndPutsPayerLast() {
        // ₱100.00 (10,000 centavos) split among 3 users where user_a paid
        val result = ExpenseSplitter.splitEqual(
            totalAmountCentavos = 10_000L,
            participantIds = listOf("user_a", "user_b", "user_c"),
            paidBy = "user_a"
        )
        assertTrue(result.isSuccess)
        val shares = result.getOrThrow()

        // Remainder is 1 centavo -> assigned to user_b (alphabetically first non-payer)
        assertEquals(3_334L, shares["user_b"])
        assertEquals(3_333L, shares["user_c"])
        assertEquals(3_333L, shares["user_a"])
        assertEquals(10_000L, shares.values.sum())
    }

    @Test
    fun customSplit_rejectsMismatchAndAcceptsExactSum() {
        val invalid = ExpenseSplitter.splitCustom(
            totalAmountCentavos = 100_000L,
            assignedCentavos = mapOf("a" to 50_000L, "b" to 40_000L)
        )
        assertTrue(invalid.isFailure)

        val valid = ExpenseSplitter.splitCustom(
            totalAmountCentavos = 100_000L,
            assignedCentavos = mapOf("a" to 60_000L, "b" to 40_000L)
        )
        assertTrue(valid.isSuccess)
        assertEquals(100_000L, valid.getOrThrow().values.sum())
    }

    @Test
    fun percentageSplit_hamiltonRemainder_preservesTotalCentavos() {
        // ₱100.00 split 33.33% / 33.33% / 33.34%
        val result = ExpenseSplitter.splitByPercentage(
            totalAmountCentavos = 10_000L,
            basisPointsByUser = mapOf(
                "u1" to 3_333L,
                "u2" to 3_333L,
                "u3" to 3_334L
            )
        )
        assertTrue(result.isSuccess)
        val shares = result.getOrThrow()
        assertEquals(3_333L, shares["u1"])
        assertEquals(3_333L, shares["u2"])
        assertEquals(3_334L, shares["u3"])
        assertEquals(10_000L, shares.values.sum())
    }

    @Test
    fun balanceCalculator_derivesZeroSumNetBalances() {
        val group = Group(
            groupId = "g1",
            groupName = "Thesis Group",
            ownerId = "a",
            memberIds = listOf("a", "b", "c", "d", "e"),
            membersMap = listOf("a", "b", "c", "d", "e").associateWith { id ->
                MemberSummary(userId = id, fullName = "Member $id")
            }
        )

        // Matches Section 7 prompt example: ₱1,000 shared equally, A paid ₱500, B paid ₱300, C paid ₱200
        val expenses = listOf(
            Expense(
                expenseId = "e1",
                groupId = "g1",
                totalAmountCentavos = 50_000L,
                paidBy = "a",
                individualShares = listOf("a", "b", "c", "d", "e").associateWith { 10_000L }
            ),
            Expense(
                expenseId = "e2",
                groupId = "g1",
                totalAmountCentavos = 30_000L,
                paidBy = "b",
                individualShares = listOf("a", "b", "c", "d", "e").associateWith { 6_000L }
            ),
            Expense(
                expenseId = "e3",
                groupId = "g1",
                totalAmountCentavos = 20_000L,
                paidBy = "c",
                individualShares = listOf("a", "b", "c", "d", "e").associateWith { 4_000L }
            )
        )

        val balances = BalanceCalculator.calculateGroupBalances(group, expenses).associateBy { it.userId }

        assertEquals(30_000L, balances["a"]?.netBalanceCentavos)   // +₱300
        assertEquals(10_000L, balances["b"]?.netBalanceCentavos)   // +₱100
        assertEquals(0L, balances["c"]?.netBalanceCentavos)        // ₱0
        assertEquals(-20_000L, balances["d"]?.netBalanceCentavos)  // -₱200
        assertEquals(-20_000L, balances["e"]?.netBalanceCentavos)  // -₱200
        assertEquals(0L, balances.values.sumOf { it.netBalanceCentavos })
    }
}