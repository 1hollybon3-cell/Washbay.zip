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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingSource
import com.example.data.BookingStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.StaffProfile
import com.example.data.UserRole
import com.example.data.addDaysIsoDate
import com.example.data.formatFriendlyDate
import com.example.data.formatMinutesAsTime
import com.example.data.formatZar
import com.example.data.isDateWithinNext7Days
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StatusPill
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
import com.example.ui.viewmodel.DateFilter
import com.example.ui.viewmodel.ShopDashboardState

@Composable
fun BookingsScreen(
  state: ShopDashboardState,
  dateFilter: DateFilter,
  customDate: String,
  statusFilter: BookingStatus?,
  onDateFilterChange: (DateFilter) -> Unit,
  onCustomDateChange: (String) -> Unit,
  onStatusFilterChange: (BookingStatus?) -> Unit,
  onNewBooking: () -> Unit,
  onEditBooking: (Booking) -> Unit,
  onStatusChange: (Booking, BookingStatus) -> Unit,
  onApprovePending: (Booking) -> Unit,
  onDeclinePending: (Booking) -> Unit,
  onAssignStaff: (Booking, StaffProfile?) -> Unit,
  onUpdatePayment: (Booking, PaymentStatus, PaymentMethod) -> Unit,
  onInspectBooking: (Booking) -> Unit,
) {
  val isManager = state.effectiveRole == UserRole.MANAGER
  val today = state.todayDate
  var paymentDialogBooking by remember { mutableStateOf<Booking?>(null) }
  var assignDialogBooking by remember { mutableStateOf<Booking?>(null) }

  val filteredBookings = remember(state.visibleBookings, dateFilter, customDate, statusFilter, today) {
    state.visibleBookings.filter { booking ->
      val dateOk = when (dateFilter) {
        DateFilter.TODAY -> booking.scheduledDate == today
        DateFilter.NEXT_7_DAYS -> booking.scheduledDate == today || isDateWithinNext7Days(booking.scheduledDate, today)
        DateFilter.ALL -> true
        DateFilter.CUSTOM -> booking.scheduledDate == customDate
      }
      val statusOk = statusFilter == null || booking.statusEnum() == statusFilter
      dateOk && statusOk
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Filter Bar
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(DateFilter.entries) { df ->
          FilterChip(
            selected = dateFilter == df,
            onClick = { onDateFilterChange(df) },
            label = {
              Text(
                if (df == DateFilter.CUSTOM && dateFilter == DateFilter.CUSTOM) customDate else df.label
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = CobaltContainer,
              selectedLabelColor = DeepCobaltInk,
            ),
            modifier = Modifier.testTag("filter_date_${df.name.lowercase()}"),
          )
        }
      }

      if (dateFilter == DateFilter.CUSTOM) {
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val dayChoices = (-3..7).map { addDaysIsoDate(today, it) }
          items(dayChoices) { iso ->
            FilterChip(
              selected = customDate == iso,
              onClick = { onCustomDateChange(iso) },
              label = { Text(formatFriendlyDate(iso).substringBefore(" (")) },
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = statusFilter == null,
            onClick = { onStatusFilterChange(null) },
            label = { Text("All Statuses") },
          )
        }
        items(BookingStatus.entries) { st ->
          FilterChip(
            selected = statusFilter == st,
            onClick = { onStatusFilterChange(st) },
            label = { Text(st.label) },
            modifier = Modifier.testTag("filter_status_${st.name.lowercase()}"),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (isManager) {
        item {
          Button(
            onClick = onNewBooking,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("bookings_add_button"),
          ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Booking Manually", fontWeight = FontWeight.Bold)
          }
        }
      }

      if (filteredBookings.isEmpty()) {
        item {
          EmptyStateCard(
            title = "No matching bookings",
            message = "Try changing the date or status filter, or add a new carwash booking.",
            actionLabel = if (isManager) "New Booking" else null,
            onAction = if (isManager) onNewBooking else null,
          )
        }
      } else {
        items(filteredBookings, key = { it.id }) { booking ->
          FullBookingCard(
            booking = booking,
            isManager = isManager,
            staffShareZar = state.effectiveShare(booking),
            onEdit = { onEditBooking(booking) },
            onStatusChange = { status -> onStatusChange(booking, status) },
            onApprovePending = { onApprovePending(booking) },
            onDeclinePending = { onDeclinePending(booking) },
            onAssignClick = { assignDialogBooking = booking },
            onPaymentClick = { paymentDialogBooking = booking },
            onInspectClick = { onInspectBooking(booking) },
          )
        }
      }
      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }

  paymentDialogBooking?.let { target ->
    PaymentRecordDialog(
      booking = target,
      onDismiss = { paymentDialogBooking = null },
      onSave = { pStatus, pMethod ->
        onUpdatePayment(target, pStatus, pMethod)
        paymentDialogBooking = null
      },
    )
  }

  assignDialogBooking?.let { target ->
    AssignStaffDialog(
      booking = target,
      staffList = state.staffList.filter { it.active },
      onDismiss = { assignDialogBooking = null },
      onSelect = { staff ->
        onAssignStaff(target, staff)
        assignDialogBooking = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullBookingCard(
  booking: Booking,
  isManager: Boolean,
  staffShareZar: Double,
  onEdit: () -> Unit,
  onStatusChange: (BookingStatus) -> Unit,
  onApprovePending: () -> Unit,
  onDeclinePending: () -> Unit,
  onAssignClick: () -> Unit,
  onPaymentClick: () -> Unit,
  onInspectClick: () -> Unit,
) {
  val status = booking.statusEnum()
  val source = booking.bookingSourceEnum()
  val isPending = status == BookingStatus.PENDING_APPROVAL
  val canStaffEdit = status == BookingStatus.BOOKED || status == BookingStatus.IN_PROGRESS

  DaylightCard(modifier = Modifier.testTag("booking_card_${booking.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${formatFriendlyDate(booking.scheduledDate)} · ${formatMinutesAsTime(booking.startTimeMinutes)} (${booking.durationMinutes}m)",
          style = MaterialTheme.typography.labelLarge,
          color = CobaltPrimary,
        )
        Text(
          text = booking.customerName,
          style = MaterialTheme.typography.titleLarge,
          color = DeepNavyInk,
        )
      }
      if (isManager) {
        IconButton(
          onClick = onEdit,
          modifier = Modifier.testTag("edit_booking_${booking.id}"),
        ) {
          Icon(Icons.Default.Edit, contentDescription = "Edit booking", tint = SlateSecondaryInk)
        }
      }
    }

    if (booking.customerPhone.isNotBlank()) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = SlateSecondaryInk)
        Spacer(modifier = Modifier.width(6.dp))
        Text(booking.customerPhone, style = MaterialTheme.typography.bodySmall, color = SlateSecondaryInk)
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "${booking.carDetails}${if (booking.carPlate.isNotBlank()) " · Plate: ${booking.carPlate}" else ""}",
      style = MaterialTheme.typography.bodyLarge,
      color = DeepNavyInk,
      fontWeight = FontWeight.Medium,
    )
    Text(
      text = "${booking.serviceName} · ${if (booking.loyaltyRedeemed) "Free Loyalty Reward" else formatZar(booking.servicePriceZar)}",
      style = MaterialTheme.typography.titleMedium,
      color = if (booking.loyaltyRedeemed) EmeraldGreen else CobaltPrimary,
    )
    if (booking.addOnNames.isNotEmpty()) {
      Text(
        text = "+ ${booking.addOnNames.joinToString(", ")}",
        style = MaterialTheme.typography.bodySmall,
        color = CobaltPrimary,
        fontWeight = FontWeight.Medium,
      )
    }
    Text(
      text = "Staff: ${booking.assignedStaffName.ifBlank { "Unassigned" }}" +
        if (staffShareZar > 0.0) " · Share: ${formatZar(staffShareZar)}" else "",
      style = MaterialTheme.typography.bodySmall,
      color = SlateSecondaryInk,
    )
    if (booking.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Note: ${booking.notes}",
        style = MaterialTheme.typography.bodySmall,
        color = SlateSecondaryInk,
      )
    }

    if (booking.inspectionDone) {
      Spacer(modifier = Modifier.height(6.dp))
      val summaryParts = buildList {
        if (booking.inspectionZones.isNotEmpty()) add("Zones: ${booking.inspectionZones.joinToString(" · ")}")
        if (booking.inspectionFlags.isNotEmpty()) add(booking.inspectionFlags.joinToString(", "))
        if (booking.inspectionNotes.isNotBlank()) add(booking.inspectionNotes)
      }
      Text(
        text = if (summaryParts.isEmpty()) {
          "Pre-wash check: Clean (by ${booking.inspectedBy.ifBlank { "Team" }})"
        } else {
          "Pre-wash check (${booking.inspectedBy.ifBlank { "Team" }}): ${summaryParts.joinToString(" — ")}"
        },
        style = MaterialTheme.typography.bodySmall,
        color = AquaSecondary,
      )
      if (booking.inspectionSignature.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        SignaturePreviewBox(
          encodedSignature = booking.inspectionSignature,
          signedBy = booking.inspectionSignedBy,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      BookingStatusPill(status = status)
      if (source != BookingSource.SHOP) {
        StatusPill(
          text = "${source.label} Request",
          foreground = CobaltPrimary,
          background = CobaltContainer,
        )
      }
      PaymentStatusPill(
        paymentStatus = booking.paymentStatusEnum(),
        paymentMethod = booking.paymentMethodEnum(),
      )
      if (booking.inspectionDone) {
        StatusPill(
          text = if (booking.inspectionZones.isEmpty() && booking.inspectionFlags.isEmpty()) {
            "Inspected · Clean"
          } else {
            "Inspected (${booking.inspectionZones.size + booking.inspectionFlags.size})"
          },
          foreground = AquaSecondary,
          background = AquaContainer,
        )
      }
      if (booking.inventoryDeducted) {
        StatusPill(
          text = "Stock Deducted",
          foreground = CobaltPrimary,
          background = CobaltContainer,
        )
      }
      if (booking.loyaltyRedeemed) {
        StatusPill(
          text = "Loyalty Free",
          foreground = EmeraldGreen,
          background = EmeraldSurface,
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = CrispBorder)
    Spacer(modifier = Modifier.height(10.dp))

    if (isPending && isManager) {
      Text(
        text = "Pending Online / Kiosk Request",
        style = MaterialTheme.typography.labelMedium,
        color = AquaSecondary,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = onDeclinePending,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
          modifier = Modifier.weight(1f).height(48.dp).testTag("decline_pending_btn_${booking.id}"),
        ) {
          Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Decline")
        }
        Button(
          onClick = onApprovePending,
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
          modifier = Modifier.weight(1f).height(48.dp).testTag("approve_pending_btn_${booking.id}"),
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Approve Slot")
        }
      }
    } else if (isManager || canStaffEdit) {
      OutlinedButton(
        onClick = onInspectClick,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspect_btn_${booking.id}"),
      ) {
        Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp), tint = AquaSecondary)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (booking.inspectionDone) "View / Update Pre-Wash Inspection" else "Pre-Wash Inspection (Required to Start)",
          color = AquaSecondary,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = "Update Job Status",
        style = MaterialTheme.typography.labelMedium,
        color = SlateSecondaryInk,
      )
      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(
          BookingStatus.IN_PROGRESS to AmberWarning,
          BookingStatus.COMPLETED to EmeraldGreen,
          BookingStatus.CANCELLED to CrimsonAlert,
          BookingStatus.NO_SHOW to SlateSecondaryInk,
        ).forEach { (targetStatus, tint) ->
          val active = status == targetStatus
          OutlinedButton(
            onClick = { onStatusChange(targetStatus) },
            enabled = !active,
            modifier = Modifier.height(48.dp).testTag("status_btn_${targetStatus.name.lowercase()}_${booking.id}"),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = if (active) DeepNavyInk else tint,
            ),
          ) {
            Text(targetStatus.label)
          }
        }
      }
    }

    if (isManager && !isPending) {
      Spacer(modifier = Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = onAssignClick,
          modifier = Modifier.weight(1f).height(48.dp).testTag("assign_staff_btn_${booking.id}"),
        ) {
          Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Assign Staff")
        }
        Button(
          onClick = onPaymentClick,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (booking.paymentStatusEnum() == PaymentStatus.PAID) EmeraldGreen else CobaltPrimary
          ),
          modifier = Modifier.weight(1f).height(48.dp).testTag("payment_btn_${booking.id}"),
        ) {
          Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (booking.paymentStatusEnum() == PaymentStatus.PAID) "Payment" else "Mark Paid")
        }
      }
    }
  }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentRecordDialog(
  booking: Booking,
  onDismiss: () -> Unit,
  onSave: (PaymentStatus, PaymentMethod) -> Unit,
) {
  var status by remember { mutableStateOf(PaymentStatus.PAID) }
  var method by remember {
    mutableStateOf(
      if (booking.paymentMethodEnum() == PaymentMethod.NONE) PaymentMethod.CASH else booking.paymentMethodEnum()
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Payment · ${formatZar(booking.servicePriceZar)}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = buildString {
            append("${booking.customerName} — ${booking.serviceName}")
            if (booking.addOnNames.isNotEmpty()) {
              append(" + ${booking.addOnNames.joinToString(", ")}")
            }
          },
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondaryInk,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PaymentStatus.entries.forEach { ps ->
            FilterChip(
              selected = status == ps,
              onClick = { status = ps },
              label = { Text(ps.label) },
            )
          }
        }
        if (status == PaymentStatus.PAID) {
          Text("Payment Method", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(PaymentMethod.CASH, PaymentMethod.CARD, PaymentMethod.TRANSFER, PaymentMethod.OTHER).forEach { pm ->
              FilterChip(
                selected = method == pm,
                onClick = { method = pm },
                label = { Text(pm.label) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(status, method) },
        modifier = Modifier.testTag("confirm_payment_button"),
      ) {
        Text("Save Payment")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun AssignStaffDialog(
  booking: Booking,
  staffList: List<StaffProfile>,
  onDismiss: () -> Unit,
  onSelect: (StaffProfile?) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Assign Staff") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onSelect(null) },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Unassigned")
        }
        if (staffList.isEmpty()) {
          Text(
            text = "No active staff profiles yet. Add staff in Staff & Pay.",
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
          )
        } else {
          staffList.forEach { staff ->
            Button(
              onClick = { onSelect(staff) },
              modifier = Modifier.fillMaxWidth().height(48.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (booking.assignedStaffId == staff.id) CobaltPrimary else CobaltContainer,
                contentColor = if (booking.assignedStaffId == staff.id) MaterialTheme.colorScheme.onPrimary else DeepCobaltInk,
              ),
            ) {
              Text("${staff.name} (${staff.roleTitle})")
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
