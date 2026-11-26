package com.example.explit.domain.model

data class MemberBalance(
    val userId: String,
    val fullName: String,
    val email: String,
    val totalPaidCentavos: Long,
    val totalShareCentavos: Long,
    val confirmedPaidSettlementsCentavos: Long = 0L,
    val confirmedReceivedSettlementsCentavos: Long = 0L,
    val netBalanceCentavos: Long
)