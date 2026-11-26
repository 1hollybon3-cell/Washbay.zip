package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.InventoryChangeType
import com.example.data.InventoryItem
import com.example.data.formatQuantity
import com.example.data.formatTimestampShort
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

@Composable
fun InventoryScreen(
  state: ShopDashboardState,
  onCreateItem: (name: String, unit: String, initialQty: Double, minLevel: Double) -> Unit,
  onUpdateMeta: (itemId: String, name: String, unit: String, minLevel: Double) -> Unit,
  onAdjustStock: (item: InventoryItem, type: InventoryChangeType, amount: Double, note: String) -> Unit,
  onDeleteItem: (itemId: String) -> Unit,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var editingMeta by remember { mutableStateOf<InventoryItem?>(null) }
  var adjustTarget by remember { mutableStateOf<Pair<InventoryItem, InventoryChangeType>?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Button(
        onClick = { showAddDialog = true },
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("add_inventory_button"),
      ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add Stock Item", fontWeight = FontWeight.Bold)
      }
    }

    if (state.inventory.isEmpty()) {
      item {
        EmptyStateCard(
          title = "No inventory tracked yet",
          message = "Add soap, wax, microfiber towels, and tire shine with minimum levels to get automatic low-stock alerts.",
          icon = Icons.Default.Inventory2,
          actionLabel = "Add First Stock Item",
          onAction = { showAddDialog = true },
        )
      }
    } else {
      items(state.inventory, key = { it.id }) { item ->
        val isLow = item.isLowStock
        DaylightCard(
          borderColor = if (isLow) AmberWarning.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline,
          modifier = Modifier.testTag("inventory_card_${item.id}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = item.name,
                  style = MaterialTheme.typography.titleLarge,
                  color = DeepNavyInk,
                )
                StatusPill(
                  text = if (isLow) "Low Stock" else "In Stock",
                  foreground = if (isLow) AmberWarning else EmeraldGreen,
                  background = if (isLow) AmberSurface else EmeraldSurface,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Current: ${formatQuantity(item.currentQuantity)} ${item.unit} · Min level: ${formatQuantity(item.minStockLevel)} ${item.unit}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isLow) AmberWarning else SlateSecondaryInk,
                fontWeight = if (isLow) FontWeight.SemiBold else FontWeight.Normal,
              )
            }
            Row {
              IconButton(onClick = { editingMeta = item }) {
                Icon(Icons.Default.Edit, contentDescription = "Edit item", tint = SlateSecondaryInk)
              }
              IconButton(onClick = { onDeleteItem(item.id) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete item", tint = CrimsonAlert)
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { adjustTarget = item to InventoryChangeType.DEDUCTION },
              modifier = Modifier.weight(1f).height(48.dp).testTag("deduct_stock_${item.id}"),
            ) {
              Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Deduct")
            }
            Button(
              onClick = { adjustTarget = item to InventoryChangeType.DELIVERY },
              colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
              modifier = Modifier.weight(1f).height(48.dp).testTag("deliver_stock_${item.id}"),
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Delivery")
            }
          }
        }
      }
    }

    // Stock Change History
    if (state.inventoryLogs.isNotEmpty()) {
      item {
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.History, contentDescription = null, tint = DeepNavyInk)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Stock Change History",
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
        }
      }

      items(state.inventoryLogs.take(30), key = { it.id }) { log ->
        val isAdd = log.deltaQuantity >= 0.0
        DaylightCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = log.itemName,
                style = MaterialTheme.typography.titleSmall,
                color = DeepNavyInk,
              )
              Text(
                text = "${log.note} · ${log.actorName} · ${formatTimestampShort(log.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = SlateSecondaryInk,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              StatusPill(
                text = "${if (isAdd) "+" else ""}${formatQuantity(log.deltaQuantity)}",
                foreground = if (isAdd) EmeraldGreen else CrimsonAlert,
                background = if (isAdd) EmeraldSurface else CrimsonSurface,
              )
              Text(
                text = "Bal: ${formatQuantity(log.resultingQuantity)}",
                style = MaterialTheme.typography.labelSmall,
                color = SlateSecondaryInk,
              )
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(72.dp)) }
  }

  if (showAddDialog) {
    InventoryMetaDialog(
      existing = null,
      onDismiss = { showAddDialog = false },
      onSave = { name, unit, qty, min ->
        onCreateItem(name, unit, qty, min)
        showAddDialog = false
      },
    )
  }

  editingMeta?.let { target ->
    InventoryMetaDialog(
      existing = target,
      onDismiss = { editingMeta = null },
      onSave = { name, unit, _, min ->
        onUpdateMeta(target.id, name, unit, min)
        editingMeta = null
      },
    )
  }

  adjustTarget?.let { (item, type) ->
    StockAdjustDialog(
      item = item,
      changeType = type,
      onDismiss = { adjustTarget = null },
      onSave = { amount, note ->
        onAdjustStock(item, type, amount, note)
        adjustTarget = null
      },
    )
  }
}

