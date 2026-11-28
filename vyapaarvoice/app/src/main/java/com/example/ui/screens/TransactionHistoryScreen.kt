package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.NavyCardBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TransactionHistoryScreen(
    transactionsState: UiState<List<TransactionRecord>>,
    onDeleteTransaction: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<TransactionType?>(null) }

    val allTxs = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val filtered = allTxs.filter { tx ->
        val matchesType = selectedType == null || tx.transactionType() == selectedType
        val q = searchQuery.trim().lowercase()
        val matchesQuery = q.isEmpty() ||
            tx.partyOrProduct.lowercase().contains(q) ||
            tx.description.lowercase().contains(q) ||
            tx.customerName.lowercase().contains(q) ||
            tx.id.lowercase().contains(q)
        matchesType && matchesQuery
    }

    Box(
        modifier = Modifier.fillMaxSize(),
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search product, customer, ID, or note...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = CyanGlow) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = NavyCardBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        label = { Text("All (${allTxs.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepViolet,
                            selectedLabelColor = TextPrimary
                        )
                    )
                    TransactionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepViolet,
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = "${filtered.size} transaction${if (filtered.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "No matching transactions",
                        subtitle = "Transactions saved via Voice Assistant or manual entry will appear here with unique IDs and timestamps."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    TransactionItemCard(
                        tx = tx,
                        onDelete = { onDeleteTransaction(tx.id) },
                        showFullMetadata = true
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
