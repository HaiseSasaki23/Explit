package com.example.explit.domain.model

import com.google.firebase.Timestamp

enum class SplittingMethod(val value: String, val label: String) {
    EQUAL("EQUAL", "Equal Split"),
    CUSTOM("CUSTOM", "Custom Amounts"),
    PERCENTAGE("PERCENTAGE", "By Percentage");

    companion object {
        fun fromValue(raw: String?): SplittingMethod =
            entries.firstOrNull { it.value == raw } ?: EQUAL
    }
}

enum class ExpenseCategory(val value: String, val label: String) {
    FOOD("FOOD", "Food"),
    TRANSPORTATION("TRANSPORTATION", "Transportation"),
    SCHOOL_SUPPLIES("SCHOOL_SUPPLIES", "School Supplies"),
    PRINTING("PRINTING", "Printing"),
    ACCOMMODATION("ACCOMMODATION", "Accommodation"),
    EVENTS("EVENTS", "Events"),
    OTHERS("OTHERS", "Others");

    companion object {
        fun fromValue(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.value == raw } ?: OTHERS
    }
}

data class Expense(
    val expenseId: String = "",
    val groupId: String = "",
    val groupMemberIds: List<String> = emptyList(),
    val description: String = "",
    val totalAmountCentavos: Long = 0L,
    val paidBy: String = "",
    val participants: List<String> = emptyList(),
    val splittingMethod: String = SplittingMethod.EQUAL.value,
    val splitInputs: Map<String, Long> = emptyMap(),
    val individualShares: Map<String, Long> = emptyMap(),
    val category: String = ExpenseCategory.OTHERS.value,
    val expenseDate: Timestamp? = null,
    val receiptImageUrl: String? = null,
    val isDeleted: Boolean = false,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val updatedBy: String = ""
) {
    fun canDelete(userId: String, isGroupOwner: Boolean): Boolean {
        return isGroupOwner || createdBy == userId
    }
}