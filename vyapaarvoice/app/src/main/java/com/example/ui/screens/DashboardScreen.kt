package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerCredit
import com.example.data.model.DashboardMetrics
import com.example.data.model.InventoryProduct
import com.example.data.model.TransactionRecord
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LowStockBanner
import com.example.ui.components.SalesTrendChartCard
import com.example.ui.components.SalesVsExpensesChartCard
import com.example.ui.components.SampleDataChip
import com.example.ui.components.TransactionItemCard
import com.example.ui.components.formatInr
import com.example.ui.theme.CreditViolet
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.MintTeal
import com.example.ui.theme.NavyCardBorder
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun DashboardScreen(
    shopName: String,
    metrics: DashboardMetrics,
    transactionsState: UiState<List<TransactionRecord>>,
    productsState: UiState<List<InventoryProduct>>,
    customersState: UiState<List<CustomerCredit>>,
    isBusy: Boolean,
    onNavigateToVoice: () -> Unit,
    onNavigateToSalesExpenses: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToCustomers: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onSpeakSummary: () -> Unit,
    onLoadSampleData: () -> Unit
) {
    val isLoading = transactionsState is UiState.Loading &&
        productsState is UiState.Loading &&
        customersState is UiState.Loading

    val hasAnyError = listOf(transactionsState, productsState, customersState)
        .filterIsInstance<UiState.Error>()
        .firstOrNull()

    val isEmptyStore = (transactionsState as? UiState.Success)?.data.isNullOrEmpty() &&
        (productsState as? UiState.Success)?.data.isNullOrEmpty() &&
        (customersState as? UiState.Success)?.data.isNullOrEmpty()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Greeting & Voice Quick CTA
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f)),
                    colors = CardDefaults.cardColors(containerColor = NavySurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(DeepViolet.copy(alpha = 0.45f), NavyElevated, TealAccent.copy(alpha = 0.18f))
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Namaste, $shopName",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Live VyapaarVoice Ledger & Analytics",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MintTeal
                                    )
                                }
                                IconButton(
                                    onClick = onSpeakSummary,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(NavySurface.copy(alpha = 0.8f))
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Read daily summary aloud",
                                        tint = CyanGlow
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onNavigateToVoice,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanGlow,
                                        contentColor = NavyVoid
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_voice_cta")
                                ) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Speak Command", fontWeight = FontWeight.Bold)
                                }
                                if (isEmptyStore) {
                                    OutlinedButton(
                                        onClick = onLoadSampleData,
                                        enabled = !isBusy,
                                        border = BorderStroke(1.dp, MintTeal.copy(alpha = 0.6f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MintTeal),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("load_demo_data_button")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Load Demo")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CyanGlow)
                    }
                }
            }

            if (hasAnyError != null) {
                item {
                    Surface(
                        color = ExpenseCoral.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ExpenseCoral.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = hasAnyError.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ExpenseCoral,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Low-stock banner
            item {
                LowStockBanner(
                    count = metrics.lowStockProducts.size,
                    onClick = onNavigateToInventory
                )
            }

            // 6 Core KPI Cards in 2-column grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Today's Sales",
                            value = formatInr(metrics.todaySales),
                            subtitle = "Cash & counter income",
                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                            accentColor = ProfitEmerald,
                            onClick = onNavigateToSalesExpenses,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_today_sales")
                        )
                        KpiMetricCard(
                            title = "Today's Expenses",
                            value = formatInr(metrics.todayExpenses),
                            subtitle = "Outflows recorded today",
                            icon = Icons.AutoMirrored.Rounded.TrendingDown,
                            accentColor = ExpenseCoral,
                            onClick = onNavigateToSalesExpenses,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_today_expenses")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Estimated Profit",
                            value = formatInr(metrics.estimatedProfit),
                            subtitle = if (metrics.estimatedProfit >= 0) "Net positive today" else "Expenses exceed sales",
                            icon = Icons.Rounded.Savings,
                            accentColor = if (metrics.estimatedProfit >= 0) CyanGlow else ExpenseCoral,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_estimated_profit")
                        )
                        KpiMetricCard(
                            title = "Pending Credit",
                            value = formatInr(metrics.totalPendingCredit),
                            subtitle = "${metrics.activeCreditCustomersCount} active accounts",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            accentColor = CreditViolet,
                            onClick = onNavigateToCustomers,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_pending_credit")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Inventory SKUs",
                            value = "${metrics.totalProductsCount}",
                            subtitle = "Tracked products",
                            icon = Icons.Rounded.Inventory2,
                            accentColor = TealAccent,
                            onClick = onNavigateToInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_total_products")
                        )
                        KpiMetricCard(
                            title = "Low-Stock Alerts",
                            value = "${metrics.lowStockProducts.size}",
                            subtitle = if (metrics.lowStockProducts.isEmpty()) "All levels healthy" else "Needs restocking",
                            icon = Icons.Rounded.WarningAmber,
                            accentColor = if (metrics.lowStockProducts.isEmpty()) ProfitEmerald else WarningAmber,
                            onClick = onNavigateToInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_low_stock")
                        )
                    }
                }
            }

            // Charts driven by stored transactions
            item {
                SalesTrendChartCard(points = metrics.sevenDayChart)
            }
            item {
                SalesVsExpensesChartCard(points = metrics.sevenDayChart)
            }

            // Recent Transactions
            item {
                SectionHeader(
                    title = "Recent Transactions",
                    actionLabel = "View All",
                    onAction = onNavigateToHistory
                )
            }

            if (metrics.recentTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Mic,
                        title = "No transactions yet",
                        subtitle = "Tap Speak Command to log your first sale, expense, or customer udhaar.",
                        actionLabel = "Open Voice Assistant",
                        onAction = onNavigateToVoice
                    )
                }
            } else {
                items(metrics.recentTransactions.size) { index ->
                    TransactionItemCard(
                        tx = metrics.recentTransactions[index],
                        showFullMetadata = false
                    )
                }
            }

            // Inventory Overview
            item {
                SectionHeader(
                    title = "Inventory Overview",
                    actionLabel = "Manage",
                    onAction = onNavigateToInventory
                )
            }
            item {
                InventoryOverviewCard(
                    products = (productsState as? UiState.Success)?.data ?: emptyList(),
                    lowStockProducts = metrics.lowStockProducts,
                    onClick = onNavigateToInventory
                )
            }

            // Customer Credit Overview
            item {
                SectionHeader(
                    title = "Customer Credit Overview",
                    actionLabel = "Ledger",
                    onAction = onNavigateToCustomers
                )
            }
            item {
                CustomerOverviewCard(
                    customers = metrics.topCustomers,
                    onClick = onNavigateToCustomers
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        TextButton(onClick = onAction) {
            Text(actionLabel, color = CyanGlow)
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = CyanGlow,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun InventoryOverviewCard(
    products: List<InventoryProduct>,
    lowStockProducts: List<InventoryProduct>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (products.isEmpty()) {
                Text(
                    text = "No inventory products added yet. Tap Manage to add items.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                val preview = (lowStockProducts + products).distinctBy { it.id }.take(4)
                preview.forEach { prod ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (prod.sampleData) SampleDataChip()
                        }
                        Surface(
                            color = if (prod.lowStock()) WarningAmber.copy(alpha = 0.16f) else TealAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${prod.quantity} ${prod.unit}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (prod.lowStock()) WarningAmber else MintTeal,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerOverviewCard(
    customers: List<CustomerCredit>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (customers.isEmpty()) {
                Text(
                    text = "No pending customer credits recorded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                customers.forEach { cust ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = cust.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (cust.sampleData) SampleDataChip()
                        }
                        Text(
                            text = formatInr(cust.pendingBalance),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (cust.pendingBalance > 0) CreditViolet else ProfitEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
