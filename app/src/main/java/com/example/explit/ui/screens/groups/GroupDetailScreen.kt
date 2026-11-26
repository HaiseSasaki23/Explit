package com.example.explit.ui.screens.groups

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.explit.domain.calculator.DebtSimplifier
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.MemberBalance
import com.example.explit.domain.model.MemberSummary
import com.example.explit.domain.model.PaymentMethod
import com.example.explit.domain.model.Settlement
import com.example.explit.domain.model.SettlementStatus
import com.example.explit.domain.model.SuggestedSettlement
import com.example.explit.ui.components.ExpenseListItem
import com.example.explit.ui.components.NetBalanceText
import com.example.explit.ui.screens.settlements.RecordSettlementDialog
import com.example.explit.utils.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun GroupDetailScreen(
    group: Group,
    expenses: List<Expense>,
    memberBalances: List<MemberBalance>,
    settlements: List<Settlement>,
    currentUserId: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onAddExpenseClick: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onRecordSettlement: (
        receiverId: String,
        amountCentavos: Long,
        paymentMethod: PaymentMethod,
        referenceNote: String,
        onDone: () -> Unit
    ) -> Unit,
    onRespondToSettlement: (settlement: Settlement, approve: Boolean) -> Unit,
    onCancelPendingSettlement: (settlement: Settlement) -> Unit,
    onEditGroup: (newName: String, newDescription: String) -> Unit,
    onRegenerateCode: () -> Unit,
    onRemoveMember: (targetUserId: String, targetBalanceCentavos: Long) -> Unit,
    onLeaveGroup: (myBalanceCentavos: Long) -> Unit,
    onDeleteGroup: (allBalancesZero: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val isOwner = group.isOwner(currentUserId)
    val members = group.orderedMembers()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Expenses", "Balances", "Settlements", "Members")

    var showEditGroupDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteGroupDialog by rememberSaveable { mutableStateOf(false) }
    var showLeaveGroupDialog by rememberSaveable { mutableStateOf(false) }
    var memberToRemove by rememberSaveable { mutableStateOf<String?>(null) }

    var showRecordSettlementDialog by rememberSaveable { mutableStateOf(false) }
    var prefillReceiverId by rememberSaveable { mutableStateOf<String?>(null) }
    var prefillAmountCentavos by rememberSaveable { mutableStateOf<Long?>(null) }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val balanceByUserId = memberBalances.associateBy { it.userId }
    val suggestedSettlements = DebtSimplifier.simplifyDebts(memberBalances)

    Column(modifier = Modifier.fillMaxSize()) {
        // Group Header Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = group.groupName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isOwner) {
                        IconButton(onClick = { showEditGroupDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Group")
                        }
                    }
                }

                if (group.description.isNotBlank()) {
                    Text(
                        text = group.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "INVITATION CODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = group.invitationCode,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row {
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(group.invitationCode))
                                onShowMessage("Invite code ${group.invitationCode} copied!")
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Code")
                        }

                        IconButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my Explit group \"${group.groupName}\" using invitation code: ${group.invitationCode}"
                                    )
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Share Group Invite Code")
                                )
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share Code")
                        }

                        if (isOwner) {
                            IconButton(
                                onClick = onRegenerateCode,
                                enabled = !isSubmitting
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Regenerate Code")
                            }
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> ExpensesTabContent(
                expenses = expenses,
                group = group,
                currentUserId = currentUserId,
                onAddExpenseClick = onAddExpenseClick,
                onExpenseClick = onExpenseClick
            )

            1 -> BalancesTabContent(
                expenses = expenses,
                memberBalances = memberBalances,
                currentUserId = currentUserId
            )

            2 -> SettlementsTabContent(
                group = group,
                suggestedSettlements = suggestedSettlements,
                settlements = settlements,
                currentUserId = currentUserId,
                isSubmitting = isSubmitting,
                onOpenRecordDialog = { receiverId, amountCentavos ->
                    prefillReceiverId = receiverId
                    prefillAmountCentavos = amountCentavos
                    showRecordSettlementDialog = true
                },
                onRespondToSettlement = onRespondToSettlement,
                onCancelPendingSettlement = onCancelPendingSettlement
            )

            3 -> MembersTabContent(
                members = members,
                balanceByUserId = balanceByUserId,
                isOwner = isOwner,
                currentUserId = currentUserId,
                isSubmitting = isSubmitting,
                onRequestRemoveMember = { memberToRemove = it },
                onRequestLeaveGroup = { showLeaveGroupDialog = true },
                onRequestDeleteGroup = { showDeleteGroupDialog = true }
            )
        }
    }

    if (showRecordSettlementDialog) {
        RecordSettlementDialog(
            group = group,
            currentUserId = currentUserId,
            initialReceiverId = prefillReceiverId,
            initialAmountCentavos = prefillAmountCentavos,
            isSubmitting = isSubmitting,
            errorMessage = errorMessage,
            onDismiss = { showRecordSettlementDialog = false },
            onConfirmRecord = { receiverId, amountCentavos, method, note ->
                onRecordSettlement(receiverId, amountCentavos, method, note) {
                    showRecordSettlementDialog = false
                }
            }
        )
    }

    if (showEditGroupDialog) {
        var nameInput by rememberSaveable { mutableStateOf(group.groupName) }
        var descInput by rememberSaveable { mutableStateOf(group.description) }

        AlertDialog(
            onDismissRequest = { showEditGroupDialog = false },
            title = { Text("Edit Group Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Description") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditGroupDialog = false
                        onEditGroup(nameInput, descInput)
                    },
                    enabled = nameInput.trim().isNotEmpty()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditGroupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (memberToRemove != null) {
        val targetId = memberToRemove!!
        val targetMember = group.membersMap[targetId]
        val targetBalance = balanceByUserId[targetId]?.netBalanceCentavos ?: 0L

        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            title = { Text("Remove Member?") },
            text = {
                Text(
                    "Remove ${targetMember?.fullName ?: "this member"} from ${group.groupName}? " +
                            "Their current balance is ${CurrencyFormatter.formatCentavos(targetBalance)} (must be ₱0.00)."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        memberToRemove = null
                        onRemoveMember(targetId, targetBalance)
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLeaveGroupDialog) {
        val myBalance = balanceByUserId[currentUserId]?.netBalanceCentavos ?: 0L
        AlertDialog(
            onDismissRequest = { showLeaveGroupDialog = false },
            title = { Text("Leave ${group.groupName}?") },
            text = {
                Text(
                    "Your current net balance is ${CurrencyFormatter.formatCentavos(myBalance)}. " +
                            "You can only leave once your balance is ₱0.00."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveGroupDialog = false
                        onLeaveGroup(myBalance)
                    }
                ) {
                    Text("Leave Group", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveGroupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteGroupDialog) {
        val allZero = memberBalances.all { it.netBalanceCentavos == 0L }
        AlertDialog(
            onDismissRequest = { showDeleteGroupDialog = false },
            title = { Text("Delete \"${group.groupName}\"?") },
            text = {
                Text(
                    "This permanently deletes the group and deactivates its invitation code. " +
                            "All members must have a ₱0.00 net balance."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteGroupDialog = false
                        onDeleteGroup(allZero)
                    }
                ) {
                    Text("Delete Group", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteGroupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ExpensesTabContent(
    expenses: List<Expense>,
    group: Group,
    currentUserId: String,
    onAddExpenseClick: () -> Unit,
    onExpenseClick: (Expense) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(
                onClick = onAddExpenseClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Expense")
            }
        }

        if (expenses.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No expenses in this group yet. Tap \"Add Expense\" to log the first one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(expenses, key = { it.expenseId }) { expense ->
                ExpenseListItem(
                    expense = expense,
                    group = group,
                    currentUserId = currentUserId,
                    showGroupBadge = false,
                    onClick = { onExpenseClick(expense) }
                )
            }
        }
    }
}

@Composable
private fun BalancesTabContent(
    expenses: List<Expense>,
    memberBalances: List<MemberBalance>,
    currentUserId: String
) {
    val totalSpend = expenses.sumOf { it.totalAmountCentavos }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "TOTAL GROUP EXPENSES",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "${expenses.size} recorded ${if (expenses.size == 1) "expense" else "expenses"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatCentavos(totalSpend),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        items(memberBalances, key = { it.userId }) { balance ->
            val statusLabel = when {
                balance.netBalanceCentavos > 0L -> "Should receive"
                balance.netBalanceCentavos < 0L -> "Owes group"
                else -> "Settled"
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (balance.userId == currentUserId) {
                                "${balance.fullName} (You)"
                            } else {
                                balance.fullName
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        NetBalanceText(netCentavos = balance.netBalanceCentavos)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Paid: ${CurrencyFormatter.formatCentavos(balance.totalPaidCentavos)}  •  Share: ${CurrencyFormatter.formatCentavos(balance.totalShareCentavos)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettlementsTabContent(
    group: Group,
    suggestedSettlements: List<SuggestedSettlement>,
    settlements: List<Settlement>,
    currentUserId: String,
    isSubmitting: Boolean,
    onOpenRecordDialog: (receiverId: String?, amountCentavos: Long?) -> Unit,
    onRespondToSettlement: (settlement: Settlement, approve: Boolean) -> Unit,
    onCancelPendingSettlement: (settlement: Settlement) -> Unit
) {
    val pendingSettlements = settlements.filter { it.parsedStatus == SettlementStatus.PENDING }
    val historySettlements = settlements.filter { it.parsedStatus != SettlementStatus.PENDING }
    val hasOtherMembers = group.memberIds.size > 1

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (hasOtherMembers) {
            item {
                Button(
                    onClick = { onOpenRecordDialog(null, null) },
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record a Payment")
                }
            }
        }

        item {
            Text(
                text = "Suggested Settlements (${suggestedSettlements.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (suggestedSettlements.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "All group balances are settled to ₱0.00!",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(suggestedSettlements) { suggestion ->
                val isCurrentUserPayer = suggestion.payerId == currentUserId
                val payerLabel = if (isCurrentUserPayer) "You" else suggestion.payerName
                val receiverLabel = if (suggestion.receiverId == currentUserId) "You" else suggestion.receiverName

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = payerLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "pays",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = receiverLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = CurrencyFormatter.formatCentavos(suggestion.amountCentavos),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (isCurrentUserPayer) {
                            FilledTonalButton(
                                onClick = {
                                    onOpenRecordDialog(suggestion.receiverId, suggestion.amountCentavos)
                                },
                                enabled = !isSubmitting
                            ) {
                                Text("Settle Up")
                            }
                        }
                    }
                }
            }
        }

        if (pendingSettlements.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pending Confirmations (${pendingSettlements.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            items(pendingSettlements, key = { it.settlementId }) { settlement ->
                val payerName = if (settlement.payerId == currentUserId) "You"
                else group.membersMap[settlement.payerId]?.fullName ?: "Member"
                val receiverName = if (settlement.receiverId == currentUserId) "You"
                else group.membersMap[settlement.receiverId]?.fullName ?: "Member"
                val isReceiver = settlement.receiverId == currentUserId
                val isPayer = settlement.payerId == currentUserId

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$payerName → $receiverName",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = CurrencyFormatter.formatCentavos(settlement.amountCentavos),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Via ${settlement.parsedPaymentMethod.label}" +
                                    if (settlement.referenceNote.isNotBlank()) " • ${settlement.referenceNote}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isReceiver) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onRespondToSettlement(settlement, true) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Confirm Receipt")
                                }
                                OutlinedButton(
                                    onClick = { onRespondToSettlement(settlement, false) },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reject")
                                }
                            }
                        } else if (isPayer) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Awaiting $receiverName's confirmation",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { onCancelPendingSettlement(settlement) },
                                    enabled = !isSubmitting
                                ) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        } else {
                            Text(
                                text = "Awaiting $receiverName's confirmation",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Settlement History (${historySettlements.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (historySettlements.isEmpty()) {
            item {
                Text(
                    text = "No completed or rejected settlements yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(historySettlements, key = { it.settlementId }) { settlement ->
                val payerName = if (settlement.payerId == currentUserId) "You"
                else group.membersMap[settlement.payerId]?.fullName ?: "Member"
                val receiverName = if (settlement.receiverId == currentUserId) "You"
                else group.membersMap[settlement.receiverId]?.fullName ?: "Member"
                val dateLabel = (settlement.confirmedAt ?: settlement.createdAt)?.toDate()?.let { date ->
                    SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(date)
                } ?: "Recently"

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$payerName paid $receiverName",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = CurrencyFormatter.formatCentavos(settlement.amountCentavos),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${settlement.parsedPaymentMethod.label} • $dateLabel" +
                                        if (settlement.referenceNote.isNotBlank()) " • ${settlement.referenceNote}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        text = settlement.parsedStatus.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MembersTabContent(
    members: List<MemberSummary>,
    balanceByUserId: Map<String, MemberBalance>,
    isOwner: Boolean,
    currentUserId: String,
    isSubmitting: Boolean,
    onRequestRemoveMember: (String) -> Unit,
    onRequestLeaveGroup: () -> Unit,
    onRequestDeleteGroup: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Group Members (${members.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(members, key = { it.userId }) { member ->
            val netBalance = balanceByUserId[member.userId]?.netBalanceCentavos ?: 0L
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    val initials = member.fullName
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercase() }
                        .ifEmpty { "M" }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (member.userId == currentUserId) {
                                "${member.fullName} (You)"
                            } else {
                                member.fullName
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Net: ${CurrencyFormatter.formatCentavos(netBalance, showPlusSign = true)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AssistChip(
                        onClick = {},
                        label = { Text(if (member.isOwner) "Owner" else "Member") }
                    )

                    if (isOwner && !member.isOwner) {
                        IconButton(
                            onClick = { onRequestRemoveMember(member.userId) },
                            enabled = !isSubmitting
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonRemove,
                                contentDescription = "Remove ${member.fullName}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            if (isOwner) {
                OutlinedButton(
                    onClick = onRequestDeleteGroup,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Group")
                }
            } else {
                OutlinedButton(
                    onClick = onRequestLeaveGroup,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Leave Group")
                }
            }
        }
    }
}