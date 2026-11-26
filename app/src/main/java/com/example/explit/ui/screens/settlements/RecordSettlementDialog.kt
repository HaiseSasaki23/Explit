package com.example.explit.ui.screens.settlements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.PaymentMethod
import com.example.explit.utils.CurrencyFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordSettlementDialog(
    group: Group,
    currentUserId: String,
    initialReceiverId: String?,
    initialAmountCentavos: Long?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirmRecord: (
        receiverId: String,
        amountCentavos: Long,
        paymentMethod: PaymentMethod,
        referenceNote: String
    ) -> Unit
) {
    val otherMembers = group.orderedMembers().filter { it.userId != currentUserId }
    var selectedReceiverId by rememberSaveable {
        mutableStateOf(
            initialReceiverId?.takeIf { id -> otherMembers.any { it.userId == id } }
                ?: otherMembers.firstOrNull()?.userId
                ?: ""
        )
    }
    var amountText by rememberSaveable {
        mutableStateOf(
            if (initialAmountCentavos != null && initialAmountCentavos > 0L) {
                String.format(Locale.US, "%.2f", initialAmountCentavos / 100.0)
            } else {
                ""
            }
        )
    }
    var selectedMethod by rememberSaveable { mutableStateOf(PaymentMethod.GCASH) }
    var referenceNote by rememberSaveable { mutableStateOf("") }

    val parsedAmountCentavos = CurrencyFormatter.parseToCentavos(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Record Settlement Payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Log a payment you made. Your groupmate will confirm receipt to update balances.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Recipient Selector
                Text("Pay To", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    otherMembers.forEach { member ->
                        FilterChip(
                            selected = selectedReceiverId == member.userId,
                            onClick = { selectedReceiverId = member.userId },
                            label = { Text(member.fullName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₱) *") },
                    prefix = { Text("₱") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                // Payment Method Selector
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = referenceNote,
                    onValueChange = { referenceNote = it },
                    label = { Text("Reference No. / Note (Optional)") },
                    placeholder = { Text("e.g., GCash Ref #1234 or Paid in class") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmRecord(
                        selectedReceiverId,
                        parsedAmountCentavos,
                        selectedMethod,
                        referenceNote
                    )
                },
                enabled = !isSubmitting && selectedReceiverId.isNotEmpty() && parsedAmountCentavos > 0L
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Submit Payment")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        }
    )
}