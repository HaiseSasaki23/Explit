package com.example.explit.domain.model

import com.google.firebase.Timestamp

enum class SettlementStatus(val value: String, val label: String) {
    PENDING("PENDING", "Pending Confirmation"),
    CONFIRMED("CONFIRMED", "Confirmed"),
    REJECTED("REJECTED", "Rejected");

    companion object {
        fun fromValue(raw: String?): SettlementStatus =
            entries.firstOrNull { it.value == raw } ?: PENDING
    }
}

enum class PaymentMethod(val value: String, val label: String) {
    GCASH("GCASH", "GCash"),
    MAYA("MAYA", "Maya"),
    CASH("CASH", "Cash"),
    BANK_TRANSFER("BANK_TRANSFER", "Bank Transfer"),
    OTHERS("OTHERS", "Others");

    companion object {
        fun fromValue(raw: String?): PaymentMethod =
            entries.firstOrNull { it.value == raw } ?: GCASH
    }
}

data class Settlement(
    val settlementId: String = "",
    val groupId: String = "",
    val groupMemberIds: List<String> = emptyList(),
    val payerId: String = "",
    val receiverId: String = "",
    val amountCentavos: Long = 0L,
    val paymentMethod: String = PaymentMethod.GCASH.value,
    val referenceNote: String = "",
    val status: String = SettlementStatus.PENDING.value,
    val createdAt: Timestamp? = null,
    val confirmedAt: Timestamp? = null,
    val confirmedBy: String? = null
) {
    val parsedStatus: SettlementStatus
        get() = SettlementStatus.fromValue(status)

    val parsedPaymentMethod: PaymentMethod
        get() = PaymentMethod.fromValue(paymentMethod)
}

data class SuggestedSettlement(
    val payerId: String,
    val payerName: String,
    val receiverId: String,
    val receiverName: String,
    val amountCentavos: Long
)