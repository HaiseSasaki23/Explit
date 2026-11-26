package com.example.explit.data.repository

import com.example.explit.data.firebase.FirestoreCollections
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.GroupRole
import com.example.explit.domain.model.InviteCodePreview
import com.example.explit.domain.model.NotificationType
import com.example.explit.domain.model.User
import com.example.explit.utils.InviteCodeGenerator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class GroupRepository(
    private val firestore: FirebaseFirestore,
    private val notificationRepository: NotificationRepository
) {
    private val groupsCollection = firestore.collection(FirestoreCollections.GROUPS)
    private val inviteCodesCollection = firestore.collection(FirestoreCollections.INVITE_CODES)

    fun observeUserGroups(userId: String): Flow<List<Group>> = callbackFlow {
        val registration = groupsCollection
            .whereArrayContains("memberIds", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val groups = snapshot?.documents
                    ?.mapNotNull { it.toObject(Group::class.java) }
                    ?.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    .orEmpty()
                trySend(groups)
            }
        awaitClose { registration.remove() }
    }

    fun observeGroup(groupId: String): Flow<Group?> = callbackFlow {
        val registration = groupsCollection.document(groupId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObject(Group::class.java))
            }
        awaitClose { registration.remove() }
    }

    suspend fun createGroup(
        groupName: String,
        description: String,
        creator: User
    ): Result<Group> {
        return try {
            val cleanName = groupName.trim()
            val cleanDesc = description.trim()
            if (cleanName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Group name cannot be empty."))
            }

            val uniqueCode = generateUniqueInviteCode()
            val groupDocRef = groupsCollection.document()
            val inviteDocRef = inviteCodesCollection.document(uniqueCode)
            val now = Timestamp.now()

            val ownerSummaryMap = hashMapOf(
                "userId" to creator.userId,
                "fullName" to creator.fullName,
                "email" to creator.email,
                "profilePhotoUrl" to creator.profilePhotoUrl,
                "role" to GroupRole.OWNER.value,
                "joinedAt" to now
            )

            val groupPayload = hashMapOf(
                "groupId" to groupDocRef.id,
                "groupName" to cleanName,
                "description" to cleanDesc,
                "ownerId" to creator.userId,
                "invitationCode" to uniqueCode,
                "memberIds" to listOf(creator.userId),
                "membersMap" to mapOf(creator.userId to ownerSummaryMap),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val invitePayload = hashMapOf(
                "code" to uniqueCode,
                "groupId" to groupDocRef.id,
                "groupName" to cleanName,
                "ownerId" to creator.userId,
                "isActive" to true
            )

            val batch = firestore.batch()
            batch.set(groupDocRef, groupPayload)
            batch.set(inviteDocRef, invitePayload)
            batch.commit().await()

            Result.success(
                Group(
                    groupId = groupDocRef.id,
                    groupName = cleanName,
                    description = cleanDesc,
                    ownerId = creator.userId,
                    invitationCode = uniqueCode,
                    memberIds = listOf(creator.userId)
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to create group.", e))
        }
    }

    suspend fun lookupInviteCode(rawCode: String): Result<InviteCodePreview> {
        return try {
            val normalized = rawCode.trim().uppercase()
            if (normalized.length != 6) {
                return Result.failure(IllegalArgumentException("Invitation code must be 6 characters."))
            }

            val snapshot = inviteCodesCollection.document(normalized).get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Invalid invitation code. Please check and try again."))
            }

            val preview = snapshot.toObject(InviteCodePreview::class.java)
                ?: return Result.failure(IllegalStateException("Unable to read invitation details."))

            if (!preview.isActive) {
                return Result.failure(IllegalStateException("This invitation code is no longer active."))
            }

            Result.success(preview)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to verify invitation code.", e))
        }
    }

    suspend fun joinGroupByCode(rawCode: String, user: User): Result<String> {
        return try {
            val preview = lookupInviteCode(rawCode).getOrElse { return Result.failure(it) }
            val groupDocRef = groupsCollection.document(preview.groupId)
            val groupSnapshot = groupDocRef.get().await()

            if (!groupSnapshot.exists()) {
                return Result.failure(IllegalStateException("This group no longer exists."))
            }

            val group = groupSnapshot.toObject(Group::class.java)
                ?: return Result.failure(IllegalStateException("Unable to load group data."))

            if (user.userId in group.memberIds) {
                return Result.failure(IllegalStateException("You are already a member of ${group.groupName}."))
            }

            val existingRecipients = group.memberIds.filter { it != user.userId }

            val memberSummaryMap = hashMapOf(
                "userId" to user.userId,
                "fullName" to user.fullName,
                "email" to user.email,
                "profilePhotoUrl" to user.profilePhotoUrl,
                "role" to GroupRole.MEMBER.value,
                "joinedAt" to Timestamp.now()
            )

            groupDocRef.update(
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(user.userId),
                    "membersMap.${user.userId}" to memberSummaryMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            notificationRepository.notifyUsers(
                recipientUserIds = existingRecipients,
                groupId = group.groupId,
                groupName = group.groupName,
                type = NotificationType.MEMBER_JOINED,
                title = "New Member Joined",
                message = "${user.fullName} joined ${group.groupName}."
            )

            Result.success(group.groupId)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to join group.", e))
        }
    }

    suspend fun updateGroupDetails(
        group: Group,
        requesterId: String,
        newName: String,
        newDescription: String
    ): Result<Unit> {
        return try {
            if (!group.isOwner(requesterId)) {
                return Result.failure(SecurityException("Only the group owner can edit group settings."))
            }
            val cleanName = newName.trim()
            if (cleanName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Group name cannot be empty."))
            }

            val batch = firestore.batch()
            batch.update(
                groupsCollection.document(group.groupId),
                mapOf(
                    "groupName" to cleanName,
                    "description" to newDescription.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (group.invitationCode.isNotBlank()) {
                batch.update(
                    inviteCodesCollection.document(group.invitationCode),
                    "groupName",
                    cleanName
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to update group.", e))
        }
    }

    suspend fun regenerateInviteCode(group: Group, requesterId: String): Result<String> {
        return try {
            if (!group.isOwner(requesterId)) {
                return Result.failure(SecurityException("Only the group owner can regenerate the invite code."))
            }

            val newCode = generateUniqueInviteCode()
            val batch = firestore.batch()

            if (group.invitationCode.isNotBlank()) {
                batch.delete(inviteCodesCollection.document(group.invitationCode))
            }

            batch.set(
                inviteCodesCollection.document(newCode),
                hashMapOf(
                    "code" to newCode,
                    "groupId" to group.groupId,
                    "groupName" to group.groupName,
                    "ownerId" to group.ownerId,
                    "isActive" to true
                )
            )

            batch.update(
                groupsCollection.document(group.groupId),
                mapOf(
                    "invitationCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(newCode)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to regenerate invite code.", e))
        }
    }

    suspend fun removeMember(
        group: Group,
        requesterId: String,
        targetUserId: String,
        targetBalanceCentavos: Long
    ): Result<Unit> {
        return try {
            if (!group.isOwner(requesterId)) {
                return Result.failure(SecurityException("Only the group owner can remove members."))
            }
            if (targetUserId == group.ownerId) {
                return Result.failure(IllegalArgumentException("The group owner cannot be removed."))
            }
            if (targetBalanceCentavos != 0L) {
                return Result.failure(
                    IllegalStateException("Cannot remove a member with an unsettled balance. Their balance must be ₱0.00 first.")
                )
            }

            groupsCollection.document(group.groupId).update(
                mapOf(
                    "memberIds" to FieldValue.arrayRemove(targetUserId),
                    "membersMap.$targetUserId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to remove member.", e))
        }
    }

    suspend fun leaveGroup(
        group: Group,
        userId: String,
        memberBalanceCentavos: Long
    ): Result<Unit> {
        return try {
            if (group.isOwner(userId)) {
                return Result.failure(
                    IllegalStateException("Group owners cannot leave the group directly. Delete the group once all balances are ₱0.00.")
                )
            }
            if (memberBalanceCentavos != 0L) {
                return Result.failure(
                    IllegalStateException("You can only leave a group once your net balance is ₱0.00.")
                )
            }

            groupsCollection.document(group.groupId).update(
                mapOf(
                    "memberIds" to FieldValue.arrayRemove(userId),
                    "membersMap.$userId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to leave group.", e))
        }
    }

    suspend fun deleteGroup(
        group: Group,
        requesterId: String,
        allBalancesZero: Boolean
    ): Result<Unit> {
        return try {
            if (!group.isOwner(requesterId)) {
                return Result.failure(SecurityException("Only the group owner can delete this group."))
            }
            if (!allBalancesZero) {
                return Result.failure(
                    IllegalStateException("All members must settle their balances to ₱0.00 before deleting the group.")
                )
            }

            val batch = firestore.batch()
            batch.delete(groupsCollection.document(group.groupId))
            if (group.invitationCode.isNotBlank()) {
                batch.delete(inviteCodesCollection.document(group.invitationCode))
            }
            batch.commit().await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to delete group.", e))
        }
    }

    private suspend fun generateUniqueInviteCode(): String {
        repeat(8) {
            val candidate = InviteCodeGenerator.generate()
            val exists = inviteCodesCollection.document(candidate).get().await().exists()
            if (!exists) return candidate
        }
        throw IllegalStateException("Unable to generate a unique invitation code. Please try again.")
    }
}