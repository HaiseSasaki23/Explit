package com.example.explit.ui.screens.settlements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.explit.data.repository.SettlementRepository
import com.example.explit.domain.calculator.BalanceCalculator
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.PaymentMethod
import com.example.explit.domain.model.Settlement
import com.example.explit.domain.model.SettlementStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettlementUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val allUserSettlements: List<Settlement> = emptyList(),
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
) {
    fun settlementsForGroup(groupId: String): List<Settlement> =
        allUserSettlements.filter { it.groupId == groupId }

    fun confirmedRecordsForGroup(groupId: String): List<BalanceCalculator.ConfirmedSettlementRecord> =
        settlementsForGroup(groupId)
            .filter { it.parsedStatus == SettlementStatus.CONFIRMED }
            .map {
                BalanceCalculator.ConfirmedSettlementRecord(
                    payerId = it.payerId,
                    receiverId = it.receiverId,
                    amountCentavos = it.amountCentavos
                )
            }
}

class SettlementViewModel(
    private val settlementRepository: SettlementRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettlementUiState())
    val uiState: StateFlow<SettlementUiState> = _uiState.asStateFlow()

    private var settlementsJob: Job? = null
    private var observedUserId: String? = null

    fun bindUser(userId: String?) {
        if (userId == observedUserId) return
        observedUserId = userId
        settlementsJob?.cancel()

        if (userId == null) {
            _uiState.value = SettlementUiState(isLoading = false)
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        settlementsJob = viewModelScope.launch {
            settlementRepository.observeUserSettlements(userId).collect { list ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        allUserSettlements = list
                    )
                }
            }
        }
    }

    fun recordSettlement(
        group: Group,
        payerId: String,
        receiverId: String,
        amountCentavos: Long,
        paymentMethod: PaymentMethod,
        referenceNote: String,
        onRecorded: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = settlementRepository.recordSettlement(
                group = group,
                payerId = payerId,
                receiverId = receiverId,
                amountCentavos = amountCentavos,
                paymentMethod = paymentMethod,
                referenceNote = referenceNote
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            snackbarMessage = "Settlement recorded! Waiting for recipient confirmation."
                        )
                    }
                    onRecorded()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = error.message)
                    }
                }
            )
        }
    }

    fun respondToSettlement(
        settlement: Settlement,
        groupName: String,
        responderName: String,
        responderId: String,
        approve: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = settlementRepository.respondToSettlement(
                settlement = settlement,
                groupName = groupName,
                responderName = responderName,
                responderId = responderId,
                approve = approve
            )
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    errorMessage = result.exceptionOrNull()?.message,
                    snackbarMessage = if (result.isSuccess) {
                        if (approve) "Settlement confirmed! Balances updated."
                        else "Settlement rejected."
                    } else null
                )
            }
        }
    }

    fun cancelPendingSettlement(settlement: Settlement, requesterId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = settlementRepository.cancelPendingSettlement(settlement, requesterId)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    errorMessage = result.exceptionOrNull()?.message,
                    snackbarMessage = if (result.isSuccess) "Pending payment canceled." else null
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, snackbarMessage = null) }
    }

    companion object {
        fun provideFactory(settlementRepository: SettlementRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettlementViewModel(settlementRepository) as T
                }
            }
    }
}