@Composable
private fun InventoryMetaDialog(
  existing: InventoryItem?,
  onDismiss: () -> Unit,
  onSave: (name: String, unit: String, initialQty: Double, minLevel: Double) -> Unit,
) {
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var unit by remember { mutableStateOf(existing?.unit ?: "L") }
  var initialQty by remember { mutableStateOf(existing?.currentQuantity?.let { formatQuantity(it) } ?: "0") }
  var minLevel by remember { mutableStateOf(existing?.minStockLevel?.let { formatQuantity(it) } ?: "5") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Stock Item" else "Edit Stock Item") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; error = null },
          label = { Text("Item Name *") },
          placeholder = { Text("e.g. Snow Foam Soap") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("inventory_name_input"),
        )
        OutlinedTextField(
          value = unit,
          onValueChange = { unit = it },
          label = { Text("Unit (L, pcs, bottles)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("inventory_unit_input"),
        )
        if (existing == null) {
          OutlinedTextField(
            value = initialQty,
            onValueChange = { initialQty = it; error = null },
            label = { Text("Starting Quantity") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("inventory_qty_input"),
          )
        }
        OutlinedTextField(
          value = minLevel,
          onValueChange = { minLevel = it; error = null },
          label = { Text("Minimum Alert Level") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("inventory_min_input"),
        )
        if (error != null) {
          Text(error.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val qtyNum = initialQty.trim().toDoubleOrNull() ?: 0.0
          val minNum = minLevel.trim().toDoubleOrNull()
          when {
            name.trim().isEmpty() -> error = "Item name is required."
            qtyNum < 0.0 -> error = "Quantity cannot be negative."
            minNum == null || minNum < 0.0 -> error = "Minimum level must be 0 or higher."
            else -> onSave(name, unit, qtyNum, minNum)
          }
        },
        modifier = Modifier.testTag("save_inventory_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun StockAdjustDialog(
  item: InventoryItem,
  changeType: InventoryChangeType,
  onDismiss: () -> Unit,
  onSave: (amount: Double, note: String) -> Unit,
) {
  var amountText by remember { mutableStateOf("1") }
  var note by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        if (changeType == InventoryChangeType.DELIVERY) "Add Delivery · ${item.name}"
        else "Deduct Usage · ${item.name}"
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Current balance: ${formatQuantity(item.currentQuantity)} ${item.unit}",
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondaryInk,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it; error = null },
          label = { Text("Quantity (${item.unit})") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("stock_adjust_amount_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (optional)") },
          placeholder = {
            Text(
              if (changeType == InventoryChangeType.DELIVERY) "Supplier delivery"
              else "Bay usage"
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
          Text(error.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val num = amountText.trim().toDoubleOrNull()
          if (num == null || num <= 0.0) {
            error = "Enter a quantity greater than 0."
          } else {
            onSave(num, note)
          }
        },
        modifier = Modifier.testTag("confirm_stock_adjust_button"),
      ) {
        Text(if (changeType == InventoryChangeType.DELIVERY) "Add Stock" else "Deduct Stock")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
