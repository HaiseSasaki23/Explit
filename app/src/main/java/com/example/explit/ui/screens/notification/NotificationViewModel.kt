package com.example.explit.ui.screens.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.explit.data.repository.NotificationRepository
import com.example.explit.domain.model.AppNotification
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationUiState(
    val isLoading: Boolean = true,
    val notifications: List<AppNotification> = emptyList()
) {
    val unreadCount: Int
        get() = notifications.count { !it.isRead }
}

class NotificationViewModel(
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    private var notificationsJob: Job? = null
    private var observedUserId: String? = null

    fun bindUser(userId: String?) {
        if (userId == observedUserId) return
        observedUserId = userId
        notificationsJob?.cancel()

        if (userId == null) {
            _uiState.value = NotificationUiState(isLoading = false)
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        notificationsJob = viewModelScope.launch {
            notificationRepository.observeUserNotifications(userId).collect { list ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        notifications = list
                    )
                }
            }
        }
    }

    fun markAsRead(notificationId: String) {
        if (notificationId.isBlank()) return
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map { item ->
                    if (item.notificationId == notificationId) item.copy(isRead = true) else item
                }
            )
        }
        viewModelScope.launch {
            notificationRepository.markAsRead(notificationId)
        }
    }

    fun markAllAsRead() {
        val unreadIds = _uiState.value.notifications
            .filter { !it.isRead }
            .map { it.notificationId }
        if (unreadIds.isEmpty()) return

        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map { it.copy(isRead = true) }
            )
        }
        viewModelScope.launch {
            notificationRepository.markAllAsRead(unreadIds)
        }
    }

    companion object {
        fun provideFactory(notificationRepository: NotificationRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NotificationViewModel(notificationRepository) as T
                }
            }
    }
}