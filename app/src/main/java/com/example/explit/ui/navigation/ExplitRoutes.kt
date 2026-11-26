package com.example.explit.ui.navigation

import kotlinx.serialization.Serializable

sealed interface ExplitRoute {
    // Authentication Routes
    @Serializable data object Login : ExplitRoute
    @Serializable data object Register : ExplitRoute

    // 4 Primary Bottom-Bar / Navigation-Rail Destinations
    @Serializable data object Home : ExplitRoute
    @Serializable data object Groups : ExplitRoute
    @Serializable data object Activity : ExplitRoute
    @Serializable data object Profile : ExplitRoute

    // Top-Bar Bell Destination
    @Serializable data object Notifications : ExplitRoute

    // Contextual Detail / Form Destinations
    @Serializable data class GroupDetail(val groupId: String) : ExplitRoute
    @Serializable data class ExpenseDetail(val groupId: String, val expenseId: String) : ExplitRoute
    @Serializable data class AddEditExpense(val groupId: String, val expenseId: String? = null) : ExplitRoute
}