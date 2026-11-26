package com.example.explit.ui.screens.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.explit.domain.calculator.ExpenseSplitter
import com.example.explit.domain.model.Expense
import com.example.explit.domain.model.ExpenseCategory
import com.example.explit.domain.model.Group
import com.example.explit.domain.model.SplittingMethod
import com.example.explit.utils.CurrencyFormatter
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseScreen(
    group: Group,
    existingExpense: Expense?,
    currentUserId: String,
    isSaving: Boolean,
    errorMessage: String?,
    onSaveExpense: (
        description: String,
        totalAmountCentavos: Long,
        paidBy: String,
        participants: List<String>,
        splittingMethod: SplittingMethod,
        customCentavosInputs: Map<String, Long>,
        percentageBpsInputs: Map<String, Long>,
        category: ExpenseCategory,
        expenseDate: Timestamp
    ) -> Unit,
    onCancel: () -> Unit
) {
    val members = group.orderedMembers()

    var description by rememberSaveable {
        mutableStateOf(existingExpense?.description.orEmpty())
    }
    var amountInput by rememberSaveable {
        mutableStateOf(
            existingExpense?.let {
                String.format(Locale.US, "%.2f", it.totalAmountCentavos / 100.0)
            }.orEmpty()
        )
    }
    var selectedCategory by rememberSaveable {
        mutableStateOf(ExpenseCategory.fromValue(existingExpense?.category))
    }
    var paidBy by rememberSaveable {
        mutableStateOf(existingExpense?.paidBy ?: currentUserId)
    }
    var splittingMethod by rememberSaveable {
        mutableStateOf(SplittingMethod.fromValue(existingExpense?.splittingMethod))
    }
    var expenseDateMillis by rememberSaveable {
        mutableLongStateOf(
            existingExpense?.expenseDate?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    // Selected participants for Equal Split
    val selectedParticipants = remember {
        mutableStateMapOf<String, Boolean>().apply {
            val initialIds = existingExpense?.participants?.toSet() ?: group.memberIds.toSet()
            members.forEach { member ->
                this[member.userId] = member.userId in initialIds
            }
        }
    }

    // Raw text inputs for Custom Amount split (in PHP)
    val customAmountTexts = remember {
        mutableStateMapOf<String, String>().apply {
            members.forEach { member ->
                val savedCentavos = existingExpense?.takeIf {
                    it.splittingMethod == SplittingMethod.CUSTOM.value
                }?.individualShares?.get(member.userId)
                this[member.userId] = if (savedCentavos != null && savedCentavos > 0L) {
                    String.format(Locale.US, "%.2f", savedCentavos / 100.0)
                } else {
                    ""
                }
            }
        }
    }

    // Raw text inputs for Percentage split (e.g., "25" or "33.33")
    val percentageTexts = remember {
        mutableStateMapOf<String, String>().apply {
            members.forEach { member ->
                val savedBps = existingExpense?.takeIf {
                    it.splittingMethod == SplittingMethod.PERCENTAGE.value
                }?.splitInputs?.get(member.userId)
                this[member.userId] = if (savedBps != null && savedBps > 0L) {
                    if (savedBps % 100L == 0L) "${savedBps / 100L}"
                    else String.format(Locale.US, "%.2f", savedBps / 100.0)
                } else {
                    ""
                }
            }
        }
    }

    val totalCentavos = CurrencyFormatter.parseToCentavos(amountInput) ?: 0L

    // Live calculation preview
    val customCentavosMap: Map<String, Long> = members.associate { member ->
        member.userId to (CurrencyFormatter.parseToCentavos(customAmountTexts[member.userId].orEmpty()) ?: 0L)
    }
    val percentageBpsMap: Map<String, Long> = members.associate { member ->
        member.userId to (ExpenseSplitter.parsePercentageToBasisPoints(percentageTexts[member.userId].orEmpty()) ?: 0L)
    }
    val activeEqualParticipants = members.map { it.userId }.filter { selectedParticipants[it] == true }

    val previewResult = when (splittingMethod) {
        SplittingMethod.EQUAL -> ExpenseSplitter.splitEqual(totalCentavos, activeEqualParticipants, paidBy)
        SplittingMethod.CUSTOM -> ExpenseSplitter.splitCustom(totalCentavos, customCentavosMap)
        SplittingMethod.PERCENTAGE -> ExpenseSplitter.splitByPercentage(totalCentavos, percentageBpsMap)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Expense Description *") },
                placeholder = { Text("e.g., Tarpaulin Printing, Grab Ride, Lunch") },
                singleLine = true,
                enabled = !isSaving,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Total Amount (₱) *") },
                placeholder = { Text("0.00") },
                prefix = { Text("₱") },
                singleLine = true,
                enabled = !isSaving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            // Date Selector
            val formattedDate = SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault())
                .format(Date(expenseDateMillis))
            OutlinedButton(
                onClick = { showDatePicker = true },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Expense Date: $formattedDate")
            }

            // Category Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpenseCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.label) }
                        )
                    }
                }
            }

            // Paid By Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Paid By", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    members.forEach { member ->
                        FilterChip(
                            selected = paidBy == member.userId,
                            onClick = { paidBy = member.userId },
                            label = {
                                Text(
                                    if (member.userId == currentUserId) "${member.fullName} (You)"
                                    else member.fullName
                                )
                            }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Splitting Method Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Splitting Method", style = MaterialTheme.typography.titleMedium)

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SplittingMethod.entries.forEachIndexed { index, method ->
                        SegmentedButton(
                            selected = splittingMethod == method,
                            onClick = { splittingMethod = method },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = SplittingMethod.entries.size
                            )
                        ) {
                            Text(
                                text = when (method) {
                                    SplittingMethod.EQUAL -> "Equal"
                                    SplittingMethod.CUSTOM -> "Custom (₱)"
                                    SplittingMethod.PERCENTAGE -> "Percent (%)"
                                },
                                maxLines = 1
                            )
                        }
                    }
                }

                // Split Inputs per Member
                members.forEach { member ->
                    val labelName = if (member.userId == currentUserId) {
                        "${member.fullName} (You)"
                    } else {
                        member.fullName
                    }
                    val computedShare = previewResult.getOrNull()?.get(member.userId) ?: 0L

                    when (splittingMethod) {
                        SplittingMethod.EQUAL -> {
                            val checked = selectedParticipants[member.userId] == true
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedParticipants[member.userId] = !checked
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectedParticipants[member.userId] = it }
                                )
                                Text(
                                    text = labelName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = CurrencyFormatter.formatCentavos(computedShare),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        SplittingMethod.CUSTOM -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = labelName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customAmountTexts[member.userId].orEmpty(),
                                    onValueChange = { customAmountTexts[member.userId] = it },
                                    prefix = { Text("₱") },
                                    placeholder = { Text("0.00") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(135.dp)
                                )
                            }
                        }

                        SplittingMethod.PERCENTAGE -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = labelName, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = "Share: ${CurrencyFormatter.formatCentavos(computedShare)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedTextField(
                                    value = percentageTexts[member.userId].orEmpty(),
                                    onValueChange = { percentageTexts[member.userId] = it },
                                    suffix = { Text("%") },
                                    placeholder = { Text("0") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(115.dp)
                                )
                            }
                        }
                    }
                }

                // Live Validation Status Helper
                when (splittingMethod) {
                    SplittingMethod.CUSTOM -> {
                        val assignedSum = customCentavosMap.values.sum()
                        val diff = totalCentavos - assignedSum
                        Text(
                            text = when {
                                totalCentavos <= 0L -> "Enter a valid total amount above."
                                diff == 0L -> "Exact match: ${CurrencyFormatter.formatCentavos(assignedSum)} assigned."
                                diff > 0L -> "${CurrencyFormatter.formatCentavos(diff)} remaining to assign."
                                else -> "Over-assigned by ${CurrencyFormatter.formatCentavos(-diff)}."
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (diff == 0L && totalCentavos > 0L) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }

                    SplittingMethod.PERCENTAGE -> {
                        val totalBps = percentageBpsMap.values.sum()
                        val remainingBps = ExpenseSplitter.TOTAL_BASIS_POINTS - totalBps
                        Text(
                            text = when {
                                remainingBps == 0L -> "Exact match: 100% assigned."
                                remainingBps > 0L -> "${ExpenseSplitter.formatBasisPoints(remainingBps)} remaining to assign."
                                else -> "Over-assigned by ${ExpenseSplitter.formatBasisPoints(-remainingBps)}."
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (remainingBps == 0L) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }

                    SplittingMethod.EQUAL -> {
                        Text(
                            text = "${activeEqualParticipants.size} participant(s) selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        onSaveExpense(
                            description,
                            totalCentavos,
                            paidBy,
                            activeEqualParticipants,
                            splittingMethod,
                            customCentavosMap,
                            percentageBpsMap,
                            selectedCategory,
                            Timestamp(Date(expenseDateMillis))
                        )
                    },
                    enabled = !isSaving && description.trim().isNotEmpty() && previewResult.isSuccess,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (existingExpense == null) "Save Expense" else "Update Expense")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = expenseDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { expenseDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}