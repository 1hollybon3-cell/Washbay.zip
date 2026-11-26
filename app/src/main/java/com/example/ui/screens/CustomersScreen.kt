package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.Customer
import com.example.data.CustomerVehicle
import com.example.data.RepeatBookingDraft
import com.example.data.formatFriendlyDate
import com.example.data.formatMinutesAsTime
import com.example.data.formatZar
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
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
fun CustomersScreen(
  state: ShopDashboardState,
  onSaveCustomer: (
    customerId: String?,
    name: String,
    phone: String,
    notes: String,
    vehicles: List<CustomerVehicle>,
    loyaltyCount: Long,
    loyaltyTarget: Long,
    totalWashes: Long,
  ) -> Unit,
  onRepeatBooking: (RepeatBookingDraft) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var editingCustomer by remember { mutableStateOf<Customer?>(null) }
  var showAddDialog by remember { mutableStateOf(false) }
  var expandedCustomerId by remember { mutableStateOf<String?>(null) }

  val filtered = remember(state.customers, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) state.customers
    else state.customers.filter { cust ->
      cust.name.lowercase().contains(q) ||
        cust.phone.lowercase().contains(q) ||
        cust.vehicles.any { v ->
          v.makeModel.lowercase().contains(q) || v.plate.lowercase().contains(q)
        }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        placeholder = { Text("Search name, phone, car or plate...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("customer_search_input"),
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Button(
          onClick = { showAddDialog = true },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("add_customer_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Add Customer", fontWeight = FontWeight.Bold)
        }
      }

      if (filtered.isEmpty()) {
        item {
          EmptyStateCard(
            title = "No customers found",
            message = "Customers, their saved vehicles, loyalty wash counters, and wash history appear here.",
            icon = Icons.Default.People,
            actionLabel = "Add Customer",
            onAction = { showAddDialog = true },
          )
        }
      } else {
        items(filtered, key = { it.id }) { customer ->
          val history = remember(state.bookings, customer) {
            state.bookings.filter {
              it.customerId == customer.id ||
                (customer.phone.isNotBlank() && it.customerPhone == customer.phone)
            }.sortedByDescending { it.scheduledDate + formatMinutesAsTime(it.startTimeMinutes) }
          }
          val isExpanded = expandedCustomerId == customer.id
          val lastWash = history.firstOrNull { it.statusEnum() == BookingStatus.COMPLETED } ?: history.firstOrNull()
          val defaultVehicle = customer.vehicles.firstOrNull()
          val repeatCarDetails = lastWash?.carDetails ?: defaultVehicle?.makeModel.orEmpty()
          val repeatCarPlate = lastWash?.carPlate ?: defaultVehicle?.plate.orEmpty()
          val loyaltyTarget = customer.loyaltyTarget.coerceAtLeast(1L)
          val loyaltyProgress = (customer.loyaltyCount.toFloat() / loyaltyTarget.toFloat()).coerceIn(0f, 1f)
          val washesCount = maxOf(customer.totalWashes.toInt(), history.count { it.statusEnum() == BookingStatus.COMPLETED })

          DaylightCard(
            onClick = { expandedCustomerId = if (isExpanded) null else customer.id },
            modifier = Modifier.testTag("customer_card_${customer.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = DeepNavyInk,
                  )
                  if (customer.isRewardReady) {
                    StatusPill(
                      text = "Free Wash Ready",
                      foreground = EmeraldGreen,
                      background = EmeraldSurface,
                    )
                  }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = SlateSecondaryInk)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(customer.phone, style = MaterialTheme.typography.bodyMedium, color = SlateSecondaryInk)
                }
                Text(
                  text = "$washesCount completed · ${history.size} total bookings",
                  style = MaterialTheme.typography.labelMedium,
                  color = CobaltPrimary,
                )
              }
              Row {
                IconButton(onClick = { editingCustomer = customer }) {
                  Icon(Icons.Default.Edit, contentDescription = "Edit customer", tint = SlateSecondaryInk)
                }
                IconButton(onClick = { expandedCustomerId = if (isExpanded) null else customer.id }) {
                  Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Hide history" else "Show history",
                    tint = CobaltPrimary,
                  )
                }
              }
            }

            // Saved Vehicles Pills
            if (customer.vehicles.isNotEmpty()) {
              Spacer(modifier = Modifier.height(8.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                customer.vehicles.forEach { v ->
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CobaltContainer,
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(14.dp), tint = DeepCobaltInk)
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = buildString {
                          append(v.makeModel)
                          if (v.color.isNotBlank()) append(" (${v.color})")
                          if (v.plate.isNotBlank()) append(" · ${v.plate}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepCobaltInk,
                      )
                    }
                  }
                }
              }
            }

            // Loyalty Wash Counter
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.CardGiftcard,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp),
                  tint = if (customer.isRewardReady) EmeraldGreen else CobaltPrimary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Loyalty: ${customer.loyaltyCount} / $loyaltyTarget washes",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (customer.isRewardReady) EmeraldGreen else DeepNavyInk,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              if (customer.isRewardReady) {
                Text(
                  text = "Redeemable now",
                  style = MaterialTheme.typography.labelSmall,
                  color = EmeraldGreen,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
              progress = { loyaltyProgress },
              color = if (customer.isRewardReady) EmeraldGreen else CobaltPrimary,
              trackColor = CrispBorder,
              modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
            )

            if (customer.notes.isNotBlank()) {
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Note: ${customer.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = SlateSecondaryInk,
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = {
                  onRepeatBooking(
                    RepeatBookingDraft(
                      customerId = customer.id,
                      customerName = customer.name,
                      customerPhone = customer.phone,
                      carDetails = repeatCarDetails,
                      carPlate = repeatCarPlate,
                      serviceId = lastWash?.serviceId.orEmpty(),
                      addOnNames = lastWash?.addOnNames.orEmpty(),
                      redeemLoyalty = false,
                    )
                  )
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("repeat_wash_${customer.id}"),
              ) {
                Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Repeat Wash")
              }
              if (customer.isRewardReady) {
                Button(
                  onClick = {
                    onRepeatBooking(
                      RepeatBookingDraft(
                        customerId = customer.id,
                        customerName = customer.name,
                        customerPhone = customer.phone,
                        carDetails = repeatCarDetails,
                        carPlate = repeatCarPlate,
                        serviceId = lastWash?.serviceId.orEmpty(),
                        addOnNames = lastWash?.addOnNames.orEmpty(),
                        redeemLoyalty = true,
                      )
                    )
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("redeem_wash_${customer.id}"),
                ) {
                  Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Redeem Free")
                }
              }
            }

            AnimatedVisibility(visible = isExpanded) {
              Column(modifier = Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = CrispBorder)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "Wash History",
                  style = MaterialTheme.typography.labelLarge,
                  color = DeepNavyInk,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (history.isEmpty()) {
                  Text(
                    text = "No previous washes yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateSecondaryInk,
                  )
                } else {
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    history.forEach { b: Booking ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = buildString {
                              append("${formatFriendlyDate(b.scheduledDate)} · ${b.serviceName}")
                              if (b.addOnNames.isNotEmpty()) {
                                append(" + ${b.addOnNames.joinToString(", ")}")
                              }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = DeepNavyInk,
                            fontWeight = FontWeight.Medium,
                          )
                          Text(
                            text = "${b.carDetails} · ${if (b.loyaltyRedeemed) "Free Loyalty" else formatZar(b.servicePriceZar)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateSecondaryInk,
                          )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                          BookingStatusPill(status = b.statusEnum())
                          IconButton(
                            onClick = {
                              onRepeatBooking(
                                RepeatBookingDraft(
                                  customerId = customer.id,
                                  customerName = customer.name,
                                  customerPhone = customer.phone,
                                  carDetails = b.carDetails,
                                  carPlate = b.carPlate,
                                  serviceId = b.serviceId,
                                  addOnNames = b.addOnNames,
                                  redeemLoyalty = false,
                                )
                              )
                            },
                          ) {
                            Icon(Icons.Default.Repeat, contentDescription = "Repeat this wash", tint = CobaltPrimary)
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }

  if (showAddDialog) {
    CustomerFormDialog(
      existing = null,
      onDismiss = { showAddDialog = false },
      onSave = { n, p, notes, vehicles, loyaltyCount, loyaltyTarget, totalWashes ->
        onSaveCustomer(null, n, p, notes, vehicles, loyaltyCount, loyaltyTarget, totalWashes)
        showAddDialog = false
      },
    )
  }

  editingCustomer?.let { target ->
    CustomerFormDialog(
      existing = target,
      onDismiss = { editingCustomer = null },
      onSave = { n, p, notes, vehicles, loyaltyCount, loyaltyTarget, totalWashes ->
        onSaveCustomer(target.id, n, p, notes, vehicles, loyaltyCount, loyaltyTarget, totalWashes)
        editingCustomer = null
      },
    )
  }
}

@Composable
private fun CustomerFormDialog(
  existing: Customer?,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    phone: String,
    notes: String,
    vehicles: List<CustomerVehicle>,
    loyaltyCount: Long,
    loyaltyTarget: Long,
    totalWashes: Long,
  ) -> Unit,
) {
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
  var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
  var loyaltyCountText by remember { mutableStateOf((existing?.loyaltyCount ?: 0L).toString()) }
  var loyaltyTargetText by remember { mutableStateOf((existing?.loyaltyTarget ?: 10L).toString()) }
  val vehicles = remember {
    mutableStateListOf<CustomerVehicle>().apply {
      addAll(existing?.vehicles.orEmpty())
    }
  }
  var vehicleModelInput by remember { mutableStateOf("") }
  var vehiclePlateInput by remember { mutableStateOf("") }
  var vehicleColorInput by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Customer" else "Edit Customer") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; error = null },
          label = { Text("Customer Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it; error = null },
          label = { Text("Phone Number *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_phone_input"),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes / Preferences") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = loyaltyCountText,
            onValueChange = { loyaltyCountText = it; error = null },
            label = { Text("Loyalty Washes") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = loyaltyTargetText,
            onValueChange = { loyaltyTargetText = it; error = null },
            label = { Text("Free Wash Target") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
        }

        HorizontalDivider(color = CrispBorder)
        Text("Saved Vehicles", style = MaterialTheme.typography.labelLarge, color = DeepNavyInk)
        if (vehicles.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            vehicles.forEachIndexed { idx, v ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "• ${v.makeModel}${if (v.color.isNotBlank()) " (${v.color})" else ""}${if (v.plate.isNotBlank()) " · ${v.plate}" else ""}",
                  style = MaterialTheme.typography.bodySmall,
                  color = DeepNavyInk,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { vehicles.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                  Icon(Icons.Default.Close, contentDescription = "Remove vehicle", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }
        OutlinedTextField(
          value = vehicleModelInput,
          onValueChange = { vehicleModelInput = it; error = null },
          label = { Text("Vehicle Make / Model") },
          placeholder = { Text("e.g. VW Polo") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_vehicle_model_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = vehiclePlateInput,
            onValueChange = { vehiclePlateInput = it.uppercase() },
            label = { Text("Plate") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("customer_vehicle_plate_input"),
          )
          OutlinedTextField(
            value = vehicleColorInput,
            onValueChange = { vehicleColorInput = it },
            label = { Text("Color") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedButton(
          onClick = {
            if (vehicleModelInput.trim().isEmpty()) {
              error = "Enter a vehicle make/model to add."
            } else if (vehicles.size >= 10) {
              error = "Maximum 10 saved vehicles per customer."
            } else {
              vehicles.add(
                CustomerVehicle(
                  makeModel = vehicleModelInput.trim(),
                  plate = vehiclePlateInput.trim().uppercase(),
                  color = vehicleColorInput.trim(),
                )
              )
              vehicleModelInput = ""
              vehiclePlateInput = ""
              vehicleColorInput = ""
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_customer_vehicle_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add Vehicle to Profile")
        }

        if (error != null) {
          Text(error.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val lc = loyaltyCountText.trim().toLongOrNull() ?: 0L
          val lt = loyaltyTargetText.trim().toLongOrNull() ?: 10L
          when {
            name.trim().isEmpty() -> error = "Customer name is required."
            phone.trim().isEmpty() -> error = "Phone number is required."
            lt !in 1L..100L -> error = "Free wash target must be 1 to 100."
            lc < 0L -> error = "Loyalty count cannot be negative."
            else -> {
              // If user typed a vehicle model and forgot to click Add Vehicle, include it automatically
              if (vehicleModelInput.trim().isNotEmpty() && vehicles.size < 10) {
                vehicles.add(
                  CustomerVehicle(
                    makeModel = vehicleModelInput.trim(),
                    plate = vehiclePlateInput.trim().uppercase(),
                    color = vehicleColorInput.trim(),
                  )
                )
              }
              onSave(
                name,
                phone,
                notes,
                vehicles.toList(),
                lc,
                lt,
                existing?.totalWashes ?: 0L,
              )
            }
          }
        },
        modifier = Modifier.testTag("save_customer_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
