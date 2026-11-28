package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InventoryProduct
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LowStockBanner
import com.example.ui.components.SampleDataChip
import com.example.ui.components.formatInr
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.MintTeal
import com.example.ui.theme.NavyCardBorder
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun InventoryScreen(
    productsState: UiState<List<InventoryProduct>>,
    onUpsertProduct: (InventoryProduct) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var lowStockOnly by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<InventoryProduct?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val lowStockCount = products.count { it.lowStock() }
    val displayed = if (lowStockOnly) products.filter { it.lowStock() } else products

    if (showAddDialog || editingProduct != null) {
        ProductEditorDialog(
            initial = editingProduct,
            onDismiss = {
                showAddDialog = false
                editingProduct = null
            },
            onSave = { product ->
                onUpsertProduct(product)
                showAddDialog = false
                editingProduct = null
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
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Product")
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
                    LowStockBanner(
                        count = lowStockCount,
                        onClick = { lowStockOnly = true }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !lowStockOnly,
                            onClick = { lowStockOnly = false },
                            label = { Text("All (${products.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepViolet,
                                selectedLabelColor = TextPrimary
                            )
                        )
                        FilterChip(
                            selected = lowStockOnly,
                            onClick = { lowStockOnly = true },
                            label = { Text("Low Stock ($lowStockCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarningAmber.copy(alpha = 0.3f),
                                selectedLabelColor = WarningAmber
                            )
                        )
                    }
                }

                if (displayed.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = if (lowStockOnly) "No low-stock products" else "Inventory is empty",
                            subtitle = if (lowStockOnly) "All items are stocked above minimum thresholds." else "Add products with quantity, minimum stock alert level, and selling price.",
                            actionLabel = if (lowStockOnly) "Show All" else "Add Product",
                            onAction = {
                                if (lowStockOnly) lowStockOnly = false else showAddDialog = true
                            }
                        )
                    }
                } else {
                    items(displayed, key = { it.id }) { prod ->
                        ProductCard(
                            product = prod,
                            onIncrement = { onUpsertProduct(prod.copy(quantity = prod.quantity + 1)) },
                            onDecrement = {
                                if (prod.quantity > 0) {
                                    onUpsertProduct(prod.copy(quantity = prod.quantity - 1))
                                }
                            },
                            onEdit = { editingProduct = prod },
                            onDelete = { onDeleteProduct(prod.id) }
                        )
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: InventoryProduct,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isLow = product.lowStock()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, if (isLow) WarningAmber.copy(alpha = 0.65f) else NavyCardBorder)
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
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (product.sampleData) SampleDataChip()
                    }
                    Text(
                        text = "${formatInr(product.sellingPrice)} / ${product.unit} • Min alert: ${product.minStockLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                if (isLow) {
                    Surface(
                        color = WarningAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(14.dp))
                            Text("LOW", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDecrement,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NavyElevated)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease stock", tint = TextPrimary)
                    }
                    Text(
                        text = "${product.quantity} ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isLow) WarningAmber else MintTeal
                    )
                    IconButton(
                        onClick = onIncrement,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TealAccent.copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase stock", tint = CyanGlow)
                    }
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit product", tint = CyanGlow)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete product", tint = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductEditorDialog(
    initial: InventoryProduct?,
    onDismiss: () -> Unit,
    onSave: (InventoryProduct) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var quantityText by remember { mutableStateOf(initial?.quantity?.toString() ?: "") }
    var minStockText by remember { mutableStateOf(initial?.minStockLevel?.toString() ?: "5") }
    var priceText by remember { mutableStateOf(initial?.sellingPrice?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "packets") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurface,
        title = { Text(if (initial == null) "Add Product" else "Edit Product", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it },
                        label = { Text("Min Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Selling Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                if (error != null) {
                    Text(error!!, color = ExpenseCoral, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantityText.toLongOrNull()
                    val min = minStockText.toLongOrNull()
                    val price = priceText.toDoubleOrNull()
                    if (name.isBlank()) {
                        error = "Product name is required."
                        return@Button
                    }
                    if (qty == null || qty < 0) {
                        error = "Enter a valid stock quantity."
                        return@Button
                    }
                    if (min == null || min < 0) {
                        error = "Enter a valid minimum stock level."
                        return@Button
                    }
                    if (price == null || price < 0) {
                        error = "Enter a valid selling price."
                        return@Button
                    }
                    onSave(
                        InventoryProduct(
                            id = initial?.id ?: "",
                            name = name.trim(),
                            quantity = qty,
                            minStockLevel = min,
                            sellingPrice = price,
                            unit = unit.trim().ifBlank { "pcs" },
                            sampleData = initial?.sampleData ?: false
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = NavyVoid)
            ) {
                Text("Save Product")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
