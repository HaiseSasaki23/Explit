package com.example.explit.domain.calculator

import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.MemberBalance

object BalanceCalculator {

    /**
     * Lightweight record of a confirmed settlement used to offset net balances.
     */
    data class ConfirmedSettlementRecord(
        val payerId: String,
        val receiverId: String,
        val amountCentavos: Long
    )

    /**
     * Computes every member's financial position dynamically:
     * NetBalance = TotalPaid - TotalAssignedShare + ConfirmedSettlementsPaid - ConfirmedSettlementsReceived
     */
    fun calculateGroupBalances(
        group: Group,
        expenses: List<Expense>,
        confirmedSettlements: List<ConfirmedSettlementRecord> = emptyList()
    ): List<MemberBalance> {
        val activeExpenses = expenses.filter { !it.isDeleted }

        val paidByMember = mutableMapOf<String, Long>()
        val shareByMember = mutableMapOf<String, Long>()
        val settledPaidByMember = mutableMapOf<String, Long>()
        val settledReceivedByMember = mutableMapOf<String, Long>()

        for (expense in activeExpenses) {
            paidByMember[expense.paidBy] =
                (paidByMember[expense.paidBy] ?: 0L) + expense.totalAmountCentavos

            for ((participantId, shareCentavos) in expense.individualShares) {
                shareByMember[participantId] =
                    (shareByMember[participantId] ?: 0L) + shareCentavos
            }
        }

        for (settlement in confirmedSettlements) {
            settledPaidByMember[settlement.payerId] =
                (settledPaidByMember[settlement.payerId] ?: 0L) + settlement.amountCentavos
            settledReceivedByMember[settlement.receiverId] =
                (settledReceivedByMember[settlement.receiverId] ?: 0L) + settlement.amountCentavos
        }

        // Include all active group members plus any historical userIds referenced in expenses
        val allUserIds = (group.memberIds + paidByMember.keys + shareByMember.keys).distinct()

        return allUserIds.map { userId ->
            val summary = group.membersMap[userId]
            val paid = paidByMember[userId] ?: 0L
            val share = shareByMember[userId] ?: 0L
            val settledPaid = settledPaidByMember[userId] ?: 0L
            val settledReceived = settledReceivedByMember[userId] ?: 0L
            val net = paid - share + settledPaid - settledReceived

            MemberBalance(
                userId = userId,
                fullName = summary?.fullName ?: "Former Member",
                email = summary?.email.orEmpty(),
                totalPaidCentavos = paid,
                totalShareCentavos = share,
                confirmedPaidSettlementsCentavos = settledPaid,
                confirmedReceivedSettlementsCentavos = settledReceived,
                netBalanceCentavos = net
            )
        }.sortedWith(
            compareByDescending<MemberBalance> { it.netBalanceCentavos }
                .thenBy { it.fullName.lowercase() }
        )
    }
}