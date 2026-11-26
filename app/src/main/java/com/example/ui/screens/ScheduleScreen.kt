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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.addDaysIsoDate
import com.example.data.formatFriendlyDate
import com.example.data.formatMinutesAsTime
import com.example.data.todayIsoDate
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
  state: ShopDashboardState,
  onSaveConfig: (
    openDays: List<Long>,
    openTimeMinutes: Long,
    closeTimeMinutes: Long,
    slotIntervalMinutes: Long,
    maxConcurrentBays: Long,
  ) -> Unit,
  onAddBlockedSlot: (
    date: String,
    startTimeMinutes: Long,
    endTimeMinutes: Long,
    allDay: Boolean,
    reason: String,
  ) -> Unit,
  onDeleteBlockedSlot: (String) -> Unit,
) {
  val cfg = state.scheduleConfig
  var openDays by remember { mutableStateOf(cfg.openDays) }
  var openMinutes by remember { mutableLongStateOf(cfg.openTimeMinutes) }
  var closeMinutes by remember { mutableLongStateOf(cfg.closeTimeMinutes) }
  var slotInterval by remember { mutableLongStateOf(cfg.slotIntervalMinutes) }
  var baysCount by remember { mutableLongStateOf(cfg.maxConcurrentBays) }
  var showBlockDialog by remember { mutableStateOf(false) }

  LaunchedEffect(cfg) {
    openDays = cfg.openDays
    openMinutes = cfg.openTimeMinutes
    closeMinutes = cfg.closeTimeMinutes
    slotInterval = cfg.slotIntervalMinutes
    baysCount = cfg.maxConcurrentBays
  }

  val weekdayLabels = listOf(
    1L to "Mon", 2L to "Tue", 3L to "Wed", 4L to "Thu", 5L to "Fri", 6L to "Sat", 7L to "Sun"
  )

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      DaylightCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Schedule, contentDescription = null, tint = CobaltPrimary)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Working Hours & Bays",
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
        }
        Spacer(modifier = Modifier.height(12.dp))

        Text("Open Days", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          weekdayLabels.forEach { (dayNum, label) ->
            val selected = openDays.contains(dayNum)
            FilterChip(
              selected = selected,
              onClick = {
                openDays = if (selected) openDays - dayNum else (openDays + dayNum).sorted()
              },
              label = { Text(label) },
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Opening Time", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(420L, 450L, 480L, 510L, 540L).forEach { m ->
            FilterChip(
              selected = openMinutes == m,
              onClick = { openMinutes = m },
              label = { Text(formatMinutesAsTime(m)) },
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Closing Time", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(960L, 1020L, 1080L, 1140L, 1200L).forEach { m ->
            FilterChip(
              selected = closeMinutes == m,
              enabled = m > openMinutes,
              onClick = { closeMinutes = m },
              label = { Text(formatMinutesAsTime(m)) },
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Booking Slot Interval", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(15L, 30L, 45L, 60L).forEach { iv ->
            FilterChip(
              selected = slotInterval == iv,
              onClick = { slotInterval = iv },
              label = { Text("${iv}m") },
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Concurrent Wash Bays", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(1L, 2L, 3L, 4L, 5L, 6L).forEach { b ->
            FilterChip(
              selected = baysCount == b,
              onClick = { baysCount = b },
              label = { Text("$b Bay${if (b == 1L) "" else "s"}") },
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = {
            onSaveConfig(openDays, openMinutes, closeMinutes, slotInterval, baysCount)
          },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_schedule_button"),
        ) {
          Text("Save Working Hours", fontWeight = FontWeight.Bold)
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Blocked Times (${state.blockedSlots.size})",
          style = MaterialTheme.typography.titleLarge,
          color = DeepNavyInk,
        )
        OutlinedButton(
          onClick = { showBlockDialog = true },
          modifier = Modifier.height(48.dp).testTag("add_blocked_slot_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Block Time")
        }
      }
    }

    if (state.blockedSlots.isEmpty()) {
      item {
        EmptyStateCard(
          title = "No blocked times",
          message = "Block full days or specific hours whenever the carwash is closed, under maintenance, or fully booked.",
          icon = Icons.Default.Block,
          actionLabel = "Block a Time Slot",
          onAction = { showBlockDialog = true },
        )
      }
    } else {
      items(state.blockedSlots, key = { it.id }) { block ->
        DaylightCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = formatFriendlyDate(block.date),
                style = MaterialTheme.typography.titleSmall,
                color = AmberWarning,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = if (block.allDay) "Closed All Day"
                else "${formatMinutesAsTime(block.startTimeMinutes)} – ${formatMinutesAsTime(block.endTimeMinutes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepNavyInk,
              )
              Text(
                text = block.reason,
                style = MaterialTheme.typography.bodySmall,
                color = SlateSecondaryInk,
              )
            }
            IconButton(
              onClick = { onDeleteBlockedSlot(block.id) },
              modifier = Modifier.testTag("delete_block_${block.id}"),
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Remove block", tint = CrimsonAlert)
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(72.dp)) }
  }

  if (showBlockDialog) {
    AddBlockSlotDialog(
      onDismiss = { showBlockDialog = false },
      onSave = { date, start, end, allDay, reason ->
        onAddBlockedSlot(date, start, end, allDay, reason)
        showBlockDialog = false
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBlockSlotDialog(
  onDismiss: () -> Unit,
  onSave: (date: String, start: Long, end: Long, allDay: Boolean, reason: String) -> Unit,
) {
  val today = todayIsoDate()
  val dates = remember { (0..13).map { addDaysIsoDate(today, it) } }
  var selectedDate by remember { mutableStateOf(today) }
  var allDay by remember { mutableStateOf(false) }
  var startMinutes by remember { mutableLongStateOf(720L) }
  var endMinutes by remember { mutableLongStateOf(780L) }
  var reason by remember { mutableStateOf("Closed / Full") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Block Date or Time") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Date", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          dates.take(7).forEach { d ->
            FilterChip(
              selected = selectedDate == d,
              onClick = { selectedDate = d },
              label = { Text(formatFriendlyDate(d).substringBefore(" (")) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Block Entire Day", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = allDay, onCheckedChange = { allDay = it })
        }
        if (!allDay) {
          Text("Start Time", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(480L, 540L, 600L, 660L, 720L, 780L, 840L, 900L, 960L).forEach { m ->
              FilterChip(
                selected = startMinutes == m,
                onClick = {
                  startMinutes = m
                  if (endMinutes <= m) endMinutes = m + 60L
                },
                label = { Text(formatMinutesAsTime(m)) },
              )
            }
          }
          Text("End Time", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(540L, 600L, 660L, 720L, 780L, 840L, 900L, 960L, 1020L).filter { it > startMinutes }.forEach { m ->
              FilterChip(
                selected = endMinutes == m,
                onClick = { endMinutes = m },
                label = { Text(formatMinutesAsTime(m)) },
              )
            }
          }
        }
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Reason") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("block_reason_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(selectedDate, startMinutes, endMinutes, allDay, reason) },
        modifier = Modifier.testTag("confirm_block_slot_button"),
      ) {
        Text("Block Time")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
