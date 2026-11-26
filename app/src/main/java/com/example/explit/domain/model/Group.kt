package com.example.explit.domain.model

import com.google.firebase.Timestamp

enum class GroupRole(val value: String) {
    OWNER("OWNER"),
    MEMBER("MEMBER");

    companion object {
        fun fromValue(raw: String?): GroupRole =
            entries.firstOrNull { it.value == raw } ?: MEMBER
    }
}

data class MemberSummary(
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val profilePhotoUrl: String? = null,
    val role: String = GroupRole.MEMBER.value,
    val joinedAt: Timestamp? = null
) {
    val isOwner: Boolean
        get() = role == GroupRole.OWNER.value
}

data class Group(
    val groupId: String = "",
    val groupName: String = "",
    val description: String = "",
    val ownerId: String = "",
    val invitationCode: String = "",
    val memberIds: List<String> = emptyList(),
    val membersMap: Map<String, MemberSummary> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun isOwner(userId: String): Boolean = ownerId == userId

    fun orderedMembers(): List<MemberSummary> {
        return membersMap.values.sortedWith(
            compareByDescending<MemberSummary> { it.isOwner }
                .thenBy { it.fullName.lowercase() }
        )
    }
}

data class InviteCodePreview(
    val code: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val ownerId: String = "",
    val isActive: Boolean = true
)