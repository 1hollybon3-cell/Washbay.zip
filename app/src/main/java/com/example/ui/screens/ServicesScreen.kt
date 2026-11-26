package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DEFAULT_WASH_SERVICES
import com.example.data.InventoryItem
import com.example.data.SERVICE_MENU_CATEGORIES
import com.example.data.STANDARD_SERVICE_ADDONS
import com.example.data.ServiceAddOnGroup
import com.example.data.ServiceSupplyUsage
import com.example.data.WashService
import com.example.data.formatQuantity
import com.example.data.formatZar
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AquaContainer
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServicesScreen(
  state: ShopDashboardState,
  onSaveService: (
    serviceId: String?,
    name: String,
    category: String,
    priceZar: Double,
    durationMinutes: Long,
    active: Boolean,
    supplyUsage: List<ServiceSupplyUsage>,
  ) -> Unit,
  onDeleteService: (String) -> Unit,
  onRestoreDefaultMenu: () -> Unit,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var editingService by remember { mutableStateOf<WashService?>(null) }
  var selectedCategory by remember { mutableStateOf("All") }

  val missingDefaultsCount = remember(state.services) {
    val existingIds = state.services.map { it.id }.toSet()
    val existingNames = state.services.map { it.name.trim().lowercase() }.toSet()
    DEFAULT_WASH_SERVICES.count { tpl ->
      !existingIds.contains(tpl.docId) && !existingNames.contains(tpl.name.trim().lowercase())
    }
  }

  val sortedServices = remember(state.services, selectedCategory) {
    val ordered = state.services.sortedWith(
      compareBy<WashService>(
        {
          val idx = SERVICE_MENU_CATEGORIES.indexOf(it.category)
          if (idx >= 0) idx else Int.MAX_VALUE
        },
        { it.priceZar },
        { it.name.lowercase() },
      )
    )
    if (selectedCategory == "All") ordered
    else ordered.filter { srv ->
      if (selectedCategory == "Custom") srv.category.isBlank() || srv.category == "Custom"
      else srv.category == selectedCategory
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = { showAddDialog = true },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("add_service_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Add Wash Service", fontWeight = FontWeight.Bold)
        }
        if (missingDefaultsCount > 0) {
          OutlinedButton(
            onClick = onRestoreDefaultMenu,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_default_menu_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = CobaltPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Add $missingDefaultsCount Missing Standard Menu Items",
              color = CobaltPrimary,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }

    item {
      val filterOptions = listOf("All") + SERVICE_MENU_CATEGORIES
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filterOptions) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = CobaltContainer,
              selectedLabelColor = DeepCobaltInk,
            ),
            modifier = Modifier.testTag("service_filter_${cat.lowercase().replace(" ", "_")}"),
          )
        }
      }
    }

    item {
      DaylightCard(modifier = Modifier.testTag("combos_extras_reference_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CobaltPrimary, modifier = Modifier.size(18.dp))
          Text(
            text = "Combos & Extras (Selectable in Bookings)",
            style = MaterialTheme.typography.titleMedium,
            color = DeepNavyInk,
            fontWeight = FontWeight.Bold,
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Combos",
          style = MaterialTheme.typography.labelMedium,
          color = CobaltPrimary,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          STANDARD_SERVICE_ADDONS.filter { it.group == ServiceAddOnGroup.COMBO }.forEach { addon ->
            StatusPill(
              text = "${addon.name} (+${formatZar(addon.priceZar)})",
              foreground = DeepCobaltInk,
              background = CobaltContainer,
            )
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Extras",
          style = MaterialTheme.typography.labelMedium,
          color = AmberWarning,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          STANDARD_SERVICE_ADDONS.filter { it.group == ServiceAddOnGroup.EXTRA }.forEach { addon ->
            StatusPill(
              text = "${addon.name} (+${formatZar(addon.priceZar)})",
              foreground = AmberWarning,
              background = AmberSurface,
            )
          }
        }
      }
    }

    if (sortedServices.isEmpty()) {
      item {
        EmptyStateCard(
          title = if (state.services.isEmpty()) "No wash services yet" else "No services in $selectedCategory",
          message = if (state.services.isEmpty()) {
            "Add your wash packages or load the standard Wash & Dry, Wash & Vacuum, and Vacuum Only menu."
          } else {
            "Switch category filter or add a new service to $selectedCategory."
          },
          icon = Icons.Default.LocalCarWash,
          actionLabel = "Add Service",
          onAction = { showAddDialog = true },
        )
      }
    } else {
      items(sortedServices, key = { it.id }) { srv ->
        DaylightCard(modifier = Modifier.testTag("service_card_${srv.id}")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = srv.name,
                style = MaterialTheme.typography.titleLarge,
                color = DeepNavyInk,
              )
              Spacer(modifier = Modifier.height(4.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                StatusPill(
                  text = if (srv.active) "Active" else "Hidden",
                  foreground = if (srv.active) EmeraldGreen else SlateSecondaryInk,
                  background = if (srv.active) EmeraldSurface else CrispBorder,
                )
                if (srv.category.isNotBlank()) {
                  StatusPill(
                    text = srv.category,
                    foreground = DeepCobaltInk,
                    background = CobaltContainer,
                  )
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "${formatZar(srv.priceZar)} · ${srv.durationMinutes} min",
                style = MaterialTheme.typography.titleMedium,
                color = CobaltPrimary,
                fontWeight = FontWeight.SemiBold,
              )
              if (srv.supplyUsage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  StatusPill(
                    text = "Auto-deducts ${srv.supplyUsage.size} item${if (srv.supplyUsage.size == 1) "" else "s"}",
                    foreground = AquaSecondary,
                    background = AquaContainer,
                  )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = srv.supplyUsage.joinToString(", ") { "${formatQuantity(it.quantityUsed)} ${it.unit} ${it.itemName}" },
                  style = MaterialTheme.typography.bodySmall,
                  color = SlateSecondaryInk,
                )
              }
            }
            Row {
              IconButton(
                onClick = { editingService = srv },
                modifier = Modifier.testTag("edit_service_${srv.id}"),
              ) {
                Icon(Icons.Default.Edit, contentDescription = "Edit service", tint = SlateSecondaryInk)
              }
              IconButton(
                onClick = { onDeleteService(srv.id) },
                modifier = Modifier.testTag("delete_service_${srv.id}"),
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete service", tint = CrimsonAlert)
              }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(72.dp)) }
  }

  if (showAddDialog) {
    ServiceFormDialog(
      existing = null,
      inventoryItems = state.inventory,
      onDismiss = { showAddDialog = false },
      onSave = { name, category, price, duration, active, usage ->
        onSaveService(null, name, category, price, duration, active, usage)
        showAddDialog = false
      },
    )
  }

  editingService?.let { target ->
    ServiceFormDialog(
      existing = target,
      inventoryItems = state.inventory,
      onDismiss = { editingService = null },
      onSave = { name, category, price, duration, active, usage ->
        onSaveService(target.id, name, category, price, duration, active, usage)
        editingService = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceFormDialog(
  existing: WashService?,
  inventoryItems: List<InventoryItem>,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    category: String,
    priceZar: Double,
    durationMinutes: Long,
    active: Boolean,
    supplyUsage: List<ServiceSupplyUsage>,
  ) -> Unit,
) {
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var category by remember { mutableStateOf(existing?.category?.ifBlank { "Custom" } ?: "Custom") }
  var priceText by remember { mutableStateOf(existing?.priceZar?.toString() ?: "") }
  var durationText by remember { mutableStateOf(existing?.durationMinutes?.toString() ?: "30") }
  var active by remember { mutableStateOf(existing?.active ?: true) }
  val supplyList = remember {
    mutableStateListOf<ServiceSupplyUsage>().apply {
      addAll(existing?.supplyUsage.orEmpty())
    }
  }
  var selectedSupplyItem by remember { mutableStateOf<InventoryItem?>(inventoryItems.firstOrNull()) }
  var supplyQtyText by remember { mutableStateOf("0.25") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Service" else "Edit Service") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; error = null },
          label = { Text("Service Name *") },
          placeholder = { Text("e.g. Wash & Dry - Sedan") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("service_name_input"),
        )
        Text("Category", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          SERVICE_MENU_CATEGORIES.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = CobaltContainer,
                selectedLabelColor = DeepCobaltInk,
              ),
            )
          }
        }
        OutlinedTextField(
          value = priceText,
          onValueChange = { priceText = it; error = null },
          label = { Text("Price (ZAR / R) *") },
          placeholder = { Text("e.g. 60") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("service_price_input"),
        )
        OutlinedTextField(
          value = durationText,
          onValueChange = { durationText = it; error = null },
          label = { Text("Estimated Duration (minutes) *") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth().testTag("service_duration_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Available for Booking", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = active, onCheckedChange = { active = it })
        }

        HorizontalDivider(color = CrispBorder)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp), tint = AquaSecondary)
          Text(
            text = "Auto-Deduct Supplies on Completion",
            style = MaterialTheme.typography.labelLarge,
            color = DeepNavyInk,
          )
        }

        if (supplyList.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            supplyList.forEachIndexed { idx, usage ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "• ${usage.itemName}: ${formatQuantity(usage.quantityUsed)} ${usage.unit}",
                  style = MaterialTheme.typography.bodySmall,
                  color = DeepNavyInk,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = { supplyList.removeAt(idx) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Close, contentDescription = "Remove supply", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }

        if (inventoryItems.isEmpty()) {
          Text(
            text = "Add items in Shop -> Inventory & Stock first to attach auto-deducted supplies.",
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
          )
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            inventoryItems.forEach { item ->
              FilterChip(
                selected = selectedSupplyItem?.id == item.id,
                onClick = { selectedSupplyItem = item },
                label = { Text("${item.name} (${item.unit})") },
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = supplyQtyText,
              onValueChange = { supplyQtyText = it; error = null },
              label = { Text("Qty (${selectedSupplyItem?.unit ?: "unit"})") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("service_supply_qty_input"),
            )
            OutlinedButton(
              onClick = {
                val target = selectedSupplyItem
                val qty = supplyQtyText.trim().toDoubleOrNull()
                if (target == null) {
                  error = "Select a stock item first."
                } else if (qty == null || qty <= 0.0) {
                  error = "Enter supply quantity > 0."
                } else {
                  val idx = supplyList.indexOfFirst { it.inventoryItemId == target.id }
                  val entry = ServiceSupplyUsage(
                    inventoryItemId = target.id,
                    itemName = target.name,
                    unit = target.unit,
                    quantityUsed = qty,
                  )
                  if (idx >= 0) supplyList[idx] = entry else supplyList.add(entry)
                }
              },
              modifier = Modifier.height(52.dp).testTag("add_service_supply_button"),
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Link")
            }
          }
        }

        if (error != null) {
          Text(error.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val price = priceText.trim().toDoubleOrNull()
          val dur = durationText.trim().toLongOrNull()
          when {
            name.trim().isEmpty() -> error = "Service name is required."
            price == null || price < 0.0 -> error = "Enter a valid ZAR price."
            dur == null || dur !in 5L..600L -> error = "Duration must be 5 to 600 minutes."
            else -> onSave(name, category, price, dur, active, supplyList.toList())
          }
        },
        modifier = Modifier.testTag("save_service_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

