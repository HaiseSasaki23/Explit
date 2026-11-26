package com.example.explit.domain.calculator

import com.example.explit.domain.model.MemberBalance
import com.example.explit.domain.model.SuggestedSettlement
import kotlin.math.min

typealias SuggestedSettlementList = List<SuggestedSettlement>

object DebtSimplifier {

    private data class MutableLedgerNode(
        val userId: String,
        val fullName: String,
        var amountCentavos: Long
    )

    /**
     * Simplifies group net balances into the minimum number of direct payments
     * using a greedy largest-debtor to largest-creditor matching algorithm.
     */
    fun simplifyDebts(balances: List<MemberBalance>): SuggestedSettlementList {
        val debtors = balances
            .filter { it.netBalanceCentavos < 0L }
            .map {
                MutableLedgerNode(
                    userId = it.userId,
                    fullName = it.fullName,
                    amountCentavos = -it.netBalanceCentavos // Positive amount owed
                )
            }
            .toMutableList()

        val creditors = balances
            .filter { it.netBalanceCentavos > 0L }
            .map {
                MutableLedgerNode(
                    userId = it.userId,
                    fullName = it.fullName,
                    amountCentavos = it.netBalanceCentavos // Positive amount to receive
                )
            }
            .toMutableList()

        val suggestions = mutableListOf<SuggestedSettlement>()

        while (debtors.isNotEmpty() && creditors.isNotEmpty()) {
            // Pick largest debtor and largest creditor deterministically
            debtors.sortWith(
                compareByDescending<MutableLedgerNode> { it.amountCentavos }
                    .thenBy { it.userId }
            )
            creditors.sortWith(
                compareByDescending<MutableLedgerNode> { it.amountCentavos }
                    .thenBy { it.userId }
            )

            val topDebtor = debtors.first()
            val topCreditor = creditors.first()
            val transferCentavos = min(topDebtor.amountCentavos, topCreditor.amountCentavos)

            if (transferCentavos > 0L) {
                suggestions.add(
                    SuggestedSettlement(
                        payerId = topDebtor.userId,
                        payerName = topDebtor.fullName,
                        receiverId = topCreditor.userId,
                        receiverName = topCreditor.fullName,
                        amountCentavos = transferCentavos
                    )
                )
            }

            topDebtor.amountCentavos -= transferCentavos
            topCreditor.amountCentavos -= transferCentavos

            if (topDebtor.amountCentavos == 0L) {
                debtors.removeAt(0)
            }
            if (topCreditor.amountCentavos == 0L) {
                creditors.removeAt(0)
            }
        }

        return suggestions
    }
}