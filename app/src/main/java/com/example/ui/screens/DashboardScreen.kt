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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.UserRole
import com.example.data.formatFriendlyDate
import com.example.data.formatMinutesAsTime
import com.example.data.formatZar
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiStatCard
import com.example.ui.components.LowStockAlertBanner
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AquaContainer
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

@Composable
fun DashboardScreen(
  state: ShopDashboardState,
  onNewBooking: () -> Unit,
  onViewAllBookings: () -> Unit,
  onViewUpcoming7Days: () -> Unit,
  onReviewPendingRequests: () -> Unit,
  onApprovePendingBooking: (Booking) -> Unit,
  onDeclinePendingBooking: (Booking) -> Unit,
  onOpenInventory: () -> Unit,
  onOpenStaffPay: () -> Unit,
  onOpenFinance: () -> Unit,
  onQuickStatusChange: (Booking, BookingStatus) -> Unit,
  onInspectBooking: (Booking) -> Unit,
  onOpenBookingDetail: (Booking) -> Unit,
) {
  val isManager = state.effectiveRole == UserRole.MANAGER
  val todays = state.todaysBookings
  val upcoming7 = state.upcoming7DaysBookings
  val pendingApprovals = state.pendingApprovalBookings
  val lowStock = state.lowStockItems
  val todayMetrics = state.todayFinancialMetrics

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Pending online/kiosk booking requests (Manager only)
    if (isManager && pendingApprovals.isNotEmpty()) {
      item {
        DaylightCard(
          containerColor = AquaContainer,
          borderColor = AquaSecondary.copy(alpha = 0.45f),
          modifier = Modifier.testTag("pending_approvals_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Online Booking Requests (${pendingApprovals.size})",
                style = MaterialTheme.typography.titleSmall,
                color = AquaSecondary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Approve to reserve bay slots or decline unavailable requests.",
                style = MaterialTheme.typography.bodySmall,
                color = DeepNavyInk,
              )
            }
            TextButton(
              onClick = onReviewPendingRequests,
              modifier = Modifier.testTag("review_pending_requests_button"),
            ) {
              Text("Review All")
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          pendingApprovals.take(3).forEach { req ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = PureCardSurface,
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text(
                  text = "${formatFriendlyDate(req.scheduledDate)} · ${formatMinutesAsTime(req.startTimeMinutes)} · ${req.bookingSourceEnum().label}",
                  style = MaterialTheme.typography.labelMedium,
                  color = CobaltPrimary,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "${req.customerName} (${req.customerPhone}) · ${req.carDetails}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = DeepNavyInk,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = "${req.serviceName} · ${formatZar(req.servicePriceZar)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = SlateSecondaryInk,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  OutlinedButton(
                    onClick = { onDeclinePendingBooking(req) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("dash_decline_${req.id}"),
                  ) {
                    Text("Decline")
                  }
                  Button(
                    onClick = { onApprovePendingBooking(req) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("dash_approve_${req.id}"),
                  ) {
                    Text("Approve")
                  }
                }
              }
            }
          }
        }
      }
    }

    // Low stock alerts (Manager only)
    if (isManager && lowStock.isNotEmpty()) {
      item {
        val namesPreview = lowStock.take(3).joinToString(", ") { it.name } +
          if (lowStock.size > 3) " +${lowStock.size - 3} more" else ""
        LowStockAlertBanner(
          lowCount = lowStock.size,
          namesPreview = namesPreview,
          onOpenInventory = onOpenInventory,
        )
      }
    }

    // Quick KPI Stats
    item {
      if (isManager) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          KpiStatCard(
            title = "Washes Today",
            value = "${state.washesTodayCount}",
            subtitle = "${state.completedWashesTodayCount} completed",
            icon = Icons.Default.DirectionsCar,
            accentColor = CobaltPrimary,
            accentContainer = CobaltContainer,
            modifier = Modifier.weight(1f),
          )
          KpiStatCard(
            title = "Est. Revenue",
            value = formatZar(state.estimatedRevenueTodayZar),
            subtitle = "${formatZar(state.collectedRevenueTodayZar)} paid",
            icon = Icons.Default.Payments,
            accentColor = EmeraldGreen,
            accentContainer = EmeraldSurface,
            modifier = Modifier.weight(1f),
          )
        }
      } else {
        val myCompletedToday = todays.count { it.statusEnum() == BookingStatus.COMPLETED }
        val myTodayShare = todays
          .filter { it.statusEnum() == BookingStatus.COMPLETED }
          .sumOf { state.effectiveShare(it) }
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          KpiStatCard(
            title = "My Jobs Today",
            value = "${todays.size}",
            subtitle = "$myCompletedToday finished",
            icon = Icons.Default.DirectionsCar,
            accentColor = CobaltPrimary,
            accentContainer = CobaltContainer,
            modifier = Modifier.weight(1f),
          )
          KpiStatCard(
            title = "My Share Today",
            value = formatZar(myTodayShare),
            subtitle = "From completed washes",
            icon = Icons.Default.Payments,
            accentColor = AquaSecondary,
            accentContainer = AquaContainer,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Today's Net Profit & Expenses Summary Banner (Manager)
    if (isManager) {
      item {
        val isPositive = todayMetrics.netProfitZar >= 0.0
        DaylightCard(
          onClick = onOpenFinance,
          modifier = Modifier.testTag("dashboard_net_profit_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isPositive) EmeraldSurface else CrimsonSurface,
              ) {
                Icon(
                  imageVector = Icons.Default.AccountBalanceWallet,
                  contentDescription = null,
                  tint = if (isPositive) EmeraldGreen else CrimsonAlert,
                  modifier = Modifier.padding(10.dp).size(22.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "Today's Net Profit",
                  style = MaterialTheme.typography.labelLarge,
                  color = SlateSecondaryInk,
                )
                Text(
                  text = formatZar(todayMetrics.netProfitZar),
                  style = MaterialTheme.typography.titleLarge,
                  color = if (isPositive) EmeraldGreen else CrimsonAlert,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Shares ${formatZar(todayMetrics.staffSharesZar)} · Expenses ${formatZar(todayMetrics.expensesZar)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = SlateSecondaryInk,
                )
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("P&L", style = MaterialTheme.typography.labelLarge, color = CobaltPrimary)
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Expenses & Profit Reports",
                tint = CobaltPrimary,
              )
            }
          }
        }
      }
    }

    // Manager Quick Action Bar
    if (isManager) {
      item {
        Button(
          onClick = onNewBooking,
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("dashboard_add_booking_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Add New Booking",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    // Today's Bookings Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Today's Bookings (${todays.size})",
          style = MaterialTheme.typography.titleLarge,
          color = DeepNavyInk,
        )
        TextButton(
          onClick = onViewAllBookings,
          modifier = Modifier.testTag("dashboard_view_all_bookings_button"),
        ) {
          Text("See All")
        }
      }
    }

    if (todays.isEmpty()) {
      item {
        EmptyStateCard(
          title = if (isManager) "No bookings yet for today" else "No jobs assigned today",
          message = if (isManager) {
            "Add a walk-in or scheduled carwash booking to get the bays moving."
          } else {
            "Your manager hasn't assigned any washes to you for today yet."
          },
          icon = Icons.Default.DirectionsCar,
          actionLabel = if (isManager) "New Booking" else null,
          actionTag = "empty_today_add_booking",
          onAction = if (isManager) onNewBooking else null,
        )
      }
    } else {
      items(todays, key = { it.id }) { booking ->
        DashboardBookingQuickCard(
          booking = booking,
          onClick = { onOpenBookingDetail(booking) },
          onQuickStatusChange = { status -> onQuickStatusChange(booking, status) },
          onInspectClick = { onInspectBooking(booking) },
        )
      }
    }

    // Today's Staff Shares Summary (Manager)
    if (isManager) {
      item {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Today's Staff Shares",
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
          TextButton(
            onClick = onOpenStaffPay,
            modifier = Modifier.testTag("dashboard_staff_pay_button"),
          ) {
            Text("Manage Payouts")
          }
        }
      }

      val activeStaffSummaries = state.staffShareSummaries.filter {
        it.staff.active || it.todayShareZar > 0.0 || it.carsWashedToday > 0
      }

      if (activeStaffSummaries.isEmpty()) {
        item {
          DaylightCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.People, contentDescription = null, tint = SlateSecondaryInk)
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Add staff members in Staff & Pay to track today's shares.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateSecondaryInk,
              )
            }
          }
        }
      } else {
        item {
          DaylightCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              activeStaffSummaries.forEach { summary ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = summary.staff.name,
                      style = MaterialTheme.typography.titleSmall,
                      color = DeepNavyInk,
                    )
                    Text(
                      text = "${summary.carsWashedToday} completed today",
                      style = MaterialTheme.typography.bodySmall,
                      color = SlateSecondaryInk,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = formatZar(summary.todayShareZar),
                      style = MaterialTheme.typography.titleMedium,
                      color = DeepNavyInk,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text = if (summary.todayUnpaidShareZar > 0.0) {
                        "${formatZar(summary.todayUnpaidShareZar)} unpaid"
                      } else if (summary.todayShareZar > 0.0) {
                        "Settled"
                      } else {
                        "No earnings yet"
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = if (summary.todayUnpaidShareZar > 0.0) AmberWarning else EmeraldGreen,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Upcoming Next 7 Days
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Upcoming (Next 7 Days · ${upcoming7.size})",
          style = MaterialTheme.typography.titleLarge,
          color = DeepNavyInk,
        )
        TextButton(
          onClick = onViewUpcoming7Days,
          modifier = Modifier.testTag("dashboard_upcoming_button"),
        ) {
          Text("Filter 7d")
        }
      }
    }

    if (upcoming7.isEmpty()) {
      item {
        DaylightCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = SlateSecondaryInk)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "No upcoming bookings scheduled for the next 7 days.",
              style = MaterialTheme.typography.bodyMedium,
              color = SlateSecondaryInk,
            )
          }
        }
      }
    } else {
      items(upcoming7.take(6), key = { "up_${it.id}" }) { booking ->
        DaylightCard(onClick = { onOpenBookingDetail(booking) }) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${formatFriendlyDate(booking.scheduledDate)} · ${formatMinutesAsTime(booking.startTimeMinutes)}",
                style = MaterialTheme.typography.labelLarge,
                color = CobaltPrimary,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "${booking.customerName} · ${booking.carDetails}",
                style = MaterialTheme.typography.titleMedium,
                color = DeepNavyInk,
              )
              Text(
                text = buildString {
                  append(booking.serviceName)
                  if (booking.addOnNames.isNotEmpty()) {
                    append(" + ${booking.addOnNames.joinToString(", ")}")
                  }
                  append(" (${formatZar(booking.servicePriceZar)})")
                },
                style = MaterialTheme.typography.bodySmall,
                color = SlateSecondaryInk,
              )
            }
            BookingStatusPill(status = booking.statusEnum())
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(72.dp)) }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardBookingQuickCard(
  booking: Booking,
  onClick: () -> Unit,
  onQuickStatusChange: (BookingStatus) -> Unit,
  onInspectClick: () -> Unit,
) {
  val status = booking.statusEnum()
  DaylightCard(
    onClick = onClick,
    modifier = Modifier.testTag("dashboard_booking_card_${booking.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = formatMinutesAsTime(booking.startTimeMinutes),
        style = MaterialTheme.typography.titleMedium,
        color = CobaltPrimary,
        fontWeight = FontWeight.Bold,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        BookingStatusPill(status = status)
        PaymentStatusPill(
          paymentStatus = booking.paymentStatusEnum(),
          paymentMethod = booking.paymentMethodEnum(),
        )
        if (booking.inspectionDone) {
          StatusPill(
            text = "Inspected",
            foreground = AquaSecondary,
            background = AquaContainer,
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = "${booking.customerName} · ${booking.carDetails}${if (booking.carPlate.isNotBlank()) " (${booking.carPlate})" else ""}",
      style = MaterialTheme.typography.titleMedium,
      color = DeepNavyInk,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = buildString {
        append(booking.serviceName)
        if (booking.addOnNames.isNotEmpty()) {
          append(" + ${booking.addOnNames.joinToString(", ")}")
        }
        append(" · ${if (booking.loyaltyRedeemed) "Free Loyalty" else formatZar(booking.servicePriceZar)}")
        append(" · ${booking.assignedStaffName.ifBlank { "Unassigned" }}")
      },
      style = MaterialTheme.typography.bodySmall,
      color = SlateSecondaryInk,
    )
    if (status == BookingStatus.BOOKED || status == BookingStatus.IN_PROGRESS) {
      Spacer(modifier = Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = onInspectClick,
          modifier = Modifier.height(48.dp).testTag("quick_inspect_${booking.id}"),
        ) {
          Icon(Icons.Default.Checklist, contentDescription = "Pre-wash inspection", modifier = Modifier.size(18.dp), tint = AquaSecondary)
        }
        if (status == BookingStatus.BOOKED) {
          OutlinedButton(
            onClick = { onQuickStatusChange(BookingStatus.IN_PROGRESS) },
            modifier = Modifier.weight(1f).height(48.dp).testTag("quick_start_${booking.id}"),
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Start")
          }
        }
        Button(
          onClick = { onQuickStatusChange(BookingStatus.COMPLETED) },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
          modifier = Modifier.weight(1f).height(48.dp).testTag("quick_complete_${booking.id}"),
        ) {
          Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Complete")
        }
      }
    }
  }
}
