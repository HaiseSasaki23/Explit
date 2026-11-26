package com.example.explit.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.ExpenseCategory
import com.example.explit.domain.model.Group
import com.example.explit.ui.theme.NegativeBalanceDark
import com.example.explit.ui.theme.NegativeBalanceLight
import com.example.explit.ui.theme.PositiveBalanceDark
import com.example.explit.ui.theme.PositiveBalanceLight
import com.example.explit.utils.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NetBalanceText(
    netCentavos: Long,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    showPlusSign: Boolean = true
) {
    val isDark = isSystemInDarkTheme()
    val color = when {
        netCentavos > 0L -> if (isDark) PositiveBalanceDark else PositiveBalanceLight
        netCentavos < 0L -> if (isDark) NegativeBalanceDark else NegativeBalanceLight
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Text(
        text = CurrencyFormatter.formatCentavos(netCentavos, showPlusSign = showPlusSign),
        style = style,
        fontWeight = FontWeight.Bold,
        color = color
    )
}

@Composable
fun ExpenseListItem(
    expense: Expense,
    group: Group?,
    currentUserId: String,
    showGroupBadge: Boolean = false,
    onClick: () -> Unit
) {
    val payerName = if (expense.paidBy == currentUserId) {
        "You"
    } else {
        group?.membersMap?.get(expense.paidBy)?.fullName ?: "Member"
    }
    val category = ExpenseCategory.fromValue(expense.category)
    val dateLabel = (expense.expenseDate ?: expense.createdAt)?.toDate()?.let { date ->
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(date)
    } ?: "Today"

    // Calculate current user's personal impact on this expense
    val paidByMe = if (expense.paidBy == currentUserId) expense.totalAmountCentavos else 0L
    val myShare = expense.individualShares[currentUserId] ?: 0L
    val myImpact = paidByMe - myShare

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = expense.description,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = CurrencyFormatter.formatCentavos(expense.totalAmountCentavos),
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
                    text = "Paid by $payerName • $dateLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (myImpact != 0L) {
                    Text(
                        text = if (myImpact > 0L) {
                            "Lent ${CurrencyFormatter.formatCentavos(myImpact)}"
                        } else {
                            "Owe ${CurrencyFormatter.formatCentavos(-myImpact)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (myImpact > 0L) {
                            if (isSystemInDarkTheme()) PositiveBalanceDark else PositiveBalanceLight
                        } else {
                            if (isSystemInDarkTheme()) NegativeBalanceDark else NegativeBalanceLight
                        }
                    )
                } else {
                    Text(
                        text = "Not involved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onClick,
                    label = { Text(category.label, style = MaterialTheme.typography.labelSmall) }
                )
                if (showGroupBadge && group != null) {
                    AssistChip(
                        onClick = onClick,
                        label = { Text(group.groupName, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}