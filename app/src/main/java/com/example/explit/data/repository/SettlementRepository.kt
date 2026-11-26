package com.example.explit.data.repository

import com.example.explit.data.firebase.FirestoreCollections
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.NotificationType
import com.example.explit.domain.model.PaymentMethod
import com.example.explit.domain.model.Settlement
import com.example.explit.domain.model.SettlementStatus
import com.example.explit.utils.CurrencyFormatter
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

typealias SettlementList = List<Settlement>

class SettlementRepository(
    private val firestore: FirebaseFirestore,
    private val notificationRepository: NotificationRepository
) {
    private val settlementsCollection = firestore.collection(FirestoreCollections.SETTLEMENTS)
    private val groupsCollection = firestore.collection(FirestoreCollections.GROUPS)

    fun observeUserSettlements(userId: String): Flow<SettlementList> = callbackFlow {
        val registration = settlementsCollection
            .whereArrayContains("groupMemberIds", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toObject(Settlement::class.java) }
                    ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun recordSettlement(
        group: Group,
        payerId: String,
        receiverId: String,
        amountCentavos: Long,
        paymentMethod: PaymentMethod,
        referenceNote: String
    ): Result<String> {
        return try {
            if (payerId == receiverId) {
                return Result.failure(IllegalArgumentException("Payer and receiver cannot be the same person."))
            }
            if (amountCentavos <= 0L) {
                return Result.failure(IllegalArgumentException("Settlement amount must be greater than ₱0.00."))
            }
            if (payerId !in group.memberIds || receiverId !in group.memberIds) {
                return Result.failure(IllegalArgumentException("Both users must be active members of this group."))
            }

            val docRef = settlementsCollection.document()
            val payload = hashMapOf(
                "settlementId" to docRef.id,
                "groupId" to group.groupId,
                "groupMemberIds" to group.memberIds,
                "payerId" to payerId,
                "receiverId" to receiverId,
                "amountCentavos" to amountCentavos,
                "paymentMethod" to paymentMethod.value,
                "referenceNote" to referenceNote.trim(),
                "status" to SettlementStatus.PENDING.value,
                "createdAt" to FieldValue.serverTimestamp(),
                "confirmedAt" to null,
                "confirmedBy" to null
            )

            val batch = firestore.batch()
            batch.set(docRef, payload)
            batch.update(
                groupsCollection.document(group.groupId),
                "updatedAt",
                FieldValue.serverTimestamp()
            )
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }

            val payerName = group.membersMap[payerId]?.fullName ?: "A member"
            notificationRepository.notifyUsers(
                recipientUserIds = listOf(receiverId),
                groupId = group.groupId,
                groupName = group.groupName,
                type = NotificationType.SETTLEMENT_RECORDED,
                title = "Payment Recorded (${group.groupName})",
                message = "$payerName recorded a ${CurrencyFormatter.formatCentavos(amountCentavos)} ${paymentMethod.label} payment. Tap to confirm receipt."
            )

            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to record settlement.", e))
        }
    }

    suspend fun respondToSettlement(
        settlement: Settlement,
        groupName: String,
        responderName: String,
        responderId: String,
        approve: Boolean
    ): Result<Unit> {
        return try {
            if (settlement.receiverId != responderId) {
                return Result.failure(
                    SecurityException("Only the payment recipient can confirm or reject this settlement.")
                )
            }
            if (settlement.parsedStatus != SettlementStatus.PENDING) {
                return Result.failure(
                    IllegalStateException("This settlement has already been processed.")
                )
            }

            val newStatus = if (approve) SettlementStatus.CONFIRMED else SettlementStatus.REJECTED

            val batch = firestore.batch()
            batch.update(
                settlementsCollection.document(settlement.settlementId),
                mapOf(
                    "status" to newStatus.value,
                    "confirmedAt" to FieldValue.serverTimestamp(),
                    "confirmedBy" to responderId
                )
            )
            batch.update(
                groupsCollection.document(settlement.groupId),
                "updatedAt",
                FieldValue.serverTimestamp()
            )
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }

            val amountFormatted = CurrencyFormatter.formatCentavos(settlement.amountCentavos)
            notificationRepository.notifyUsers(
                recipientUserIds = listOf(settlement.payerId),
                groupId = settlement.groupId,
                groupName = groupName,
                type = if (approve) NotificationType.SETTLEMENT_CONFIRMED else NotificationType.SETTLEMENT_REJECTED,
                title = if (approve) "Settlement Confirmed" else "Settlement Rejected",
                message = if (approve) {
                    "$responderName confirmed your $amountFormatted payment in $groupName."
                } else {
                    "$responderName rejected your $amountFormatted payment in $groupName."
                }
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to update settlement status.", e))
        }
    }

    suspend fun cancelPendingSettlement(
        settlement: Settlement,
        requesterId: String
    ): Result<Unit> {
        return try {
            if (settlement.payerId != requesterId) {
                return Result.failure(SecurityException("Only the payer can cancel this pending payment."))
            }
            if (settlement.parsedStatus != SettlementStatus.PENDING) {
                return Result.failure(IllegalStateException("Only pending settlements can be canceled."))
            }

            withTimeoutOrNull(1200L) {
                settlementsCollection.document(settlement.settlementId).delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to cancel settlement.", e))
        }
    }
}