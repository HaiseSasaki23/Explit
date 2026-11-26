package com.example.explit

import com.example.explit.domain.calculator.BalanceCalculator
import com.example.explit.domain.calculator.DebtSimplifier
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.MemberSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementCalculationTest {

    @Test
    fun debtSimplifier_minimizesTransfersAndClearsAllBalances() {
        val group = Group(
            groupId = "g1",
            groupName = "Capstone",
            ownerId = "a",
            memberIds = listOf("a", "b", "c", "d", "e"),
            membersMap = listOf("a", "b", "c", "d", "e").associateWith { id ->
                MemberSummary(userId = id, fullName = "Member ${id.uppercase()}")
            }
        )

        // Net balances: A = +₱300, B = +₱100, C = ₱0, D = -₱200, E = -₱200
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

        val initialBalances = BalanceCalculator.calculateGroupBalances(group, expenses)
        val suggestions = DebtSimplifier.simplifyDebts(initialBalances)

        // Should simplify into 3 transfers totaling ₱400.00 (40,000 centavos)
        assertEquals(3, suggestions.size)
        assertEquals(40_000L, suggestions.sumOf { it.amountCentavos })

        // Verify applying all suggested settlements brings every member to ₱0.00
        val simulatedConfirmed = suggestions.map {
            BalanceCalculator.ConfirmedSettlementRecord(
                payerId = it.payerId,
                receiverId = it.receiverId,
                amountCentavos = it.amountCentavos
            )
        }
        val postSettlementBalances = BalanceCalculator.calculateGroupBalances(
            group = group,
            expenses = expenses,
            confirmedSettlements = simulatedConfirmed
        )
        assertTrue(postSettlementBalances.all { it.netBalanceCentavos == 0L })
    }
}