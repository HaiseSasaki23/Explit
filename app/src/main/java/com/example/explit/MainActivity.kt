package com.example.explit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.explit.ui.navigation.ExplitNavHost
import com.example.explit.ui.screens.auth.AuthViewModel
import com.example.explit.ui.screens.expenses.ExpenseViewModel
import com.example.explit.ui.screens.groups.GroupsViewModel
import com.example.explit.ui.screens.notifications.NotificationViewModel
import com.example.explit.ui.screens.settlements.SettlementViewModel
import com.example.explit.ui.theme.ExplitTheme

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as ExplitApplication).container

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.provideFactory(appContainer.authRepository)
            )
            val groupsViewModel: GroupsViewModel = viewModel(
                factory = GroupsViewModel.provideFactory(appContainer.groupRepository)
            )
            val expenseViewModel: ExpenseViewModel = viewModel(
                factory = ExpenseViewModel.provideFactory(appContainer.expenseRepository)
            )
            val settlementViewModel: SettlementViewModel = viewModel(
                factory = SettlementViewModel.provideFactory(appContainer.settlementRepository)
            )
            val notificationViewModel: NotificationViewModel = viewModel(
                factory = NotificationViewModel.provideFactory(appContainer.notificationRepository)
            )

            val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
            val groupsUiState by groupsViewModel.uiState.collectAsStateWithLifecycle()
            val expenseUiState by expenseViewModel.uiState.collectAsStateWithLifecycle()
            val settlementUiState by settlementViewModel.uiState.collectAsStateWithLifecycle()
            val notificationUiState by notificationViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(authUiState.firebaseUser?.uid) {
                val uid = authUiState.firebaseUser?.uid
                groupsViewModel.bindUser(uid)
                expenseViewModel.bindUser(uid)
                settlementViewModel.bindUser(uid)
                notificationViewModel.bindUser(uid)
            }

            ExplitTheme {
                ExplitNavHost(
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    authViewModel = authViewModel,
                    authUiState = authUiState,
                    groupsViewModel = groupsViewModel,
                    groupsUiState = groupsUiState,
                    expenseViewModel = expenseViewModel,
                    expenseUiState = expenseUiState,
                    settlementViewModel = settlementViewModel,
                    settlementUiState = settlementUiState,
                    notificationViewModel = notificationViewModel,
                    notificationUiState = notificationUiState
                )
            }
        }
    }
}