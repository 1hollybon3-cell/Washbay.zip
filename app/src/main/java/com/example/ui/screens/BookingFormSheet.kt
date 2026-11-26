package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.Customer
import com.example.data.RepeatBookingDraft
import com.example.data.SERVICE_MENU_CATEGORIES
import com.example.data.STANDARD_SERVICE_ADDONS
import com.example.data.ServiceAddOn
import com.example.data.ServiceAddOnGroup
import com.example.data.StaffProfile
import com.example.data.WashService
import com.example.data.addDaysIsoDate
import com.example.data.calculateBookingDurationMinutes
import com.example.data.calculateBookingTotalZar
import com.example.data.formatFriendlyDate
import com.example.data.formatMinutesAsTime
import com.example.data.formatZar
import com.example.data.todayIsoDate
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingFormDialog(
  state: ShopDashboardState,
  existing: Booking?,
  repeatDraft: RepeatBookingDraft? = null,
  onDismiss: () -> Unit,
  onSave: (
    customerId: String,
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: WashService,
    selectedAddOns: List<ServiceAddOn>,
    scheduledDate: String,
    startTimeMinutes: Long,
    assignedStaff: StaffProfile?,
    notes: String,
    redeemLoyalty: Boolean,
  ) -> Unit,
) {
  val activeServices = remember(state.services) {
    state.services
      .filter { it.active }
      .sortedWith(
        compareBy<WashService>(
          {
            val idx = SERVICE_MENU_CATEGORIES.indexOf(it.category)
            if (idx >= 0) idx else Int.MAX_VALUE
          },
          { it.priceZar },
          { it.name.lowercase() },
        )
      )
  }
  val activeStaff = remember(state.staffList) { state.staffList.filter { it.active } }

  var selectedCustomerId by remember {
    mutableStateOf(existing?.customerId ?: repeatDraft?.customerId.orEmpty())
  }
  var customerName by remember {
    mutableStateOf(existing?.customerName ?: repeatDraft?.customerName.orEmpty())
  }
  var customerPhone by remember {
    mutableStateOf(existing?.customerPhone ?: repeatDraft?.customerPhone.orEmpty())
  }
  var carDetails by remember {
    mutableStateOf(existing?.carDetails ?: repeatDraft?.carDetails.orEmpty())
  }
  var carPlate by remember {
    mutableStateOf(existing?.carPlate ?: repeatDraft?.carPlate.orEmpty())
  }
  var selectedService by remember {
    mutableStateOf(
      activeServices.firstOrNull { it.id == (existing?.serviceId ?: repeatDraft?.serviceId) }
        ?: activeServices.firstOrNull()
    )
  }
  var serviceCategoryFilter by remember {
    mutableStateOf(
      selectedService?.category?.takeIf { it in SERVICE_MENU_CATEGORIES } ?: "All"
    )
  }
  val initialAddOnNames = existing?.addOnNames ?: repeatDraft?.addOnNames.orEmpty()
  val selectedAddOnIds = remember {
    mutableStateListOf<String>().apply {
      STANDARD_SERVICE_ADDONS.forEach { addon ->
        val matched = initialAddOnNames.any { raw ->
          raw.equals(addon.shortLabel, ignoreCase = true) || raw.equals(addon.name, ignoreCase = true)
        }
        if (matched) add(addon.id)
      }
    }
  }
  var scheduledDate by remember { mutableStateOf(existing?.scheduledDate ?: todayIsoDate()) }
  var startTimeMinutes by remember {
    mutableLongStateOf(existing?.startTimeMinutes ?: state.scheduleConfig.openTimeMinutes)
  }
  var selectedStaffId by remember { mutableStateOf(existing?.assignedStaffId.orEmpty()) }
  var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
  var redeemLoyalty by remember {
    mutableStateOf(existing?.loyaltyRedeemed ?: repeatDraft?.redeemLoyalty ?: false)
  }
  var error by remember { mutableStateOf<String?>(null) }

  val selectedCustomer = remember(selectedCustomerId, state.customers) {
    state.customers.firstOrNull { it.id == selectedCustomerId }
  }

  val displayedServices = remember(activeServices, serviceCategoryFilter) {
    if (serviceCategoryFilter == "All") activeServices
    else activeServices.filter { srv ->
      if (serviceCategoryFilter == "Custom") srv.category.isBlank() || srv.category == "Custom"
      else srv.category == serviceCategoryFilter
    }
  }

  val selectedAddOns = remember(selectedAddOnIds.toList()) {
    STANDARD_SERVICE_ADDONS.filter { selectedAddOnIds.contains(it.id) }
  }

  val totalPriceZar = remember(selectedService, selectedAddOns, redeemLoyalty) {
    calculateBookingTotalZar(selectedService?.priceZar ?: 0.0, selectedAddOns, redeemLoyalty)
  }
  val totalDurationMinutes = remember(selectedService, selectedAddOns) {
    calculateBookingDurationMinutes(selectedService?.durationMinutes ?: 30L, selectedAddOns)
  }

  val dateOptions = remember {
    (0..6).map { offset -> addDaysIsoDate(todayIsoDate(), offset) }
  }
  val slots = remember(scheduledDate, state.scheduleConfig, state.blockedSlots, state.bookings) {
    state.computeSlotsForDate(scheduledDate, ignoreBookingId = existing?.id)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        when {
          existing != null -> "Edit Booking"
          repeatDraft != null -> "Repeat Wash Booking"
          else -> "New Carwash Booking"
        }
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (state.customers.isNotEmpty() && existing == null) {
          Text(
            text = "Quick-pick Existing Customer",
            style = MaterialTheme.typography.labelLarge,
            color = SlateSecondaryInk,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            state.customers.take(8).forEach { cust: Customer ->
              FilterChip(
                selected = selectedCustomerId == cust.id,
                onClick = {
                  selectedCustomerId = cust.id
                  customerName = cust.name
                  customerPhone = cust.phone
                  val firstCar = cust.vehicles.firstOrNull()
                  if (firstCar != null) {
                    carDetails = if (firstCar.color.isNotBlank()) "${firstCar.color} ${firstCar.makeModel}" else firstCar.makeModel
                    carPlate = firstCar.plate
                  }
                  if (!cust.isRewardReady) redeemLoyalty = false
                },
                label = { Text(cust.name) },
              )
            }
          }
        }

        if (selectedCustomer != null && selectedCustomer.vehicles.isNotEmpty()) {
          Text(
            text = "Saved Vehicles for ${selectedCustomer.name}",
            style = MaterialTheme.typography.labelMedium,
            color = CobaltPrimary,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            selectedCustomer.vehicles.forEach { v ->
              val label = if (v.plate.isNotBlank()) "${v.makeModel} · ${v.plate}" else v.makeModel
              val isSelected = carPlate.equals(v.plate, ignoreCase = true) && carDetails.contains(v.makeModel, ignoreCase = true)
              FilterChip(
                selected = isSelected,
                onClick = {
                  carDetails = if (v.color.isNotBlank()) "${v.color} ${v.makeModel}" else v.makeModel
                  carPlate = v.plate
                  error = null
                },
                leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(label) },
              )
            }
          }
        }

        if (existing == null && selectedCustomer != null && selectedCustomer.isRewardReady) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldSurface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "Redeem Free Loyalty Wash",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldGreen,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "${selectedCustomer.loyaltyCount}/${selectedCustomer.loyaltyTarget} washes earned · R 0.00",
                    style = MaterialTheme.typography.bodySmall,
                    color = DeepNavyInk,
                  )
                }
              }
              Switch(
                checked = redeemLoyalty,
                onCheckedChange = { redeemLoyalty = it },
                modifier = Modifier.testTag("redeem_loyalty_switch"),
              )
            }
          }
        }

        OutlinedTextField(
          value = customerName,
          onValueChange = {
            customerName = it
            if (selectedCustomerId.isNotBlank()) {
              selectedCustomerId = ""
              redeemLoyalty = false
            }
            error = null
          },
          label = { Text("Customer Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("booking_customer_name_input"),
        )

        OutlinedTextField(
          value = customerPhone,
          onValueChange = { customerPhone = it },
          label = { Text("Phone Number") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("booking_customer_phone_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = carDetails,
            onValueChange = {
              carDetails = it
              error = null
            },
            label = { Text("Car Make/Model *") },
            placeholder = { Text("White VW Polo") },
            singleLine = true,
            modifier = Modifier.weight(1.4f).testTag("booking_car_details_input"),
          )
          OutlinedTextField(
            value = carPlate,
            onValueChange = { carPlate = it.uppercase() },
            label = { Text("Plate") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("booking_car_plate_input"),
          )
        }

        Text(
          text = "Select Service & Vehicle Size *",
          style = MaterialTheme.typography.labelLarge,
          color = SlateSecondaryInk,
        )
        if (activeServices.isEmpty()) {
          Text(
            text = "No active services yet. Add a service in Shop Hub -> Services first.",
            style = MaterialTheme.typography.bodySmall,
            color = CrimsonAlert,
          )
        } else {
          val availableCategories = buildList {
            add("All")
            SERVICE_MENU_CATEGORIES.forEach { cat ->
              val hasItems = activeServices.any {
                if (cat == "Custom") it.category.isBlank() || it.category == "Custom"
                else it.category == cat
              }
              if (hasItems) add(cat)
            }
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            availableCategories.forEach { cat ->
              FilterChip(
                selected = serviceCategoryFilter == cat,
                onClick = { serviceCategoryFilter = cat },
                label = { Text(cat) },
              )
            }
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            displayedServices.forEach { srv ->
              val selected = selectedService?.id == srv.id
              val priceDisplay = if (redeemLoyalty) "Free (Loyalty)" else formatZar(srv.priceZar)
              FilterChip(
                selected = selected,
                onClick = {
                  selectedService = srv
                  error = null
                },
                label = { Text("${srv.name} · $priceDisplay") },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = CobaltContainer,
                  selectedLabelColor = DeepCobaltInk,
                ),
                modifier = Modifier.testTag("booking_service_chip_${srv.id}"),
              )
            }
          }
        }

        Text(
          text = "Combos (Optional)",
          style = MaterialTheme.typography.labelLarge,
          color = CobaltPrimary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          STANDARD_SERVICE_ADDONS.filter { it.group == ServiceAddOnGroup.COMBO }.forEach { addon ->
            val selected = selectedAddOnIds.contains(addon.id)
            FilterChip(
              selected = selected,
              onClick = {
                if (selected) selectedAddOnIds.remove(addon.id) else selectedAddOnIds.add(addon.id)
              },
              label = { Text("${addon.shortLabel} (+${formatZar(addon.priceZar)})") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = CobaltContainer,
                selectedLabelColor = DeepCobaltInk,
              ),
              modifier = Modifier.testTag("booking_addon_${addon.id}"),
            )
          }
        }

        Text(
          text = "Dirty Vehicle Extras (Optional)",
          style = MaterialTheme.typography.labelLarge,
          color = AmberWarning,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          STANDARD_SERVICE_ADDONS.filter { it.group == ServiceAddOnGroup.EXTRA }.forEach { addon ->
            val selected = selectedAddOnIds.contains(addon.id)
            FilterChip(
              selected = selected,
              onClick = {
                if (selected) selectedAddOnIds.remove(addon.id) else selectedAddOnIds.add(addon.id)
              },
              label = { Text("${addon.shortLabel} (+${formatZar(addon.priceZar)})") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = AmberSurface,
                selectedLabelColor = DeepNavyInk,
              ),
              modifier = Modifier.testTag("booking_addon_${addon.id}"),
            )
          }
        }

        if (selectedService != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (redeemLoyalty) EmeraldSurface else CobaltContainer,
            modifier = Modifier.fillMaxWidth().testTag("booking_price_summary"),
          ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Job Total · $totalDurationMinutes min",
                  style = MaterialTheme.typography.labelLarge,
                  color = DeepNavyInk,
                )
                Text(
                  text = if (redeemLoyalty) "R 0.00 (Free Loyalty)" else formatZar(totalPriceZar),
                  style = MaterialTheme.typography.titleMedium,
                  color = if (redeemLoyalty) EmeraldGreen else DeepCobaltInk,
                  fontWeight = FontWeight.Bold,
                )
              }
              if (selectedAddOns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "${selectedService?.name} (${formatZar(selectedService?.priceZar ?: 0.0)}) + ${
                    selectedAddOns.joinToString(", ") { "${it.shortLabel} (${formatZar(it.priceZar)})" }
                  }",
                  style = MaterialTheme.typography.bodySmall,
                  color = SlateSecondaryInk,
                )
              }
            }
          }
        }

        Text(
          text = "Date",
          style = MaterialTheme.typography.labelLarge,
          color = SlateSecondaryInk,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          dateOptions.forEach { d ->
            FilterChip(
              selected = scheduledDate == d,
              onClick = { scheduledDate = d },
              label = { Text(formatFriendlyDate(d).substringBefore(" (")) },
            )
          }
        }

        Text(
          text = "Time Slot",
          style = MaterialTheme.typography.labelLarge,
          color = SlateSecondaryInk,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          slots.forEach { slot ->
            val selected = startTimeMinutes == slot.startMinutes
            FilterChip(
              selected = selected,
              enabled = slot.isAvailable || selected,
              onClick = { startTimeMinutes = slot.startMinutes },
              label = {
                Text(
                  if (slot.isAvailable) formatMinutesAsTime(slot.startMinutes)
                  else "${formatMinutesAsTime(slot.startMinutes)} (${slot.blockedReason})"
                )
              },
            )
          }
        }

        Text(
          text = "Assign Staff",
          style = MaterialTheme.typography.labelLarge,
          color = SlateSecondaryInk,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = selectedStaffId.isBlank(),
            onClick = { selectedStaffId = "" },
            label = { Text("Unassigned") },
          )
          activeStaff.forEach { st ->
            FilterChip(
              selected = selectedStaffId == st.id,
              onClick = { selectedStaffId = st.id },
              label = { Text(st.name) },
            )
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("booking_notes_input"),
        )

        if (error != null) {
          Text(
            text = error.orEmpty(),
            color = CrimsonAlert,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val srv = selectedService
          when {
            customerName.trim().isEmpty() -> error = "Customer name is required."
            carDetails.trim().isEmpty() -> error = "Car details are required."
            srv == null -> error = "Please add and select a service first."
            else -> {
              val staffObj = activeStaff.firstOrNull { it.id == selectedStaffId }
              onSave(
                selectedCustomerId,
                customerName,
                customerPhone,
                carDetails,
                carPlate,
                srv,
                selectedAddOns,
                scheduledDate,
                startTimeMinutes,
                staffObj,
                notes,
                redeemLoyalty,
              )
              onDismiss()
            }
          }
        },
        modifier = Modifier.testTag("save_booking_button"),
      ) {
        Text(if (existing == null) "Create Booking" else "Save Changes")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

