package com.example.explit.ui.screens.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.explit.data.repository.GroupRepository
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.InviteCodePreview
import com.example.explit.domain.model.User
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GroupsUiState(
    val isLoadingGroups: Boolean = true,
    val isSubmitting: Boolean = false,
    val groups: List<Group> = emptyList(),
    val selectedGroup: Group? = null,
    val invitePreview: InviteCodePreview? = null,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
)

class GroupsViewModel(
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(GroupsUiState())
    val uiState: StateFlow<GroupsUiState> = _uiState.asStateFlow()

    private var groupsJob: Job? = null
    private var selectedGroupJob: Job? = null
    private var observedUserId: String? = null

    fun bindUser(userId: String?) {
        if (userId == observedUserId) return
        observedUserId = userId
        groupsJob?.cancel()
        selectedGroupJob?.cancel()

        if (userId == null) {
            _uiState.value = GroupsUiState(isLoadingGroups = false)
            return
        }

        _uiState.update { it.copy(isLoadingGroups = true) }
        groupsJob = viewModelScope.launch {
            groupRepository.observeUserGroups(userId).collect { groupList ->
                _uiState.update { state ->
                    // Keep selectedGroup in sync if currently open on tablet
                    val updatedSelected = state.selectedGroup?.let { current ->
                        groupList.firstOrNull { it.groupId == current.groupId }
                    }
                    state.copy(
                        isLoadingGroups = false,
                        groups = groupList,
                        selectedGroup = updatedSelected ?: state.selectedGroup
                    )
                }
            }
        }
    }

    fun observeGroupDetail(groupId: String) {
        selectedGroupJob?.cancel()
        selectedGroupJob = viewModelScope.launch {
            groupRepository.observeGroup(groupId).collect { group ->
                _uiState.update { it.copy(selectedGroup = group) }
            }
        }
    }

    fun clearSelectedGroup() {
        selectedGroupJob?.cancel()
        _uiState.update { it.copy(selectedGroup = null) }
    }

    fun createGroup(
        groupName: String,
        description: String,
        creator: User,
        onGroupCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.createGroup(groupName, description, creator)
            result.fold(
                onSuccess = { created ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            snackbarMessage = "Created \"${created.groupName}\" (Code: ${created.invitationCode})"
                        )
                    }
                    onGroupCreated(created.groupId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = error.message)
                    }
                }
            )
        }
    }

    fun lookupInviteCode(code: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, invitePreview = null) }
            val result = groupRepository.lookupInviteCode(code)
            result.fold(
                onSuccess = { preview ->
                    _uiState.update { it.copy(isSubmitting = false, invitePreview = preview) }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message) }
                }
            )
        }
    }

    fun confirmJoinGroup(
        code: String,
        user: User,
        onGroupJoined: (String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.joinGroupByCode(code, user)
            result.fold(
                onSuccess = { groupId ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            invitePreview = null,
                            snackbarMessage = "Joined group successfully!"
                        )
                    }
                    onGroupJoined(groupId)
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message) }
                }
            )
        }
    }

    fun updateGroupDetails(
        group: Group,
        requesterId: String,
        newName: String,
        newDescription: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.updateGroupDetails(group, requesterId, newName, newDescription)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    errorMessage = result.exceptionOrNull()?.message,
                    snackbarMessage = if (result.isSuccess) "Group details updated." else null
                )
            }
        }
    }

    fun regenerateInviteCode(group: Group, requesterId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.regenerateInviteCode(group, requesterId)
            result.fold(
                onSuccess = { newCode ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            snackbarMessage = "New invite code generated: $newCode"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message) }
                }
            )
        }
    }

    fun removeMember(
        group: Group,
        requesterId: String,
        targetUserId: String,
        targetBalanceCentavos: Long = 0L
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.removeMember(
                group = group,
                requesterId = requesterId,
                targetUserId = targetUserId,
                targetBalanceCentavos = targetBalanceCentavos
            )
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    errorMessage = result.exceptionOrNull()?.message,
                    snackbarMessage = if (result.isSuccess) "Member removed from group." else null
                )
            }
        }
    }

    fun leaveGroup(
        group: Group,
        userId: String,
        memberBalanceCentavos: Long = 0L,
        onLeftGroup: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.leaveGroup(group, userId, memberBalanceCentavos)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedGroup = null,
                            snackbarMessage = "You left ${group.groupName}."
                        )
                    }
                    onLeftGroup()
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message) }
                }
            )
        }
    }

    fun deleteGroup(
        group: Group,
        requesterId: String,
        allBalancesZero: Boolean = true,
        onGroupDeleted: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = groupRepository.deleteGroup(group, requesterId, allBalancesZero)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedGroup = null,
                            snackbarMessage = "Deleted \"${group.groupName}\"."
                        )
                    }
                    onGroupDeleted()
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message) }
                }
            )
        }
    }

    fun clearDialogState() {
        _uiState.update { it.copy(errorMessage = null, invitePreview = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        fun provideFactory(groupRepository: GroupRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return GroupsViewModel(groupRepository) as T
                }
            }
    }
}