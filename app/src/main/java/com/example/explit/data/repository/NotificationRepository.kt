package com.example.explit.data.repository

import com.example.explit.data.firebase.FirestoreCollections
import com.example.explit.domain.model.AppNotification
import com.example.explit.domain.model.NotificationType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

typealias NotificationList = List<AppNotification>

class NotificationRepository(
    private val firestore: FirebaseFirestore
) {
    private val notificationsCollection = firestore.collection(FirestoreCollections.NOTIFICATIONS)

    fun observeUserNotifications(userId: String): Flow<NotificationList> = callbackFlow {
        val registration = notificationsCollection
            .whereEqualTo("recipientUserId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.mapNotNull { it.toObject(AppNotification::class.java) }
                    ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    suspend fun notifyUsers(
        recipientUserIds: List<String>,
        groupId: String,
        groupName: String,
        type: NotificationType,
        title: String,
        message: String
    ) {
        val distinctRecipients = recipientUserIds.distinct()
        if (distinctRecipients.isEmpty()) return

        try {
            val batch = firestore.batch()
            distinctRecipients.forEach { recipientId ->
                val docRef = notificationsCollection.document()
                val payload = hashMapOf(
                    "notificationId" to docRef.id,
                    "recipientUserId" to recipientId,
                    "groupId" to groupId,
                    "groupName" to groupName,
                    "type" to type.value,
                    "title" to title,
                    "message" to message,
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }
        } catch (_: Exception) {
            // Non-blocking: notification delivery should never block primary writes
        }
    }

    suspend fun markAsRead(notificationId: String) {
        if (notificationId.isBlank()) return
        try {
            withTimeoutOrNull(1200L) {
                notificationsCollection.document(notificationId)
                    .update("isRead", true)
                    .await()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun markAllAsRead(unreadNotificationIds: List<String>) {
        if (unreadNotificationIds.isEmpty()) return
        try {
            val batch = firestore.batch()
            unreadNotificationIds.forEach { id ->
                batch.update(notificationsCollection.document(id), "isRead", true)
            }
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }
        } catch (_: Exception) {
        }
    }
}