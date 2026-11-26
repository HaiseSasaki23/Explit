package com.example.explit.data.repository

import com.example.explit.data.firebase.FirestoreCollections
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.ExpenseCategory
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.NotificationType
import com.example.explit.domain.model.SplittingMethod
import com.example.explit.utils.CurrencyFormatter
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class ExpenseRepository(
    private val firestore: FirebaseFirestore,
    private val notificationRepository: NotificationRepository
) {
    private val expensesCollection = firestore.collection(FirestoreCollections.EXPENSES)
    private val groupsCollection = firestore.collection(FirestoreCollections.GROUPS)

    fun observeGroupExpenses(groupId: String): Flow<List<Expense>> = callbackFlow {
        val registration = expensesCollection
            .whereEqualTo("groupId", groupId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toObject(Expense::class.java) }
                    ?.filter { !it.isDeleted }
                    ?.sortedByDescending {
                        it.expenseDate?.seconds ?: it.createdAt?.seconds ?: 0L
                    }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserExpenses(userId: String): Flow<List<Expense>> = callbackFlow {
        val registration = expensesCollection
            .whereArrayContains("groupMemberIds", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toObject(Expense::class.java) }
                    ?.filter { !it.isDeleted }
                    ?.sortedByDescending {
                        it.expenseDate?.seconds ?: it.createdAt?.seconds ?: 0L
                    }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun addExpense(
        group: Group,
        description: String,
        totalAmountCentavos: Long,
        paidBy: String,
        participants: List<String>,
        splittingMethod: SplittingMethod,
        splitInputs: Map<String, Long>,
        individualShares: Map<String, Long>,
        category: ExpenseCategory,
        expenseDate: Timestamp,
        createdBy: String
    ): Result<String> {
        return try {
            val cleanDesc = description.trim()
            if (cleanDesc.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter an expense description."))
            }
            if (totalAmountCentavos <= 0L) {
                return Result.failure(IllegalArgumentException("Amount must be greater than ₱0.00."))
            }
            if (individualShares.values.sum() != totalAmountCentavos) {
                return Result.failure(IllegalStateException("Individual shares do not equal total amount."))
            }

            val expenseDocRef = expensesCollection.document()
            val payload = hashMapOf(
                "expenseId" to expenseDocRef.id,
                "groupId" to group.groupId,
                "groupMemberIds" to group.memberIds,
                "description" to cleanDesc,
                "totalAmountCentavos" to totalAmountCentavos,
                "paidBy" to paidBy,
                "participants" to participants.distinct(),
                "splittingMethod" to splittingMethod.value,
                "splitInputs" to splitInputs,
                "individualShares" to individualShares,
                "category" to category.value,
                "expenseDate" to expenseDate,
                "receiptImageUrl" to null,
                "isDeleted" to false,
                "createdBy" to createdBy,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to createdBy
            )

            val batch = firestore.batch()
            batch.set(expenseDocRef, payload)
            batch.update(
                groupsCollection.document(group.groupId),
                "updatedAt",
                FieldValue.serverTimestamp()
            )
            // Returns immediately once server acks OR after 1.2s once queued in Firestore offline cache
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }

            val actorName = group.membersMap[createdBy]?.fullName ?: "A member"
            val formattedTotal = CurrencyFormatter.formatCentavos(totalAmountCentavos)
            notificationRepository.notifyUsers(
                recipientUserIds = group.memberIds.filter { it != createdBy },
                groupId = group.groupId,
                groupName = group.groupName,
                type = NotificationType.EXPENSE_ADDED,
                title = "New Expense in ${group.groupName}",
                message = "$actorName added \"$cleanDesc\" ($formattedTotal)."
            )

            Result.success(expenseDocRef.id)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to save expense.", e))
        }
    }

    suspend fun updateExpense(
        existingExpense: Expense,
        group: Group,
        description: String,
        totalAmountCentavos: Long,
        paidBy: String,
        participants: List<String>,
        splittingMethod: SplittingMethod,
        splitInputs: Map<String, Long>,
        individualShares: Map<String, Long>,
        category: ExpenseCategory,
        expenseDate: Timestamp,
        updatedBy: String
    ): Result<Unit> {
        return try {
            val cleanDesc = description.trim()
            if (cleanDesc.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter an expense description."))
            }
            if (totalAmountCentavos <= 0L) {
                return Result.failure(IllegalArgumentException("Amount must be greater than ₱0.00."))
            }
            if (individualShares.values.sum() != totalAmountCentavos) {
                return Result.failure(IllegalStateException("Individual shares do not equal total amount."))
            }

            val batch = firestore.batch()
            batch.update(
                expensesCollection.document(existingExpense.expenseId),
                mapOf(
                    "groupMemberIds" to group.memberIds,
                    "description" to cleanDesc,
                    "totalAmountCentavos" to totalAmountCentavos,
                    "paidBy" to paidBy,
                    "participants" to participants.distinct(),
                    "splittingMethod" to splittingMethod.value,
                    "splitInputs" to splitInputs,
                    "individualShares" to individualShares,
                    "category" to category.value,
                    "expenseDate" to expenseDate,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to updatedBy
                )
            )
            batch.update(
                groupsCollection.document(group.groupId),
                "updatedAt",
                FieldValue.serverTimestamp()
            )
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }

            val actorName = group.membersMap[updatedBy]?.fullName ?: "A member"
            notificationRepository.notifyUsers(
                recipientUserIds = group.memberIds.filter { it != updatedBy },
                groupId = group.groupId,
                groupName = group.groupName,
                type = NotificationType.EXPENSE_UPDATED,
                title = "Expense Updated in ${group.groupName}",
                message = "$actorName updated \"$cleanDesc\" (${CurrencyFormatter.formatCentavos(totalAmountCentavos)})."
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to update expense.", e))
        }
    }

    suspend fun deleteExpense(
        expense: Expense,
        group: Group,
        requesterId: String
    ): Result<Unit> {
        return try {
            val isOwner = group.isOwner(requesterId)
            if (!expense.canDelete(requesterId, isOwner)) {
                return Result.failure(
                    SecurityException("Only the group owner or the member who created this expense can delete it.")
                )
            }

            val batch = firestore.batch()
            batch.update(
                expensesCollection.document(expense.expenseId),
                mapOf(
                    "isDeleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to requesterId
                )
            )
            batch.update(
                groupsCollection.document(group.groupId),
                "updatedAt",
                FieldValue.serverTimestamp()
            )
            withTimeoutOrNull(1200L) {
                batch.commit().await()
            }

            val actorName = group.membersMap[requesterId]?.fullName ?: "A member"
            notificationRepository.notifyUsers(
                recipientUserIds = group.memberIds.filter { it != requesterId },
                groupId = group.groupId,
                groupName = group.groupName,
                type = NotificationType.EXPENSE_DELETED,
                title = "Expense Deleted in ${group.groupName}",
                message = "$actorName removed \"${expense.description}\"."
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to delete expense.", e))
        }
    }
}