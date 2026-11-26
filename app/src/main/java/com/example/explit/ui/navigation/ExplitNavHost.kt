package com.example.explit.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.explit.domain.model.User
import com.example.explit.ui.components.OfflineSyncBanner
import com.example.explit.ui.screens.auth.AuthUiState
import com.example.explit.ui.screens.auth.AuthViewModel
import com.example.explit.ui.screens.auth.LoginScreen
import com.example.explit.ui.screens.auth.RegisterScreen
import com.example.explit.ui.screens.dashboard.DashboardScreen
import com.example.explit.ui.screens.expenses.ActivityScreen
import com.example.explit.ui.screens.expenses.AddEditExpenseScreen
import com.example.explit.ui.screens.expenses.ExpenseDetailScreen
import com.example.explit.ui.screens.expenses.ExpenseUiState
import com.example.explit.ui.screens.expenses.ExpenseViewModel
import com.example.explit.ui.screens.groups.GroupDetailScreen
import com.example.explit.ui.screens.groups.GroupsListScreen
import com.example.explit.ui.screens.groups.GroupsUiState
import com.example.explit.ui.screens.groups.GroupsViewModel
import com.example.explit.ui.screens.notifications.NotificationUiState
import com.example.explit.ui.screens.notifications.NotificationViewModel
import com.example.explit.ui.screens.notifications.NotificationsScreen
import com.example.explit.ui.screens.profile.ProfileScreen
import com.example.explit.ui.screens.settlements.SettlementUiState
import com.example.explit.ui.screens.settlements.SettlementViewModel
import kotlinx.coroutines.launch

