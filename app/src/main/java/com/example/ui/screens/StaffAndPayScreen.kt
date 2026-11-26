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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.CommissionType
import com.example.data.PaymentStatus
import com.example.data.StaffProfile
import com.example.data.UserRole
import com.example.data.formatFriendlyDate
import com.example.data.formatZar
import com.example.data.isDateInCurrentWeek
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiStatCard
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
import com.example.ui.viewmodel.StaffShareSummary

enum class StaffPayoutFilter(val label: String) {
  ALL("All"),
  UNPAID_DUE("Unpaid Due"),
  SETTLED("Settled"),
  ACTIVE_ONLY("Active Only"),
}

@Composable
fun StaffAndPayScreen(
  state: ShopDashboardState,
  onSaveStaff: (
    existing: StaffProfile?,
    name: String,
    phone: String,
    roleTitle: String,
    active: Boolean,
    linkedEmail: String,
    commissionType: CommissionType,
    commissionValue: Double,
  ) -> Unit,
  onMarkAllSharesPaid: (staffName: String, bookings: List<Booking>) -> Unit,
  onToggleSingleSharePaid: (booking: Booking, paid: Boolean) -> Unit,
  onSwitchBayMode: (staffId: String) -> Unit,
) {
  if (state.effectiveRole == UserRole.STAFF) {
    StaffOwnEarningsView(state = state)
    return
  }

  var showAddDialog by remember { mutableStateOf(false) }
  var editingStaff by remember { mutableStateOf<StaffProfile?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var payoutFilter by remember { mutableStateOf(StaffPayoutFilter.ALL) }

  val staffMap = remember(state.staffList) { state.staffList.associateBy { it.id } }

  val filteredSummaries = remember(state.staffShareSummaries, searchQuery, payoutFilter) {
    val q = searchQuery.trim().lowercase()
    state.staffShareSummaries.filter { summary ->
      val st = summary.staff
      val matchesSearch = q.isEmpty() ||
        st.name.lowercase().contains(q) ||
        st.roleTitle.lowercase().contains(q) ||
        st.phone.lowercase().contains(q) ||
        st.linkedEmail.lowercase().contains(q)
      val matchesFilter = when (payoutFilter) {
        StaffPayoutFilter.ALL -> true
        StaffPayoutFilter.UNPAID_DUE -> summary.allTimeUnpaidShareZar > 0.0
        StaffPayoutFilter.SETTLED -> summary.allTimeUnpaidShareZar <= 0.0
        StaffPayoutFilter.ACTIVE_ONLY -> st.active
      }
      matchesSearch && matchesFilter
    }
  }

  val totalPendingPayoutZar = remember(state.staffShareSummaries) {
    state.staffShareSummaries.sumOf { it.allTimeUnpaidShareZar }
  }
  val totalAllTimeEarnedZar = remember(state.staffShareSummaries) {
    state.staffShareSummaries.sumOf { it.allTimeShareZar }
  }
  val activeStaffCount = remember(state.staffList) {
    state.staffList.count { it.active }
  }

  val filteredCompletedLedger = remember(state.bookings, state.staffList, searchQuery, payoutFilter) {
    val q = searchQuery.trim().lowercase()
    state.bookings
      .filter { b ->
        b.statusEnum() == BookingStatus.COMPLETED &&
          b.assignedStaffId.isNotBlank() &&
          state.effectiveShare(b) > 0.0
      }
      .filter { b ->
        val matchesSearch = q.isEmpty() ||
          b.assignedStaffName.lowercase().contains(q) ||
          b.serviceName.lowercase().contains(q) ||
          b.carDetails.lowercase().contains(q) ||
          b.customerName.lowercase().contains(q)
        val matchesFilter = when (payoutFilter) {
          StaffPayoutFilter.ALL -> true
          StaffPayoutFilter.UNPAID_DUE -> !b.staffSharePaid
          StaffPayoutFilter.SETTLED -> b.staffSharePaid
          StaffPayoutFilter.ACTIVE_ONLY -> staffMap[b.assignedStaffId]?.active ?: true
        }
        matchesSearch && matchesFilter
      }
      .sortedByDescending { it.scheduledDate }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Default.Close, contentDescription = "Clear search")
            }
          }
        },
        placeholder = { Text("Search employee, role, phone, or email...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("staff_search_input"),
      )

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(StaffPayoutFilter.entries) { filter ->
          val count = when (filter) {
            StaffPayoutFilter.ALL -> state.staffShareSummaries.size
            StaffPayoutFilter.UNPAID_DUE -> state.staffShareSummaries.count { it.allTimeUnpaidShareZar > 0.0 }
            StaffPayoutFilter.SETTLED -> state.staffShareSummaries.count { it.allTimeUnpaidShareZar <= 0.0 }
            StaffPayoutFilter.ACTIVE_ONLY -> activeStaffCount
          }
          FilterChip(
            selected = payoutFilter == filter,
            onClick = { payoutFilter = filter },
            label = { Text("${filter.label} ($count)") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = CobaltContainer,
              selectedLabelColor = DeepCobaltInk,
            ),
            modifier = Modifier.testTag("staff_filter_${filter.name.lowercase()}"),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
          KpiStatCard(
            title = "Team Directory",
            value = "$activeStaffCount active",
            subtitle = "${state.staffList.size} total employees",
            icon = Icons.Default.People,
            accentColor = CobaltPrimary,
            accentContainer = CobaltContainer,
            modifier = Modifier.weight(1f),
          )
          KpiStatCard(
            title = "Pending Payouts",
            value = formatZar(totalPendingPayoutZar),
            subtitle = "${formatZar(totalAllTimeEarnedZar)} total earned",
            icon = Icons.Default.Payments,
            accentColor = if (totalPendingPayoutZar > 0.0) AmberWarning else EmeraldGreen,
            accentContainer = if (totalPendingPayoutZar > 0.0) AmberSurface else EmeraldSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }

      item {
        Button(
          onClick = { showAddDialog = true },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("add_staff_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Add Staff Member", fontWeight = FontWeight.Bold)
        }
      }

      if (filteredSummaries.isEmpty()) {
        item {
          EmptyStateCard(
            title = if (state.staffShareSummaries.isEmpty()) "No staff profiles yet" else "No matching employees",
            message = if (state.staffShareSummaries.isEmpty()) {
              "Add wash bay staff with percentage or fixed ZAR commission rates to calculate earnings on completed jobs."
            } else {
              "Try clearing your search or switching the payout status filter."
            },
            icon = Icons.Default.People,
            actionLabel = if (state.staffShareSummaries.isEmpty()) "Add Staff Member" else null,
            onAction = if (state.staffShareSummaries.isEmpty()) {
              { showAddDialog = true }
            } else null,
          )
        }
      } else {
        items(filteredSummaries, key = { it.staff.id }) { summary ->
          StaffSummaryCard(
            summary = summary,
            onEdit = { editingStaff = summary.staff },
            onMarkPaid = { onMarkAllSharesPaid(summary.staff.name, summary.unpaidBookings) },
            onBayMode = { onSwitchBayMode(summary.staff.id) },
          )
        }
      }

      if (filteredCompletedLedger.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Completed Jobs Commission Ledger (${filteredCompletedLedger.size})",
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
        }
        items(filteredCompletedLedger.take(30), key = { "share_${it.id}" }) { b ->
          val share = state.effectiveShare(b)
          val staff = staffMap[b.assignedStaffId]
          val rateText = when {
            staff == null -> "Share"
            staff.commissionTypeEnum() == CommissionType.PERCENTAGE ->
              "${formatCommissionPercent(staff.commissionValue)}%"
            else -> "Fixed"
          }
          val customerPaid = b.paymentStatusEnum() == PaymentStatus.PAID

          DaylightCard(modifier = Modifier.testTag("ledger_card_${b.id}")) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = buildString {
                    append("${b.assignedStaffName} · ${b.serviceName}")
                    if (b.addOnNames.isNotEmpty()) append(" + ${b.addOnNames.joinToString(", ")}")
                  },
                  style = MaterialTheme.typography.titleSmall,
                  color = DeepNavyInk,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "${formatFriendlyDate(b.scheduledDate)} · ${b.carDetails}",
                  style = MaterialTheme.typography.bodySmall,
                  color = SlateSecondaryInk,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Job ${formatZar(b.servicePriceZar)} × $rateText = ${formatZar(share)}",
                  style = MaterialTheme.typography.labelLarge,
                  color = CobaltPrimary,
                  fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatusPill(
                  text = if (customerPaid) "Customer Paid" else "Customer Unpaid",
                  foreground = if (customerPaid) EmeraldGreen else AmberWarning,
                  background = if (customerPaid) EmeraldSurface else AmberSurface,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              OutlinedButton(
                onClick = { onToggleSingleSharePaid(b, !b.staffSharePaid) },
                modifier = Modifier.height(48.dp).testTag("toggle_share_paid_${b.id}"),
              ) {
                Text(
                  text = if (b.staffSharePaid) "Paid" else "Mark Paid",
                  color = if (b.staffSharePaid) EmeraldGreen else CobaltPrimary,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }

  if (showAddDialog) {
    StaffFormDialog(
      existing = null,
      onDismiss = { showAddDialog = false },
      onSave = { n, p, r, active, email, cType, cVal ->
        onSaveStaff(null, n, p, r, active, email, cType, cVal)
        showAddDialog = false
      },
    )
  }

  editingStaff?.let { target ->
    StaffFormDialog(
      existing = target,
      onDismiss = { editingStaff = null },
      onSave = { n, p, r, active, email, cType, cVal ->
        onSaveStaff(target, n, p, r, active, email, cType, cVal)
        editingStaff = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffSummaryCard(
  summary: StaffShareSummary,
  onEdit: () -> Unit,
  onMarkPaid: () -> Unit,
  onBayMode: () -> Unit,
) {
  val staff = summary.staff
  val rateLabel = if (staff.commissionTypeEnum() == CommissionType.PERCENTAGE) {
    "${formatCommissionPercent(staff.commissionValue)}% of total job price"
  } else {
    "${formatZar(staff.commissionValue)} fixed / wash"
  }
  val hasUnpaid = summary.allTimeUnpaidShareZar > 0.0

  DaylightCard(modifier = Modifier.testTag("staff_card_${staff.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = staff.name,
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
          StatusPill(
            text = if (staff.active) "Active" else "Inactive",
            foreground = if (staff.active) EmeraldGreen else SlateSecondaryInk,
            background = if (staff.active) EmeraldSurface else CrispBorder,
          )
          StatusPill(
            text = if (hasUnpaid) "Unpaid Due" else "Settled",
            foreground = if (hasUnpaid) AmberWarning else EmeraldGreen,
            background = if (hasUnpaid) AmberSurface else EmeraldSurface,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${staff.roleTitle} · $rateLabel",
          style = MaterialTheme.typography.bodyMedium,
          color = CobaltPrimary,
          fontWeight = FontWeight.Medium,
        )
        if (staff.phone.isNotBlank() || staff.linkedEmail.isNotBlank()) {
          Text(
            text = listOfNotNull(
              staff.phone.takeIf { it.isNotBlank() },
              staff.linkedEmail.takeIf { it.isNotBlank() },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
          )
        }
      }
      IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_staff_${staff.id}")) {
        Icon(Icons.Default.Edit, contentDescription = "Edit staff", tint = SlateSecondaryInk)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    HorizontalDivider(color = CrispBorder)
    Spacer(modifier = Modifier.height(10.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Column {
        Text("Today's Earnings", style = MaterialTheme.typography.labelSmall, color = SlateSecondaryInk)
        Text(
          text = formatZar(summary.todayShareZar),
          style = MaterialTheme.typography.titleMedium,
          color = DeepNavyInk,
          fontWeight = FontWeight.Bold,
        )
      }
      Column {
        Text("7-Day Earnings", style = MaterialTheme.typography.labelSmall, color = SlateSecondaryInk)
        Text(
          text = formatZar(summary.weeklyShareZar),
          style = MaterialTheme.typography.titleMedium,
          color = DeepNavyInk,
          fontWeight = FontWeight.Bold,
        )
      }
      Column(horizontalAlignment = Alignment.End) {
        Text("All-Time Earned", style = MaterialTheme.typography.labelSmall, color = SlateSecondaryInk)
        Text(
          text = formatZar(summary.allTimeShareZar),
          style = MaterialTheme.typography.titleMedium,
          color = CobaltPrimary,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "${summary.totalCarsWashedAllTime} completed jobs · Total job value ${formatZar(summary.totalJobValueAllTimeZar)}",
        style = MaterialTheme.typography.bodySmall,
        color = SlateSecondaryInk,
      )
      Text(
        text = if (hasUnpaid) "Due: ${formatZar(summary.allTimeUnpaidShareZar)}" else "R 0.00 due",
        style = MaterialTheme.typography.labelMedium,
        color = if (hasUnpaid) AmberWarning else EmeraldGreen,
        fontWeight = FontWeight.Bold,
      )
    }

    Spacer(modifier = Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      if (staff.active) {
        OutlinedButton(
          onClick = onBayMode,
          modifier = Modifier.weight(1f).height(48.dp).testTag("bay_mode_btn_${staff.id}"),
        ) {
          Text("Bay View")
        }
      }
      Button(
        onClick = onMarkPaid,
        enabled = summary.unpaidBookings.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (summary.unpaidBookings.isNotEmpty()) EmeraldGreen else CrispBorder
        ),
        modifier = Modifier.weight(1.3f).height(48.dp).testTag("pay_staff_btn_${staff.id}"),
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          if (summary.unpaidBookings.isNotEmpty()) {
            "Pay ${formatZar(summary.allTimeUnpaidShareZar)}"
          } else {
            "All Paid"
          }
        )
      }
    }
  }
}

@Composable
private fun StaffOwnEarningsView(state: ShopDashboardState) {
  val today = state.todayDate
  val completedJobs = state.visibleBookings.filter {
    it.statusEnum() == BookingStatus.COMPLETED
  }
  val todayShare = completedJobs.filter { it.scheduledDate == today }.sumOf { state.effectiveShare(it) }
  val weeklyShare = completedJobs.filter { isDateInCurrentWeek(it.scheduledDate, today) }.sumOf { state.effectiveShare(it) }
  val unpaidTotal = completedJobs.filter { !it.staffSharePaid }.sumOf { state.effectiveShare(it) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        KpiStatCard(
          title = "Today's Share",
          value = formatZar(todayShare),
          subtitle = "Completed washes",
          icon = Icons.Default.Payments,
          accentColor = CobaltPrimary,
          accentContainer = CobaltContainer,
          modifier = Modifier.weight(1f),
        )
        KpiStatCard(
          title = "Weekly Share",
          value = formatZar(weeklyShare),
          subtitle = "${formatZar(unpaidTotal)} pending payout",
          icon = Icons.Default.CheckCircle,
          accentColor = AquaSecondary,
          accentContainer = AquaContainer,
          modifier = Modifier.weight(1f),
        )
      }
    }

    if (completedJobs.isEmpty()) {
      item {
        EmptyStateCard(
          title = "No completed washes yet",
          message = "Your commission is calculated automatically once an assigned wash is marked Completed.",
          icon = Icons.Default.Payments,
        )
      }
    } else {
      items(completedJobs.sortedByDescending { it.scheduledDate }, key = { it.id }) { b ->
        DaylightCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = buildString {
                  append("${formatFriendlyDate(b.scheduledDate)} · ${b.serviceName}")
                  if (b.addOnNames.isNotEmpty()) append(" + ${b.addOnNames.joinToString(", ")}")
                },
                style = MaterialTheme.typography.titleSmall,
                color = DeepNavyInk,
              )
              Text(
                text = "${b.carDetails} · Job ${formatZar(b.servicePriceZar)} · Share: ${formatZar(state.effectiveShare(b))}",
                style = MaterialTheme.typography.bodySmall,
                color = SlateSecondaryInk,
              )
            }
            StatusPill(
              text = if (b.staffSharePaid) "Paid" else "Pending",
              foreground = if (b.staffSharePaid) EmeraldGreen else AmberWarning,
              background = if (b.staffSharePaid) EmeraldSurface else AmberSurface,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffFormDialog(
  existing: StaffProfile?,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    phone: String,
    roleTitle: String,
    active: Boolean,
    linkedEmail: String,
    commissionType: CommissionType,
    commissionValue: Double,
  ) -> Unit,
) {
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
  var roleTitle by remember { mutableStateOf(existing?.roleTitle ?: "Washer") }
  var active by remember { mutableStateOf(existing?.active ?: true) }
  var linkedEmail by remember { mutableStateOf(existing?.linkedEmail.orEmpty()) }
  var commissionType by remember {
    mutableStateOf(existing?.commissionTypeEnum() ?: CommissionType.PERCENTAGE)
  }
  var commissionText by remember {
    mutableStateOf(existing?.commissionValue?.toString() ?: "25")
  }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Staff Member" else "Edit Staff Profile") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; error = null },
          label = { Text("Full Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("staff_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Phone Number") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("staff_phone_input"),
        )
        OutlinedTextField(
          value = roleTitle,
          onValueChange = { roleTitle = it },
          label = { Text("Role (e.g. Washer, Detailer)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("staff_role_input"),
        )
        OutlinedTextField(
          value = linkedEmail,
          onValueChange = { linkedEmail = it },
          label = { Text("Staff Email (Optional)") },
          placeholder = { Text("worker@example.com") },
          supportingText = { Text("Lets this staff member sign in on their own phone.") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("staff_email_input"),
        )
        Text("Commission Structure", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CommissionType.entries.forEach { ct ->
            FilterChip(
              selected = commissionType == ct,
              onClick = { commissionType = ct },
              label = { Text(ct.label) },
              modifier = Modifier.testTag("commission_type_${ct.name.lowercase()}"),
            )
          }
        }
        OutlinedTextField(
          value = commissionText,
          onValueChange = { commissionText = it; error = null },
          label = {
            Text(
              if (commissionType == CommissionType.PERCENTAGE) "Share Percentage (%)"
              else "Fixed Share per Wash (ZAR)"
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("staff_commission_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Active for Assignments", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = active, onCheckedChange = { active = it })
        }
        if (error != null) {
          Text(error.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val valNum = commissionText.trim().toDoubleOrNull()
          when {
            name.trim().isEmpty() -> error = "Staff name is required."
            valNum == null || valNum < 0.0 -> error = "Enter a valid non-negative commission value."
            commissionType == CommissionType.PERCENTAGE && valNum > 100.0 ->
              error = "Percentage cannot exceed 100%."
            else -> onSave(name, phone, roleTitle, active, linkedEmail, commissionType, valNum)
          }
        },
        modifier = Modifier.testTag("save_staff_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

private fun formatCommissionPercent(value: Double): String {
  return if (value % 1.0 == 0.0) value.toInt().toString()
  else String.format(java.util.Locale.US, "%.1f", value)
}

