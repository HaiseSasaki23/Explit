package com.example.explit.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

enum class NotificationType(val value: String) {
    EXPENSE_ADDED("EXPENSE_ADDED"),
    EXPENSE_UPDATED("EXPENSE_UPDATED"),
    EXPENSE_DELETED("EXPENSE_DELETED"),
    SETTLEMENT_RECORDED("SETTLEMENT_RECORDED"),
    SETTLEMENT_CONFIRMED("SETTLEMENT_CONFIRMED"),
    SETTLEMENT_REJECTED("SETTLEMENT_REJECTED"),
    MEMBER_JOINED("MEMBER_JOINED");

    companion object {
        fun fromValue(raw: String?): NotificationType =
            entries.firstOrNull { it.value == raw } ?: EXPENSE_ADDED
    }
}

data class AppNotification(
    val notificationId: String = "",
    val recipientUserId: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val type: String = NotificationType.EXPENSE_ADDED.value,
    val title: String = "",
    val message: String = "",
    @get:PropertyName("isRead")
    @set:PropertyName("isRead")
    var isRead: Boolean = false,
    val createdAt: Timestamp? = null
) {
    val parsedType: NotificationType
        get() = NotificationType.fromValue(type)
}