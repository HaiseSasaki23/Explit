package com.example.explit.ui.screens.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.explit.domain.model.Group
import com.example.explit.ui.components.ExpenseListItem
import com.example.explit.ui.components.NetBalanceText
import com.example.explit.ui.screens.expenses.ExpenseUiState
import com.example.explit.ui.screens.settlements.SettlementUiState
import com.example.explit.utils.CurrencyFormatter

@Composable
fun DashboardScreen(
    userName: String,
    currentUserId: String,
    groups: List<Group>,
    expenseUiState: ExpenseUiState,
    settlementUiState: SettlementUiState,
    onOpenGroup: (String) -> Unit,
    onOpenExpense: (groupId: String, expenseId: String) -> Unit,
    onViewAllGroups: () -> Unit,
    onViewAllActivity: () -> Unit
) {
    val totalToReceive = expenseUiState.totalOwedToUserCentavos(groups, currentUserId, settlementUiState)
    val totalYouOwe = expenseUiState.totalUserOwesCentavos(groups, currentUserId, settlementUiState)
    val overallNet = totalToReceive - totalYouOwe
    val groupsMap = groups.associateBy { it.groupId }
    val recentExpenses = expenseUiState.allUserExpenses.take(5)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Hi, $userName",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Here is your group expense summary",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Overall Financial Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "OVERALL NET BALANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    NetBalanceText(
                        netCentavos = overallNet,
                        style = MaterialTheme.typography.headlineMedium
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "You Are Owed",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NetBalanceText(
                                netCentavos = totalToReceive,
                                style = MaterialTheme.typography.titleLarge,
                                showPlusSign = false
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "You Owe",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NetBalanceText(
                                netCentavos = -totalYouOwe,
                                style = MaterialTheme.typography.titleLarge,
                                showPlusSign = false
                            )
                        }
                    }
                }
            }
        }

        // Your Groups Quick Overview
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Your Groups (${groups.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onViewAllGroups) {
                    Text("See All")
                }
            }
        }

        if (groups.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "You haven't joined any groups yet. Go to the Groups tab to create or join one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(groups.take(4), key = { it.groupId }) { group ->
                val myNet = expenseUiState.userNetBalanceInGroup(group, currentUserId, settlementUiState)
                val totalSpend = expenseUiState.totalGroupSpendCentavos(group.groupId)

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenGroup(group.groupId) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.groupName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Total group spend: ${CurrencyFormatter.formatCentavos(totalSpend)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        NetBalanceText(netCentavos = myNet)
                    }
                }
            }
        }

        // Recent Expenses Section
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Recent Expenses",
                    style = MaterialTheme.typography.titleMedium
                )
                if (expenseUiState.allUserExpenses.isNotEmpty()) {
                    TextButton(onClick = onViewAllActivity) {
                        Text("View All")
                    }
                }
            }
        }

        if (recentExpenses.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No expenses logged yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(recentExpenses, key = { it.expenseId }) { expense ->
                ExpenseListItem(
                    expense = expense,
                    group = groupsMap[expense.groupId],
                    currentUserId = currentUserId,
                    showGroupBadge = true,
                    onClick = { onOpenExpense(expense.groupId, expense.expenseId) }
                )
            }
        }
    }
}