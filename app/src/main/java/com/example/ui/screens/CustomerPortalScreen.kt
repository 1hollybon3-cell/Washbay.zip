package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.SERVICE_MENU_CATEGORIES
import com.example.data.STANDARD_SERVICE_ADDONS
import com.example.data.ServiceAddOn
import com.example.data.ServiceAddOnGroup
import com.example.data.WashService
import com.example.data.addDaysIsoDate
import com.example.data.calculateBookingDurationMinutes
import com.example.data.calculateBookingTotalZar
import com.example.data.formatFriendlyDate
import com.example.data.formatMinutesAsTime
import com.example.data.formatZar
import com.example.data.todayIsoDate
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AquaContainer
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.ElevatedTintSurface
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerPortalScreen(
  state: ShopDashboardState,
  isBusy: Boolean,
  initialTab: Int = 0,
  onSubmitBookingRequest: (
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: WashService,
    selectedAddOns: List<ServiceAddOn>,
    scheduledDate: String,
    startTimeMinutes: Long,
    notes: String,
    onSubmitted: () -> Unit,
  ) -> Unit,
  onCancelPendingBooking: (String) -> Unit,
  onSwitchShop: () -> Unit,
) {
  val isKiosk = state.isKioskMode
  var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) } // 0 = Book a Wash, 1 = My Bookings
  var kioskConfirmationName by remember { mutableStateOf<String?>(null) }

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

  var categoryFilter by remember { mutableStateOf("All") }
  var selectedServiceId by remember(activeServices) {
    mutableStateOf(activeServices.firstOrNull()?.id.orEmpty())
  }
  val selectedService = activeServices.firstOrNull { it.id == selectedServiceId } ?: activeServices.firstOrNull()
  val selectedAddOnIds = remember { mutableStateListOf<String>() }

  var scheduledDate by remember { mutableStateOf(todayIsoDate()) }
  val slots = remember(scheduledDate, state.scheduleConfig, state.blockedSlots, state.slotLocks, state.bookings) {
    state.computeSlotsForDate(scheduledDate)
  }
  var selectedSlotMinutes by remember(scheduledDate, slots) {
    mutableLongStateOf(
      slots.firstOrNull { it.isAvailable }?.startMinutes ?: state.scheduleConfig.openTimeMinutes
    )
  }

  var customerName by remember { mutableStateOf("") }
  var customerPhone by remember { mutableStateOf("") }
  var carDetails by remember { mutableStateOf("") }
  var carPlate by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }

  val displayedServices = remember(activeServices, categoryFilter) {
    if (categoryFilter == "All") activeServices
    else activeServices.filter { srv ->
      if (categoryFilter == "Custom") srv.category.isBlank() || srv.category == "Custom"
      else srv.category == categoryFilter
    }
  }

  val selectedAddOns = remember(selectedAddOnIds.toList()) {
    STANDARD_SERVICE_ADDONS.filter { selectedAddOnIds.contains(it.id) }
  }
  val totalZar = remember(selectedService, selectedAddOns) {
    calculateBookingTotalZar(selectedService?.priceZar ?: 0.0, selectedAddOns, redeemLoyalty = false)
  }
  val totalMinutes = remember(selectedService, selectedAddOns) {
    calculateBookingDurationMinutes(selectedService?.durationMinutes ?: 30L, selectedAddOns)
  }
  val dateOptions = remember {
    (0..6).map { addDaysIsoDate(todayIsoDate(), it) }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Shop Banner
    item {
      DaylightCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(shape = RoundedCornerShape(14.dp), color = CobaltContainer) {
              Icon(
                imageVector = Icons.Default.Storefront,
                contentDescription = null,
                tint = CobaltPrimary,
                modifier = Modifier.padding(12.dp).size(24.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = state.shop?.name ?: "WashBay",
                style = MaterialTheme.typography.titleLarge,
                color = DeepNavyInk,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Open ${formatMinutesAsTime(state.scheduleConfig.openTimeMinutes)} – ${formatMinutesAsTime(state.scheduleConfig.closeTimeMinutes)} · ${state.scheduleConfig.maxConcurrentBays} wash bay(s)",
                style = MaterialTheme.typography.bodySmall,
                color = SlateSecondaryInk,
              )
            }
          }
          if (!isKiosk) {
            OutlinedButton(
              onClick = onSwitchShop,
              modifier = Modifier.height(48.dp).testTag("customer_switch_shop_button"),
            ) {
              Text("Change Shop")
            }
          }
        }
      }
    }

    if (!isKiosk) {
      item {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          SegmentedButton(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.testTag("customer_book_tab"),
          ) {
            Text("Book a Wash")
          }
          SegmentedButton(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.testTag("customer_my_bookings_tab"),
          ) {
            Text("My Bookings (${state.bookings.size})")
          }
        }
      }
    }

    if (kioskConfirmationName != null && isKiosk) {
      item {
        DaylightCard(
          containerColor = EmeraldSurface,
          borderColor = EmeraldGreen.copy(alpha = 0.45f),
          modifier = Modifier.testTag("kiosk_confirmation_card"),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Request Submitted for $kioskConfirmationName",
                style = MaterialTheme.typography.titleSmall,
                color = EmeraldGreen,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Our manager will confirm your bay shortly. Next guest can book below.",
                style = MaterialTheme.typography.bodySmall,
                color = DeepNavyInk,
              )
            }
          }
        }
      }
    }

    if (isKiosk || selectedTab == 0) {
      if (activeServices.isEmpty()) {
        item {
          EmptyStateCard(
            title = "Menu Coming Soon",
            message = "This carwash hasn't published active services yet. Check back shortly.",
            icon = Icons.Default.LocalCarWash,
          )
        }
      } else {
        // Step 1: Select Service
        item {
          DaylightCard {
            Text(
              text = "1. Choose Wash Package",
              style = MaterialTheme.typography.titleMedium,
              color = DeepNavyInk,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf("All") + SERVICE_MENU_CATEGORIES) { cat ->
                FilterChip(
                  selected = categoryFilter == cat,
                  onClick = { categoryFilter = cat },
                  label = { Text(cat) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CobaltContainer,
                    selectedLabelColor = DeepCobaltInk,
                  ),
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              displayedServices.forEach { srv ->
                val isSelected = selectedService?.id == srv.id
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    selectedServiceId = srv.id
                    validationError = null
                  },
                  label = { Text("${srv.name} (${formatZar(srv.priceZar)})") },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CobaltContainer,
                    selectedLabelColor = DeepCobaltInk,
                  ),
                  modifier = Modifier.testTag("customer_service_${srv.id}"),
                )
              }
            }
          }
        }

        // Step 2: Combos & Extras
        item {
          DaylightCard {
            Text(
              text = "2. Combos & Extras (Optional)",
              style = MaterialTheme.typography.titleMedium,
              color = DeepNavyInk,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            ServiceAddOnGroup.entries.forEach { group ->
              val itemsInGroup = STANDARD_SERVICE_ADDONS.filter { it.group == group }
              Text(
                text = group.label,
                style = MaterialTheme.typography.labelLarge,
                color = CobaltPrimary,
              )
              Spacer(modifier = Modifier.height(4.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                itemsInGroup.forEach { addon ->
                  val checked = selectedAddOnIds.contains(addon.id)
                  FilterChip(
                    selected = checked,
                    onClick = {
                      if (checked) selectedAddOnIds.remove(addon.id) else selectedAddOnIds.add(addon.id)
                    },
                    label = { Text("${addon.shortLabel} +R${addon.priceZar.toInt()}") },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = AquaContainer,
                      selectedLabelColor = AquaSecondary,
                    ),
                    modifier = Modifier.testTag("customer_addon_${addon.id}"),
                  )
                }
              }
              Spacer(modifier = Modifier.height(8.dp))
            }
          }
        }

        // Step 3: Pick Date & Available Time Slot
        item {
          DaylightCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = CobaltPrimary, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "3. Choose Date & Bay Slot",
                style = MaterialTheme.typography.titleMedium,
                color = DeepNavyInk,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(dateOptions) { iso ->
                FilterChip(
                  selected = scheduledDate == iso,
                  onClick = { scheduledDate = iso },
                  label = { Text(formatFriendlyDate(iso).substringBefore(" (")) },
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            val openCount = slots.count { it.isAvailable }
            Text(
              text = if (openCount > 0) "$openCount open slot(s) for ${formatFriendlyDate(scheduledDate)}" else "No open slots on this date",
              style = MaterialTheme.typography.bodySmall,
              color = if (openCount > 0) SlateSecondaryInk else CrimsonAlert,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              slots.forEach { slot ->
                val isSelected = selectedSlotMinutes == slot.startMinutes && slot.isAvailable
                FilterChip(
                  selected = isSelected,
                  enabled = slot.isAvailable,
                  onClick = {
                    selectedSlotMinutes = slot.startMinutes
                    validationError = null
                  },
                  label = {
                    Text(
                      if (slot.isAvailable) formatMinutesAsTime(slot.startMinutes)
                      else "${formatMinutesAsTime(slot.startMinutes)} (${slot.blockedReason ?: "Full"})"
                    )
                  },
                  modifier = Modifier.testTag("customer_slot_${slot.startMinutes}"),
                )
              }
            }
          }
        }

        // Step 4: Customer & Vehicle Details
        item {
          DaylightCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = CobaltPrimary, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "4. Your Vehicle & Contact Details",
                style = MaterialTheme.typography.titleMedium,
                color = DeepNavyInk,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = customerName,
              onValueChange = { customerName = it; validationError = null; kioskConfirmationName = null },
              label = { Text("Full Name") },
              placeholder = { Text("e.g. Thabo Mokoena") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("customer_booking_name_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = customerPhone,
              onValueChange = { customerPhone = it; validationError = null },
              label = { Text("Mobile Number") },
              placeholder = { Text("e.g. 082 555 0199") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              modifier = Modifier.fillMaxWidth().testTag("customer_booking_phone_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = carDetails,
              onValueChange = { carDetails = it; validationError = null },
              label = { Text("Vehicle Make / Model / Color") },
              placeholder = { Text("e.g. White VW Polo Vivo") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("customer_booking_car_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = carPlate,
              onValueChange = { carPlate = it.uppercase() },
              label = { Text("Registration Plate (Optional)") },
              placeholder = { Text("e.g. CA 458-921") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
              modifier = Modifier.fillMaxWidth().testTag("customer_booking_plate_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = notes,
              onValueChange = { notes = it },
              label = { Text("Special Requests / Notes (Optional)") },
              maxLines = 3,
              modifier = Modifier.fillMaxWidth().testTag("customer_booking_notes_input"),
            )
          }
        }

        // Step 5: Summary & Submit
        item {
          val selectedSlotIsAvailable = slots.any { it.startMinutes == selectedSlotMinutes && it.isAvailable }
          DaylightCard(
            containerColor = ElevatedTintSurface,
            borderColor = CobaltPrimary.copy(alpha = 0.25f),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = selectedService?.name ?: "Select Service",
                  style = MaterialTheme.typography.titleSmall,
                  color = DeepNavyInk,
                  fontWeight = FontWeight.Bold,
                )
                if (selectedAddOns.isNotEmpty()) {
                  Text(
                    text = "+ ${selectedAddOns.joinToString(", ") { it.shortLabel }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CobaltPrimary,
                  )
                }
                Text(
                  text = "${formatFriendlyDate(scheduledDate)} at ${formatMinutesAsTime(selectedSlotMinutes)} (~${totalMinutes}m)",
                  style = MaterialTheme.typography.bodySmall,
                  color = SlateSecondaryInk,
                )
              }
              Text(
                text = formatZar(totalZar),
                style = MaterialTheme.typography.headlineSmall,
                color = CobaltPrimary,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = AquaContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = AquaSecondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Online bookings are submitted as pending requests for manager approval.",
                  style = MaterialTheme.typography.bodySmall,
                  color = DeepNavyInk,
                )
              }
            }

            if (validationError != null) {
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = validationError.orEmpty(),
                color = CrimsonAlert,
                style = MaterialTheme.typography.bodySmall,
              )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = {
                val srv = selectedService
                when {
                  srv == null -> validationError = "Please select a wash package."
                  !selectedSlotIsAvailable -> validationError = "Choose an available bay time slot."
                  customerName.trim().isEmpty() -> validationError = "Enter your full name."
                  customerPhone.trim().isEmpty() -> validationError = "Enter your mobile number."
                  carDetails.trim().isEmpty() -> validationError = "Enter your vehicle make & model."
                  else -> {
                    val submittedCustomerName = customerName.trim()
                    onSubmitBookingRequest(
                      submittedCustomerName,
                      customerPhone.trim(),
                      carDetails.trim(),
                      carPlate.trim().uppercase(),
                      srv,
                      selectedAddOns,
                      scheduledDate,
                      selectedSlotMinutes,
                      notes.trim(),
                    ) {
                      notes = ""
                      selectedAddOnIds.clear()
                      if (isKiosk) {
                        kioskConfirmationName = submittedCustomerName
                        customerName = ""
                        customerPhone = ""
                        carDetails = ""
                        carPlate = ""
                      } else {
                        selectedTab = 1
                      }
                    }
                  }
                }
              },
              enabled = !isBusy,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_online_booking_button"),
            ) {
              if (isBusy) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(Icons.Default.EventAvailable, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Submit Booking Request", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    } else {
      // Customer's "My Bookings" tab
      val myBookings = state.bookings
      if (myBookings.isEmpty()) {
        item {
          EmptyStateCard(
            title = "No Online Bookings Yet",
            message = "Pick a wash package and open time slot on the Book a Wash tab to send your first request.",
            icon = Icons.Default.LocalCarWash,
            actionLabel = "Book a Wash",
            actionTag = "empty_customer_book_btn",
            onAction = { selectedTab = 0 },
          )
        }
      } else {
        items(myBookings, key = { it.id }) { booking ->
          CustomerBookingStatusCard(
            booking = booking,
            isBusy = isBusy,
            onCancelPending = { onCancelPendingBooking(booking.id) },
          )
        }
      }
    }

    item { Spacer(modifier = Modifier.height(64.dp)) }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerBookingStatusCard(
  booking: Booking,
  isBusy: Boolean,
  onCancelPending: () -> Unit,
) {
  val status = booking.statusEnum()
  DaylightCard(modifier = Modifier.testTag("customer_booking_card_${booking.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "${formatFriendlyDate(booking.scheduledDate)} · ${formatMinutesAsTime(booking.startTimeMinutes)}",
        style = MaterialTheme.typography.labelLarge,
        color = CobaltPrimary,
        fontWeight = FontWeight.Bold,
      )
      BookingStatusPill(status = status)
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "${booking.carDetails}${if (booking.carPlate.isNotBlank()) " · ${booking.carPlate}" else ""}",
      style = MaterialTheme.typography.titleMedium,
      color = DeepNavyInk,
      fontWeight = FontWeight.SemiBold,
    )
    Text(
      text = buildString {
        append(booking.serviceName)
        if (booking.addOnNames.isNotEmpty()) append(" + ${booking.addOnNames.joinToString(", ")}")
        append(" · ${formatZar(booking.servicePriceZar)}")
      },
      style = MaterialTheme.typography.bodyMedium,
      color = SlateSecondaryInk,
    )
    if (booking.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Your note: ${booking.notes}",
        style = MaterialTheme.typography.bodySmall,
        color = SlateSecondaryInk,
      )
    }

    if (booking.inspectionDone) {
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatusPill(
          text = if (booking.inspectionZones.isEmpty()) "Pre-Wash Check: All Clean" else "Pre-Wash Check: ${booking.inspectionZones.size} zone(s)",
          foreground = AquaSecondary,
          background = AquaContainer,
        )
      }
      if (booking.inspectionSignature.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        SignaturePreviewBox(
          encodedSignature = booking.inspectionSignature,
          signedBy = booking.inspectionSignedBy,
        )
      }
    }

    if (status == BookingStatus.PENDING_APPROVAL) {
      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = CrispBorder)
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Waiting for manager confirmation",
          style = MaterialTheme.typography.bodySmall,
          color = AquaSecondary,
          modifier = Modifier.weight(1f),
        )
        OutlinedButton(
          onClick = onCancelPending,
          enabled = !isBusy,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
          border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
          modifier = Modifier.height(48.dp).testTag("cancel_pending_btn_${booking.id}"),
        ) {
          Text("Cancel Request")
        }
      }
    }
  }
}
