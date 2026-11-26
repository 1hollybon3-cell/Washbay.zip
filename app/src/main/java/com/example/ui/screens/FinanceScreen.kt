package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ExpenseCategory
import com.example.data.ShopExpense
import com.example.data.addDaysIsoDate
import com.example.data.buildFinancialSummaryCsv
import com.example.data.buildFinancialSummaryText
import com.example.data.formatFriendlyDate
import com.example.data.formatZar
import com.example.data.todayIsoDate
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState

private enum class ReportPeriod(val label: String) {
  TODAY("Today"),
  WEEK("Last 7 Days"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceScreen(
  state: ShopDashboardState,
  onSaveExpense: (
    expenseId: String?,
    category: ExpenseCategory,
    description: String,
    amountZar: Double,
    expenseDate: String,
  ) -> Unit,
  onDeleteExpense: (String) -> Unit,
) {
  val context = LocalContext.current
  var period by remember { mutableStateOf(ReportPeriod.TODAY) }
  var showAddExpenseDialog by remember { mutableStateOf(false) }
  var editingExpense by remember { mutableStateOf<ShopExpense?>(null) }

  val metrics = if (period == ReportPeriod.TODAY) state.todayFinancialMetrics else state.weeklyFinancialMetrics
  val periodExpenses = if (period == ReportPeriod.TODAY) state.todaysExpenses else state.weeklyExpenses
  val periodBookings = if (period == ReportPeriod.TODAY) {
    state.bookings.filter { it.scheduledDate == state.todayDate }
  } else {
    state.weeklyBookings
  }
  val shopName = state.shop?.name ?: "WashBay"
  val isProfitable = metrics.netProfitZar >= 0.0

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Period Toggle
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportPeriod.entries.forEach { p ->
          FilterChip(
            selected = period == p,
            onClick = { period = p },
            label = { Text(p.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = CobaltContainer,
              selectedLabelColor = DeepCobaltInk,
            ),
            modifier = Modifier.testTag("finance_period_${p.name.lowercase()}"),
          )
        }
      }
    }

    // Net Profit Hero Card
    item {
      DaylightCard(
        containerColor = if (isProfitable) EmeraldSurface else CrimsonSurface,
        borderColor = (if (isProfitable) EmeraldGreen else CrimsonAlert).copy(alpha = 0.3f),
      ) {
        Text(
          text = "Net Profit · ${metrics.periodLabel}",
          style = MaterialTheme.typography.labelLarge,
          color = DeepNavyInk,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = formatZar(metrics.netProfitZar),
          style = MaterialTheme.typography.headlineLarge,
          color = if (isProfitable) EmeraldGreen else CrimsonAlert,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.testTag("net_profit_value"),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "${metrics.washesCompleted} completed washes (${metrics.washesPaid} paid)",
          style = MaterialTheme.typography.bodySmall,
          color = SlateSecondaryInk,
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = CrispBorder)
        Spacer(modifier = Modifier.height(10.dp))

        PnlLineRow("Collected Revenue", formatZar(metrics.collectedRevenueZar), EmeraldGreen)
        Spacer(modifier = Modifier.height(4.dp))
        PnlLineRow("Staff Shares", "-${formatZar(metrics.staffSharesZar)}", AmberWarning)
        Spacer(modifier = Modifier.height(4.dp))
        PnlLineRow("Shop Expenses (${periodExpenses.size})", "-${formatZar(metrics.expensesZar)}", CrimsonAlert)

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusPill("Cash ${formatZar(metrics.cashZar)}", DeepNavyInk, MaterialTheme.colorScheme.surface)
          StatusPill("Card ${formatZar(metrics.cardZar)}", DeepNavyInk, MaterialTheme.colorScheme.surface)
          StatusPill("Transfer ${formatZar(metrics.transferZar)}", DeepNavyInk, MaterialTheme.colorScheme.surface)
          if (metrics.otherZar > 0.0) {
            StatusPill("Other ${formatZar(metrics.otherZar)}", DeepNavyInk, MaterialTheme.colorScheme.surface)
          }
        }
      }
    }

