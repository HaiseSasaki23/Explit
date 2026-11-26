package com.example.explit.ui.screens.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.explit.data.repository.ExpenseRepository
import com.example.explit.domain.calculator.BalanceCalculator
import com.example.explit.domain.calculator.ExpenseSplitter
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.ExpenseCategory
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.MemberBalance
import com.example.explit.domain.model.SplittingMethod
import com.example.explit.ui.screens.settlements.SettlementUiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExpenseUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val allUserExpenses: List<Expense> = emptyList(),
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
) {
    fun expensesForGroup(groupId: String): List<Expense> =
        allUserExpenses.filter { it.groupId == groupId }

    fun balancesForGroup(
        group: Group,
        settlementUiState: SettlementUiState = SettlementUiState()
    ): List<MemberBalance> =
        BalanceCalculator.calculateGroupBalances(
            group = group,
            expenses = expensesForGroup(group.groupId),
            confirmedSettlements = settlementUiState.confirmedRecordsForGroup(group.groupId)
        )

    fun totalGroupSpendCentavos(groupId: String): Long =
        expensesForGroup(groupId).sumOf { it.totalAmountCentavos }

    fun userNetBalanceInGroup(
        group: Group,
        userId: String,
        settlementUiState: SettlementUiState = SettlementUiState()
    ): Long =
        balancesForGroup(group, settlementUiState)
            .firstOrNull { it.userId == userId }
            ?.netBalanceCentavos ?: 0L

    fun totalOwedToUserCentavos(
        groups: List<Group>,
        userId: String,
        settlementUiState: SettlementUiState = SettlementUiState()
    ): Long =
        groups.sumOf { group ->
            val net = userNetBalanceInGroup(group, userId, settlementUiState)
            if (net > 0L) net else 0L
        }

    fun totalUserOwesCentavos(
        groups: List<Group>,
        userId: String,
        settlementUiState: SettlementUiState = SettlementUiState()
    ): Long =
        groups.sumOf { group ->
            val net = userNetBalanceInGroup(group, userId, settlementUiState)
            if (net < 0L) -net else 0L
        }
}

class ExpenseViewModel(
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExpenseUiState())
    val uiState: StateFlow<ExpenseUiState> = _uiState.asStateFlow()

    private var expensesJob: Job? = null
    private var observedUserId: String? = null

    fun bindUser(userId: String?) {
        if (userId == observedUserId) return
        observedUserId = userId
        expensesJob?.cancel()

        if (userId == null) {
            _uiState.value = ExpenseUiState(isLoading = false)
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        expensesJob = viewModelScope.launch {
            expenseRepository.observeUserExpenses(userId).collect { list ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        allUserExpenses = list
                    )
                }
            }
        }
    }

    fun saveExpense(
        existingExpense: Expense?,
        group: Group,
        description: String,
        totalAmountCentavos: Long,
        paidBy: String,
        participants: List<String>,
        splittingMethod: SplittingMethod,
        customCentavosInputs: Map<String, Long>,
        percentageBpsInputs: Map<String, Long>,
        category: ExpenseCategory,
        expenseDate: Timestamp,
        currentUserId: String,
        onSaved: () -> Unit
    ) {
        val sharesResult = when (splittingMethod) {
            SplittingMethod.EQUAL -> ExpenseSplitter.splitEqual(
                totalAmountCentavos = totalAmountCentavos,
                participantIds = participants,
                paidBy = paidBy
            )
            SplittingMethod.CUSTOM -> ExpenseSplitter.splitCustom(
                totalAmountCentavos = totalAmountCentavos,
                assignedCentavos = customCentavosInputs
            )
            SplittingMethod.PERCENTAGE -> ExpenseSplitter.splitByPercentage(
                totalAmountCentavos = totalAmountCentavos,
                basisPointsByUser = percentageBpsInputs
            )
        }

        val computedShares = sharesResult.getOrElse { error ->
            _uiState.update { it.copy(errorMessage = error.message) }
            return
        }

        val rawInputsToStore = when (splittingMethod) {
            SplittingMethod.EQUAL -> emptyMap()
            SplittingMethod.CUSTOM -> customCentavosInputs.filterValues { it > 0L }
            SplittingMethod.PERCENTAGE -> percentageBpsInputs.filterValues { it > 0L }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = if (existingExpense == null) {
                expenseRepository.addExpense(
                    group = group,
                    description = description,
                    totalAmountCentavos = totalAmountCentavos,
                    paidBy = paidBy,
                    participants = computedShares.keys.toList(),
                    splittingMethod = splittingMethod,
                    splitInputs = rawInputsToStore,
                    individualShares = computedShares,
                    category = category,
                    expenseDate = expenseDate,
                    createdBy = currentUserId
                ).map { Unit }
            } else {
                expenseRepository.updateExpense(
                    existingExpense = existingExpense,
                    group = group,
                    description = description,
                    totalAmountCentavos = totalAmountCentavos,
                    paidBy = paidBy,
                    participants = computedShares.keys.toList(),
                    splittingMethod = splittingMethod,
                    splitInputs = rawInputsToStore,
                    individualShares = computedShares,
                    category = category,
                    expenseDate = expenseDate,
                    updatedBy = currentUserId
                )
            }

            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = if (existingExpense == null) {
                                "Expense added!"
                            } else {
                                "Expense updated!"
                            }
                        )
                    }
                    onSaved()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message)
                    }
                }
            )
        }
    }

    fun deleteExpense(
        expense: Expense,
        group: Group,
        requesterId: String,
        onDeleted: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = expenseRepository.deleteExpense(expense, group, requesterId)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = "Expense deleted."
                        )
                    }
                    onDeleted()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message)
                    }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, snackbarMessage = null) }
    }

    companion object {
        fun provideFactory(expenseRepository: ExpenseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ExpenseViewModel(expenseRepository) as T
                }
            }
    }
}