private data class TopLevelNavItem(
    val label: String,
    val route: ExplitRoute,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun ExplitNavHost(
    widthSizeClass: WindowWidthSizeClass,
    authViewModel: AuthViewModel,
    authUiState: AuthUiState,
    groupsViewModel: GroupsViewModel,
    groupsUiState: GroupsUiState,
    expenseViewModel: ExpenseViewModel,
    expenseUiState: ExpenseUiState,
    settlementViewModel: SettlementViewModel,
    settlementUiState: SettlementUiState,
    notificationViewModel: NotificationViewModel,
    notificationUiState: NotificationUiState
) {
    if (authUiState.isInitializing) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (authUiState.firebaseUser == null) {
        val authNavController = rememberNavController()
        NavHost(
            navController = authNavController,
            startDestination = ExplitRoute.Login,
            modifier = Modifier.fillMaxSize()
        ) {
            composable<ExplitRoute.Login> {
                LoginScreen(
                    uiState = authUiState,
                    onLoginClick = authViewModel::loginWithEmail,
                    onGoogleIdTokenReceived = authViewModel::onGoogleIdTokenReceived,
                    onGoogleSignInError = authViewModel::onGoogleSignInError,
                    onSendPasswordReset = authViewModel::sendPasswordReset,
                    onNavigateToRegister = {
                        authNavController.navigate(ExplitRoute.Register)
                    },
                    onClearMessages = authViewModel::clearMessages
                )
            }
            composable<ExplitRoute.Register> {
                RegisterScreen(
                    uiState = authUiState,
                    onRegisterClick = authViewModel::registerWithEmail,
                    onNavigateBack = { authNavController.popBackStack() },
                    onClearMessages = authViewModel::clearMessages
                )
            }
        }
        return
    }

    val activeUser = authUiState.userProfile ?: User(
        userId = authUiState.firebaseUser.uid,
        fullName = authUiState.firebaseUser.displayName ?: "Explit Student",
        email = authUiState.firebaseUser.email.orEmpty(),
        profilePhotoUrl = authUiState.firebaseUser.photoUrl?.toString()
    )

    AuthenticatedMainShell(
        widthSizeClass = widthSizeClass,
        authViewModel = authViewModel,
        authUiState = authUiState,
        activeUser = activeUser,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedMainShell(
    widthSizeClass: WindowWidthSizeClass,
    authViewModel: AuthViewModel,
    authUiState: AuthUiState,
    activeUser: User,
    groupsViewModel: GroupsViewModel,
    groupsUiState: GroupsUiState,
    expenseViewModel: ExpenseViewModel,
    expenseUiState: ExpenseUiState,
    settlementViewModel: SettlementViewModel,
    settlementUiState: SettlementUiState,
    notificationViewModel: NotificationViewModel,
    notificationUiState: NotificationUiState
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(groupsUiState.snackbarMessage) {
        val msg = groupsUiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            groupsViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(expenseUiState.snackbarMessage) {
        val msg = expenseUiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            expenseViewModel.clearMessages()
        }
    }

    LaunchedEffect(settlementUiState.snackbarMessage) {
        val msg = settlementUiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            settlementViewModel.clearMessages()
        }
    }

    val topLevelItems = listOf(
        TopLevelNavItem("Home", ExplitRoute.Home, Icons.Filled.Home, Icons.Outlined.Home),
        TopLevelNavItem("Groups", ExplitRoute.Groups, Icons.Filled.Groups, Icons.Outlined.Groups),
        TopLevelNavItem(
            "Activity",
            ExplitRoute.Activity,
            Icons.AutoMirrored.Filled.ReceiptLong,
            Icons.AutoMirrored.Outlined.ReceiptLong
        ),
        TopLevelNavItem("Profile", ExplitRoute.Profile, Icons.Filled.Person, Icons.Outlined.Person)
    )

    val isTopLevelDestination = topLevelItems.any { item ->
        currentDestination?.hasRoute(item.route::class) == true
    }

    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isTabletExpanded = widthSizeClass == WindowWidthSizeClass.Expanded

    val onNavigateToTab: (ExplitRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (useNavigationRail && isTopLevelDestination) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                topLevelItems.forEach { item ->
                    val selected = currentDestination?.hasRoute(item.route::class) == true
                    NavigationRailItem(
                        selected = selected,
                        onClick = { onNavigateToTab(item.route) },
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label
                            )
                        },
                        label = { Text(item.label) }
                    )
                }
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            val title = when {
                                currentDestination?.hasRoute(ExplitRoute.Home::class) == true -> "Explit"
                                currentDestination?.hasRoute(ExplitRoute.Groups::class) == true -> "My Groups"
                                currentDestination?.hasRoute(ExplitRoute.Activity::class) == true -> "Activity"
                                currentDestination?.hasRoute(ExplitRoute.Profile::class) == true -> "Profile & Settings"
                                currentDestination?.hasRoute(ExplitRoute.Notifications::class) == true -> "Notifications"
                                currentDestination?.hasRoute(ExplitRoute.GroupDetail::class) == true ->
                                    groupsUiState.selectedGroup?.groupName ?: "Group Details"
                                currentDestination?.hasRoute(ExplitRoute.ExpenseDetail::class) == true -> "Expense Details"
                                currentDestination?.hasRoute(ExplitRoute.AddEditExpense::class) == true -> "Save Expense"
                                else -> "Explit"
                            }
                            Text(text = title)
                        },
                        navigationIcon = {
                            if (!isTopLevelDestination) {
                                IconButton(onClick = { navController.navigateUp() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Navigate Back"
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isTopLevelDestination) {
                                IconButton(onClick = { navController.navigate(ExplitRoute.Notifications) }) {
                                    BadgedBox(
                                        badge = {
                                            if (notificationUiState.unreadCount > 0) {
                                                Badge { Text(notificationUiState.unreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Notifications,
                                            contentDescription = "Notifications"
                                        )
                                    }
                                }
                            }
                        }
                    )
                    OfflineSyncBanner()
                }
            },
            bottomBar = {
                if (!useNavigationRail && isTopLevelDestination) {
                    NavigationBar {
                        topLevelItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onNavigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ExplitRoute.Home,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable<ExplitRoute.Home> {
                    DashboardScreen(
                        userName = activeUser.fullName.substringBefore(" "),
                        currentUserId = activeUser.userId,
                        groups = groupsUiState.groups,
                        expenseUiState = expenseUiState,
                        settlementUiState = settlementUiState,
                        onOpenGroup = { groupId ->
                            navController.navigate(ExplitRoute.GroupDetail(groupId))
                        },
                        onOpenExpense = { groupId, expenseId ->
                            navController.navigate(ExplitRoute.ExpenseDetail(groupId, expenseId))
                        },
                        onViewAllGroups = { onNavigateToTab(ExplitRoute.Groups) },
                        onViewAllActivity = { onNavigateToTab(ExplitRoute.Activity) }
                    )
                }

                composable<ExplitRoute.Groups> {
                    GroupsListScreen(
                        uiState = groupsUiState,
                        currentUser = activeUser,
                        isTabletExpanded = isTabletExpanded,
                        onOpenGroup = { groupId ->
                            if (isTabletExpanded) {
                                groupsViewModel.observeGroupDetail(groupId)
                            } else {
                                navController.navigate(ExplitRoute.GroupDetail(groupId))
                            }
                        },
                        onCreateGroup = { name, desc, onCreated ->
                            groupsViewModel.createGroup(name, desc, activeUser, onCreated)
                        },
                        onLookupInviteCode = groupsViewModel::lookupInviteCode,
                        onConfirmJoinGroup = { code, onJoined ->
                            groupsViewModel.confirmJoinGroup(code, activeUser, onJoined)
                        },
                        onClearDialogState = groupsViewModel::clearDialogState,
                        tabletDetailContent = { group ->
                            GroupDetailScreen(
                                group = group,
                                expenses = expenseUiState.expensesForGroup(group.groupId),
                                memberBalances = expenseUiState.balancesForGroup(group, settlementUiState),
                                settlements = settlementUiState.settlementsForGroup(group.groupId),
                                currentUserId = activeUser.userId,
                                isSubmitting = groupsUiState.isSubmitting || settlementUiState.isSubmitting,
                                errorMessage = settlementUiState.errorMessage ?: groupsUiState.errorMessage,
                                onAddExpenseClick = {
                                    expenseViewModel.clearMessages()
                                    navController.navigate(ExplitRoute.AddEditExpense(group.groupId))
                                },
                                onExpenseClick = { expense ->
                                    navController.navigate(
                                        ExplitRoute.ExpenseDetail(group.groupId, expense.expenseId)
                                    )
                                },
                                onRecordSettlement = { receiverId, amount, method, note, onDone ->
                                    settlementViewModel.recordSettlement(
                                        group = group,
                                        payerId = activeUser.userId,
                                        receiverId = receiverId,
                                        amountCentavos = amount,
                                        paymentMethod = method,
                                        referenceNote = note,
                                        onRecorded = onDone
                                    )
                                },
                                onRespondToSettlement = { settlement, approve ->
                                    settlementViewModel.respondToSettlement(
                                        settlement = settlement,
                                        groupName = group.groupName,
                                        responderName = activeUser.fullName,
                                        responderId = activeUser.userId,
                                        approve = approve
                                    )
                                },
                                onCancelPendingSettlement = { settlement ->
                                    settlementViewModel.cancelPendingSettlement(settlement, activeUser.userId)
                                },
                                onEditGroup = { name, desc ->
                                    groupsViewModel.updateGroupDetails(group, activeUser.userId, name, desc)
                                },
                                onRegenerateCode = {
                                    groupsViewModel.regenerateInviteCode(group, activeUser.userId)
                                },
                                onRemoveMember = { targetId, targetBalance ->
                                    groupsViewModel.removeMember(group, activeUser.userId, targetId, targetBalance)
                                },
                                onLeaveGroup = { myBalance ->
                                    groupsViewModel.leaveGroup(group, activeUser.userId, myBalance) {}
                                },
                                onDeleteGroup = { allZero ->
                                    groupsViewModel.deleteGroup(group, activeUser.userId, allZero) {}
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    )
                }

                composable<ExplitRoute.GroupDetail> { backStackEntry ->
                    val route = backStackEntry.toRoute<ExplitRoute.GroupDetail>()
                    LaunchedEffect(route.groupId) {
                        groupsViewModel.observeGroupDetail(route.groupId)
                    }

                    val group = groupsUiState.selectedGroup
                        ?: groupsUiState.groups.firstOrNull { it.groupId == route.groupId }

                    if (group == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        GroupDetailScreen(
                            group = group,
                            expenses = expenseUiState.expensesForGroup(group.groupId),
                            memberBalances = expenseUiState.balancesForGroup(group, settlementUiState),
                            settlements = settlementUiState.settlementsForGroup(group.groupId),
                            currentUserId = activeUser.userId,
                            isSubmitting = groupsUiState.isSubmitting || settlementUiState.isSubmitting,
                            errorMessage = settlementUiState.errorMessage ?: groupsUiState.errorMessage,
                            onAddExpenseClick = {
                                expenseViewModel.clearMessages()
                                navController.navigate(ExplitRoute.AddEditExpense(group.groupId))
                            },
                            onExpenseClick = { expense ->
                                navController.navigate(
                                    ExplitRoute.ExpenseDetail(group.groupId, expense.expenseId)
                                )
                            },
                            onRecordSettlement = { receiverId, amount, method, note, onDone ->
                                settlementViewModel.recordSettlement(
                                    group = group,
                                    payerId = activeUser.userId,
                                    receiverId = receiverId,
                                    amountCentavos = amount,
                                    paymentMethod = method,
                                    referenceNote = note,
                                    onRecorded = onDone
                                )
                            },
                            onRespondToSettlement = { settlement, approve ->
                                settlementViewModel.respondToSettlement(
                                    settlement = settlement,
                                    groupName = group.groupName,
                                    responderName = activeUser.fullName,
                                    responderId = activeUser.userId,
                                    approve = approve
                                )
                            },
                            onCancelPendingSettlement = { settlement ->
                                settlementViewModel.cancelPendingSettlement(settlement, activeUser.userId)
                            },
                            onEditGroup = { name, desc ->
                                groupsViewModel.updateGroupDetails(group, activeUser.userId, name, desc)
                            },
                            onRegenerateCode = {
                                groupsViewModel.regenerateInviteCode(group, activeUser.userId)
                            },
                            onRemoveMember = { targetId, targetBalance ->
                                groupsViewModel.removeMember(group, activeUser.userId, targetId, targetBalance)
                            },
                            onLeaveGroup = { myBalance ->
                                groupsViewModel.leaveGroup(group, activeUser.userId, myBalance) {
                                    navController.popBackStack()
                                }
                            },
                            onDeleteGroup = { allZero ->
                                groupsViewModel.deleteGroup(group, activeUser.userId, allZero) {
                                    navController.popBackStack()
                                }
                            },
                            onShowMessage = { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }

                composable<ExplitRoute.ExpenseDetail> { backStackEntry ->
                    val route = backStackEntry.toRoute<ExplitRoute.ExpenseDetail>()
                    val group = groupsUiState.groups.firstOrNull { it.groupId == route.groupId }
                        ?: groupsUiState.selectedGroup
                    val expense = expenseUiState.allUserExpenses.firstOrNull {
                        it.expenseId == route.expenseId
                    }

                    if (group == null || expense == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        ExpenseDetailScreen(
                            expense = expense,
                            group = group,
                            currentUserId = activeUser.userId,
                            isSaving = expenseUiState.isSaving,
                            onEditClick = {
                                expenseViewModel.clearMessages()
                                navController.navigate(
                                    ExplitRoute.AddEditExpense(group.groupId, expense.expenseId)
                                )
                            },
                            onDeleteConfirm = {
                                expenseViewModel.deleteExpense(expense, group, activeUser.userId) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }

                composable<ExplitRoute.AddEditExpense> { backStackEntry ->
                    val route = backStackEntry.toRoute<ExplitRoute.AddEditExpense>()
                    val group = groupsUiState.groups.firstOrNull { it.groupId == route.groupId }
                        ?: groupsUiState.selectedGroup
                    val existingExpense = route.expenseId?.let { id ->
                        expenseUiState.allUserExpenses.firstOrNull { it.expenseId == id }
                    }

                    if (group == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        AddEditExpenseScreen(
                            group = group,
                            existingExpense = existingExpense,
                            currentUserId = activeUser.userId,
                            isSaving = expenseUiState.isSaving,
                            errorMessage = expenseUiState.errorMessage,
                            onSaveExpense = { desc, totalCentavos, paidBy, participants, method, customMap, pctMap, category, date ->
                                expenseViewModel.saveExpense(
                                    existingExpense = existingExpense,
                                    group = group,
                                    description = desc,
                                    totalAmountCentavos = totalCentavos,
                                    paidBy = paidBy,
                                    participants = participants,
                                    splittingMethod = method,
                                    customCentavosInputs = customMap,
                                    percentageBpsInputs = pctMap,
                                    category = category,
                                    expenseDate = date,
                                    currentUserId = activeUser.userId,
                                    onSaved = { navController.popBackStack() }
                                )
                            },
                            onCancel = { navController.popBackStack() }
                        )
                    }
                }

                composable<ExplitRoute.Activity> {
                    ActivityScreen(
                        expenses = expenseUiState.allUserExpenses,
                        groups = groupsUiState.groups,
                        currentUserId = activeUser.userId,
                        isLoading = expenseUiState.isLoading,
                        onExpenseClick = { groupId, expenseId ->
                            navController.navigate(ExplitRoute.ExpenseDetail(groupId, expenseId))
                        }
                    )
                }

                composable<ExplitRoute.Profile> {
                    ProfileScreen(
                        uiState = authUiState,
                        onLogoutClick = authViewModel::logout
                    )
                }

                composable<ExplitRoute.Notifications> {
                    NotificationsScreen(
                        uiState = notificationUiState,
                        onNotificationClick = { notification ->
                            if (!notification.isRead) {
                                notificationViewModel.markAsRead(notification.notificationId)
                            }
                            if (notification.groupId.isNotBlank()) {
                                navController.navigate(ExplitRoute.GroupDetail(notification.groupId))
                            }
                        },
                        onMarkAllRead = notificationViewModel::markAllAsRead
                    )
                }
            }
        }
    }
}