    // Export / Share Summary Actions
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            val reportText = buildFinancialSummaryText(shopName, metrics, periodExpenses)
            val intent = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_SUBJECT, "$shopName ${metrics.periodLabel} Summary")
              putExtra(Intent.EXTRA_TEXT, reportText)
            }
            context.startActivity(Intent.createChooser(intent, "Share Financial Summary"))
          },
          modifier = Modifier.weight(1f).height(50.dp).testTag("share_summary_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share Summary")
        }
        OutlinedButton(
          onClick = {
            val csvText = buildFinancialSummaryCsv(metrics, periodBookings, periodExpenses)
            val intent = Intent(Intent.ACTION_SEND).apply {
              type = "text/csv"
              putExtra(Intent.EXTRA_SUBJECT, "$shopName ${metrics.periodLabel} CSV")
              putExtra(Intent.EXTRA_TEXT, csvText)
            }
            context.startActivity(Intent.createChooser(intent, "Export CSV Report"))
          },
          modifier = Modifier.weight(1f).height(50.dp).testTag("export_csv_button"),
        ) {
          Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Export CSV")
        }
      }
    }

    // Add Expense CTA
    item {
      Button(
        onClick = { showAddExpenseDialog = true },
        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("add_expense_button"),
      ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Record Shop Expense", fontWeight = FontWeight.Bold)
      }
    }

    item {
      Text(
        text = "Recorded Expenses (${periodExpenses.size})",
        style = MaterialTheme.typography.titleLarge,
        color = DeepNavyInk,
      )
    }

    if (periodExpenses.isEmpty()) {
      item {
        EmptyStateCard(
          title = "No expenses for ${period.label.lowercase()}",
          message = "Log soap deliveries, water/electricity, rent, or equipment costs in ZAR to see true net profit.",
          icon = Icons.Default.ReceiptLong,
          actionLabel = "Record Expense",
          onAction = { showAddExpenseDialog = true },
        )
      }
    } else {
      items(periodExpenses, key = { it.id }) { expense ->
        DaylightCard(modifier = Modifier.testTag("expense_card_${expense.id}")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                  text = expense.categoryEnum().label,
                  foreground = AmberWarning,
                  background = AmberSurface,
                )
                Text(
                  text = formatFriendlyDate(expense.expenseDate).substringBefore(" ("),
                  style = MaterialTheme.typography.labelMedium,
                  color = SlateSecondaryInk,
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = expense.description,
                style = MaterialTheme.typography.titleMedium,
                color = DeepNavyInk,
              )
              Text(
                text = formatZar(expense.amountZar),
                style = MaterialTheme.typography.titleMedium,
                color = CrimsonAlert,
                fontWeight = FontWeight.Bold,
              )
            }
            Row {
              IconButton(onClick = { editingExpense = expense }) {
                Icon(Icons.Default.Edit, contentDescription = "Edit expense", tint = SlateSecondaryInk)
              }
              IconButton(onClick = { onDeleteExpense(expense.id) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = CrimsonAlert)
              }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(72.dp)) }
  }

  if (showAddExpenseDialog) {
    ExpenseFormDialog(
      existing = null,
      onDismiss = { showAddExpenseDialog = false },
      onSave = { cat, desc, amt, date ->
        onSaveExpense(null, cat, desc, amt, date)
        showAddExpenseDialog = false
      },
    )
  }

  editingExpense?.let { target ->
    ExpenseFormDialog(
      existing = target,
      onDismiss = { editingExpense = null },
      onSave = { cat, desc, amt, date ->
        onSaveExpense(target.id, cat, desc, amt, date)
        editingExpense = null
      },
    )
  }
}

@Composable
private fun PnlLineRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = DeepNavyInk)
    Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor, fontWeight = FontWeight.Bold)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseFormDialog(
  existing: ShopExpense?,
  onDismiss: () -> Unit,
  onSave: (
    category: ExpenseCategory,
    description: String,
    amountZar: Double,
    expenseDate: String,
  ) -> Unit,
) {
  var category by remember { mutableStateOf(existing?.categoryEnum() ?: ExpenseCategory.SUPPLIES) }
  var description by remember { mutableStateOf(existing?.description.orEmpty()) }
  var amountText by remember { mutableStateOf(existing?.amountZar?.toString() ?: "") }
  var expenseDate by remember { mutableStateOf(existing?.expenseDate ?: todayIsoDate()) }
  var error by remember { mutableStateOf<String?>(null) }

  val dateOptions = remember {
    (-6..0).reversed().map { offset -> addDaysIsoDate(todayIsoDate(), offset) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Record Shop Expense" else "Edit Expense") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Category", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ExpenseCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat.label) },
            )
          }
        }

        OutlinedTextField(
          value = description,
          onValueChange = { description = it; error = null },
          label = { Text("Description *") },
          placeholder = { Text("e.g. 25L High Foam Shampoo") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("expense_description_input"),
        )

        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it; error = null },
          label = { Text("Amount (ZAR / R) *") },
          placeholder = { Text("e.g. 350") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
        )

        Text("Expense Date", style = MaterialTheme.typography.labelLarge, color = SlateSecondaryInk)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          dateOptions.forEach { d ->
            FilterChip(
              selected = expenseDate == d,
              onClick = { expenseDate = d },
              label = { Text(formatFriendlyDate(d).substringBefore(" (")) },
            )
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
          val amt = amountText.trim().toDoubleOrNull()
          when {
            description.trim().isEmpty() -> error = "Description is required."
            amt == null || amt < 0.0 -> error = "Enter a valid ZAR amount."
            else -> onSave(category, description, amt, expenseDate)
          }
        },
        modifier = Modifier.testTag("save_expense_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
