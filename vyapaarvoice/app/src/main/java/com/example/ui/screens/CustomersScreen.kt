package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerCredit
import com.example.data.model.TransactionRecord
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SampleDataChip
import com.example.ui.components.TransactionItemCard
import com.example.ui.components.formatInr
import com.example.ui.theme.CreditViolet
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.NavyCardBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CustomersScreen(
    customersState: UiState<List<CustomerCredit>>,
    transactionsState: UiState<List<TransactionRecord>>,
    onUpsertCustomer: (CustomerCredit) -> Unit,
    onRecordCreditAction: (customerName: String, amount: Double, isPayment: Boolean, description: String) -> Unit,
    onDeleteCustomer: (String) -> Unit
) {
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var creditActionTarget by remember { mutableStateOf<Pair<CustomerCredit, Boolean>?>(null) } // customer, isPayment
    var selectedCustomerForHistory by remember { mutableStateOf<CustomerCredit?>(null) }

    val customers = (customersState as? UiState.Success)?.data ?: emptyList()
    val allTxs = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val totalPending = customers.sumOf { it.pendingBalance }

    if (showAddCustomerDialog) {
        AddCustomerDialog(
            onDismiss = { showAddCustomerDialog = false },
            onSave = { cust ->
                onUpsertCustomer(cust)
                showAddCustomerDialog = false
            }
        )
    }

    creditActionTarget?.let { (customer, isPayment) ->
        CustomerCreditActionDialog(
            customer = customer,
            isPayment = isPayment,
            onDismiss = { creditActionTarget = null },
            onSubmit = { amount, note ->
                onRecordCreditAction(customer.name, amount, isPayment, note)
                creditActionTarget = null
            }
        )
    }

    selectedCustomerForHistory?.let { customer ->
        val history = allTxs.filter {
            it.customerName.equals(customer.name, ignoreCase = true) ||
                it.partyOrProduct.equals(customer.name, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { selectedCustomerForHistory = null },
            containerColor = NavySurface,
            title = {
                Column {
                    Text(customer.name, color = TextPrimary)
                    Text(
                        "Pending Balance: ${formatInr(customer.pendingBalance)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreditViolet
                    )
                }
            },
            text = {
                if (history.isEmpty()) {
                    Text(
                        "No ledger entries recorded for ${customer.name} yet.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(280.dp)
                    ) {
                        items(history, key = { it.id }) { tx ->
                            TransactionItemCard(tx = tx, showFullMetadata = false)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedCustomerForHistory = null }) {
                    Text("Close", color = CyanGlow)
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddCustomerDialog = true },
                containerColor = CyanGlow,
                contentColor = NavyVoid,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add Customer")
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
                    KpiMetricCard(
                        title = "Total Pending Customer Payments",
                        value = formatInr(totalPending),
                        subtitle = "${customers.count { it.pendingBalance > 0 }} customers with balance due",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = CreditViolet
                    )
                }

                if (customers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No customer credit accounts",
                            subtitle = "Add a customer or say \"Add 500 rupees pending payment for Ramesh\".",
                            actionLabel = "Add Customer",
                            onAction = { showAddCustomerDialog = true }
                        )
                    }
                } else {
                    items(customers, key = { it.id }) { customer ->
                        CustomerCard(
                            customer = customer,
                            onAddUdhaar = { creditActionTarget = customer to false },
                            onRecordPayment = { creditActionTarget = customer to true },
                            onViewHistory = { selectedCustomerForHistory = customer },
                            onDelete = { onDeleteCustomer(customer.id) }
                        )
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun CustomerCard(
    customer: CustomerCredit,
    onAddUdhaar: () -> Unit,
    onRecordPayment: () -> Unit,
    onViewHistory: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onViewHistory),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(customer.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        if (customer.sampleData) SampleDataChip()
                    }
                    if (customer.phone.isNotBlank()) {
                        Text(customer.phone, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    } else {
                        Text("Tap card to view history", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(customer.pendingBalance),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (customer.pendingBalance > 0) CreditViolet else ProfitEmerald
                    )
                    Text(
                        text = if (customer.pendingBalance > 0) "Pending" else "Settled",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete customer", tint = TextSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAddUdhaar,
                    border = BorderStroke(1.dp, DeepViolet),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CreditViolet),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Credit")
                }
                Button(
                    onClick = onRecordPayment,
                    enabled = customer.pendingBalance > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = TealAccent, contentColor = NavyVoid),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Receive Pay")
                }
            }
        }
    }
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (CustomerCredit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var initialBalance by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurface,
        title = { Text("Add Customer", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = initialBalance,
                    onValueChange = { initialBalance = it },
                    label = { Text("Initial Pending Balance (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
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
                    val bal = if (initialBalance.isBlank()) 0.0 else initialBalance.toDoubleOrNull()
                    if (name.isBlank()) {
                        error = "Customer name is required."
                        return@Button
                    }
                    if (bal == null || bal < 0) {
                        error = "Enter a valid non-negative balance."
                        return@Button
                    }
                    onSave(
                        CustomerCredit(
                            name = name.trim(),
                            phone = phone.trim(),
                            pendingBalance = bal,
                            sampleData = false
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

@Composable
private fun CustomerCreditActionDialog(
    customer: CustomerCredit,
    isPayment: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amount: Double, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurface,
        title = {
            Text(
                text = if (isPayment) "Receive Payment - ${customer.name}" else "Add Pending Credit - ${customer.name}",
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current Balance: ${formatInr(customer.pendingBalance)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreditViolet
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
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
                    if (amt == null || amt <= 0.0) {
                        error = "Enter an amount greater than ₹0."
                        return@Button
                    }
                    onSubmit(amt, note.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyVoid)
            ) {
                Text(if (isPayment) "Record Payment" else "Add Credit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
