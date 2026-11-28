package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.VoiceLanguage
import com.example.domain.ParsedTransactionDraft
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.TransactionItemCard
import com.example.ui.components.formatInr
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.NavyBase
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SalesExpensesScreen(
    transactionsState: UiState<List<TransactionRecord>>,
    onSaveTransaction: (ParsedTransactionDraft) -> Unit,
    onDeleteTransaction: (String) -> Unit
) {
    var filter by remember { mutableStateOf("ALL") } // ALL, SALE, EXPENSE
    var showAddDialog by remember { mutableStateOf(false) }

    val allTxs = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val salesAndExpenses = allTxs.filter {
        it.transactionType() == TransactionType.SALE || it.transactionType() == TransactionType.EXPENSE
    }
    val totalSales = salesAndExpenses.filter { it.transactionType() == TransactionType.SALE }.sumOf { it.amount }
    val totalExpenses = salesAndExpenses.filter { it.transactionType() == TransactionType.EXPENSE }.sumOf { it.amount }

    val filtered = when (filter) {
        "SALE" -> salesAndExpenses.filter { it.transactionType() == TransactionType.SALE }
        "EXPENSE" -> salesAndExpenses.filter { it.transactionType() == TransactionType.EXPENSE }
        else -> salesAndExpenses
    }

    if (showAddDialog) {
        AddSaleExpenseDialog(
            onDismiss = { showAddDialog = false },
            onSave = { draft ->
                onSaveTransaction(draft)
                showAddDialog = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = CyanGlow,
                contentColor = NavyVoid,
                modifier = Modifier.testTag("add_sale_expense_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Sale or Expense")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Total Sales",
                            value = formatInr(totalSales),
                            subtitle = "${salesAndExpenses.count { it.transactionType() == TransactionType.SALE }} entries",
                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                            accentColor = ProfitEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Total Expenses",
                            value = formatInr(totalExpenses),
                            subtitle = "${salesAndExpenses.count { it.transactionType() == TransactionType.EXPENSE }} entries",
                            icon = Icons.AutoMirrored.Rounded.TrendingDown,
                            accentColor = ExpenseCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("ALL" to "All", "SALE" to "Sales", "EXPENSE" to "Expenses").forEach { (key, label) ->
                            FilterChip(
                                selected = filter == key,
                                onClick = { filter = key },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepViolet,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            title = "No sales or expenses yet",
                            subtitle = "Tap + to record a sale or expense manually, or use the Voice Assistant.",
                            actionLabel = "Add Entry",
                            onAction = { showAddDialog = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionItemCard(
                            tx = tx,
                            onDelete = { onDeleteTransaction(tx.id) }
                        )
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun AddSaleExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (ParsedTransactionDraft) -> Unit
) {
    var type by remember { mutableStateOf(TransactionType.SALE) }
    var partyOrProduct by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("pcs") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurface,
        title = { Text("Add Sale or Expense", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TransactionType.SALE, TransactionType.EXPENSE).forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepViolet,
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = partyOrProduct,
                    onValueChange = { partyOrProduct = it },
                    label = { Text(if (type == TransactionType.SALE) "Product Name" else "Expense Category / Item") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == TransactionType.SALE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text("Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = ExpenseCoral, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (partyOrProduct.isBlank()) {
                        error = "Name is required."
                        return@Button
                    }
                    if (amt == null || amt <= 0.0) {
                        error = "Enter a valid amount greater than ₹0."
                        return@Button
                    }
                    val qty = if (type == TransactionType.SALE) (quantityText.toLongOrNull() ?: 0L).coerceAtLeast(0L) else 0L
                    onSave(
                        ParsedTransactionDraft(
                            type = type,
                            partyOrProduct = partyOrProduct.trim(),
                            quantity = qty,
                            unit = if (type == TransactionType.SALE) unit.trim() else "",
                            amount = amt,
                            description = description.trim().ifBlank { "${type.label}: ${partyOrProduct.trim()}" },
                            language = VoiceLanguage.ENGLISH
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyVoid)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
