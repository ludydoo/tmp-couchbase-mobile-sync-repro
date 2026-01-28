package com.example.syncrepo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Self-contained component that manages its own:
 * - Couchbase Lite database (via ViewModel)
 * - OrderDocument with LWW merge semantics
 * - Replicator to Sync Gateway
 * - UI for order item mutations
 */
@Composable
fun SyncInstance(
    instanceId: String,
    syncGatewayUrl: String,
    modifier: Modifier = Modifier
) {
    val viewModel: SyncInstanceViewModel = viewModel(
        key = "sync-instance-$instanceId",
        factory = SyncInstanceViewModel.Factory(
            instanceId = instanceId,
            syncGatewayUrl = syncGatewayUrl
        )
    )

    val uiState by viewModel.uiState.collectAsState()

    SyncInstanceContent(
        instanceId = instanceId,
        uiState = uiState,
        onToggleReplicator = { viewModel.toggleReplicator() },
        onAddItem = { name, qty -> viewModel.addItem(name, qty) },
        onUpdateQuantity = { id, qty -> viewModel.updateItemQuantity(id, qty) },
        onDeleteItem = { id -> viewModel.deleteItem(id) },
        modifier = modifier
    )
}

@Composable
private fun SyncInstanceContent(
    instanceId: String,
    uiState: SyncInstanceUiState,
    onToggleReplicator: () -> Unit,
    onAddItem: (String, Int) -> Unit,
    onUpdateQuantity: (String, Int) -> Unit,
    onDeleteItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            // Header with replicator controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Instance $instanceId",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.replicatorStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            uiState.replicatorStatus.contains("Idle") -> Color(0xFF4CAF50)
                            uiState.replicatorStatus.contains("Syncing") -> Color(0xFF2196F3)
                            uiState.replicatorStatus.contains("Connecting") -> Color(0xFFFF9800)
                            else -> Color.Gray
                        }
                    )
                }

                Button(
                    onClick = onToggleReplicator,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isReplicatorRunning) Color(0xFFE53935) else Color(0xFF4CAF50)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (uiState.isReplicatorRunning) "Stop" else "Start",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            // Order items list
            Text(
                text = "Order Items (${uiState.order.activeItems.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
                    .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                if (uiState.order.activeItems.isEmpty()) {
                    Text(
                        text = "(no items)",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        uiState.order.activeItems.forEach { item ->
                            OrderItemRow(
                                item = item,
                                onUpdateQuantity = { qty -> onUpdateQuantity(item.id, qty) },
                                onDelete = { onDeleteItem(item.id) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick add buttons
            AddItemButtons(onAddItem = onAddItem)

            // Error display
            uiState.lastError?.let { error ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = error,
                    color = Color.Red,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun OrderItemRow(
    item: OrderItem,
    onUpdateQuantity: (Int) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Item name and ID
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "#${item.id}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray
            )
        }

        // Quantity controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { if (item.quantity > 1) onUpdateQuantity(item.quantity - 1) },
                modifier = Modifier.size(28.dp)
            ) {
                Text("-", fontWeight = FontWeight.Bold)
            }

            Text(
                text = "${item.quantity}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            IconButton(
                onClick = { onUpdateQuantity(item.quantity + 1) },
                modifier = Modifier.size(28.dp)
            ) {
                Text("+", fontWeight = FontWeight.Bold)
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(28.dp)
            ) {
                Text("×", color = Color.Red, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddItemButtons(onAddItem: (String, Int) -> Unit) {
    val items = listOf("Apple", "Banana", "Orange")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { name ->
            Button(
                onClick = { onAddItem(name, 1) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (name) {
                        "Apple" -> Color(0xFFE53935)
                        "Banana" -> Color(0xFFFFEB3B)
                        "Orange" -> Color(0xFFFF9800)
                        else -> Color.Gray
                    },
                    contentColor = if (name == "Banana") Color.Black else Color.White
                )
            ) {
                Text("+$name", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
