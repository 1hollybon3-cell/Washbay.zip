package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.BookingStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AquaContainer
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.IndigoBooked
import com.example.ui.theme.IndigoSurface
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk

@Composable
fun DaylightCard(
  modifier: Modifier = Modifier,
  containerColor: Color = PureCardSurface,
  borderColor: Color = CrispBorder,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  if (onClick != null) {
    Card(
      onClick = onClick,
      modifier = modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.medium,
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = BorderStroke(1.dp, borderColor),
      elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp), content = content)
    }
  } else {
    Card(
      modifier = modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.medium,
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = BorderStroke(1.dp, borderColor),
      elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp), content = content)
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  foreground: Color,
  background: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = background,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = foreground,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}

@Composable
fun BookingStatusPill(status: BookingStatus, modifier: Modifier = Modifier) {
  val (fg, bg) = when (status) {
    BookingStatus.PENDING_APPROVAL -> AquaSecondary to AquaContainer
    BookingStatus.BOOKED -> IndigoBooked to IndigoSurface
    BookingStatus.IN_PROGRESS -> AmberWarning to AmberSurface
    BookingStatus.COMPLETED -> EmeraldGreen to EmeraldSurface
    BookingStatus.CANCELLED -> CrimsonAlert to CrimsonSurface
    BookingStatus.NO_SHOW -> SlateSecondaryInk to CrispBorder
  }
  StatusPill(text = status.label, foreground = fg, background = bg, modifier = modifier)
}

@Composable
fun PaymentStatusPill(
  paymentStatus: PaymentStatus,
  paymentMethod: PaymentMethod,
  modifier: Modifier = Modifier,
) {
  if (paymentStatus == PaymentStatus.PAID) {
    val label = if (paymentMethod != PaymentMethod.NONE) "Paid · ${paymentMethod.label}" else "Paid"
    StatusPill(text = label, foreground = EmeraldGreen, background = EmeraldSurface, modifier = modifier)
  } else {
    StatusPill(text = "Unpaid", foreground = CrimsonAlert, background = CrimsonSurface, modifier = modifier)
  }
}

@Composable
fun KpiStatCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color = CobaltPrimary,
  accentContainer: Color = CobaltContainer,
  modifier: Modifier = Modifier,
) {
  DaylightCard(modifier = modifier) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = SlateSecondaryInk,
      )
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = accentContainer,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = accentColor,
          modifier = Modifier.padding(6.dp).size(18.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium,
      color = DeepNavyInk,
      fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = SlateSecondaryInk,
    )
  }
}

@Composable
fun EmptyStateCard(
  title: String,
  message: String,
  icon: ImageVector = Icons.Default.DirectionsCar,
  actionLabel: String? = null,
  actionTag: String = "empty_action_button",
  onAction: (() -> Unit)? = null,
) {
  DaylightCard {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CobaltContainer,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = DeepCobaltInk,
          modifier = Modifier.padding(14.dp).size(30.dp),
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = DeepNavyInk,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = SlateSecondaryInk,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = onAction,
          modifier = Modifier.testTag(actionTag),
          colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
        ) {
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun LowStockAlertBanner(
  lowCount: Int,
  namesPreview: String,
  onOpenInventory: () -> Unit,
) {
  DaylightCard(
    containerColor = AmberSurface,
    borderColor = AmberWarning.copy(alpha = 0.45f),
    onClick = onOpenInventory,
    modifier = Modifier.testTag("low_stock_alert_banner"),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Default.Warning,
        contentDescription = "Low stock warning",
        tint = AmberWarning,
        modifier = Modifier.size(26.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Low Stock Alert ($lowCount item${if (lowCount == 1) "" else "s"})",
          style = MaterialTheme.typography.titleSmall,
          color = AmberWarning,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = namesPreview,
          style = MaterialTheme.typography.bodySmall,
          color = DeepNavyInk,
        )
      }
      Text(
        text = "Restock",
        style = MaterialTheme.typography.labelLarge,
        color = AmberWarning,
      )
    }
  }
}

@Composable
fun ManagerPinUnlockDialog(
  modeLabel: String = "Bay Mode",
  onDismiss: () -> Unit,
  onVerifyPin: (String) -> Boolean,
) {
  var pin by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = CobaltPrimary) },
    title = { Text("Enter Manager PIN") },
    text = {
      Column {
        Text(
          text = "Enter your 4-digit Manager PIN to exit $modeLabel and access full management controls.",
          style = MaterialTheme.typography.bodyMedium,
          color = SlateSecondaryInk,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = pin,
          onValueChange = {
            if (it.length <= 4 && it.all { ch -> ch.isDigit() }) {
              pin = it
              error = null
            }
          },
          label = { Text("4-digit PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          isError = error != null,
          supportingText = error?.let { msg -> { Text(msg) } },
          modifier = Modifier.fillMaxWidth().testTag("manager_pin_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (pin.length != 4) {
            error = "Enter all 4 digits"
          } else if (!onVerifyPin(pin)) {
            error = "Incorrect PIN. Try again."
          } else {
            onDismiss()
          }
        },
        modifier = Modifier.testTag("unlock_manager_button"),
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Unlock")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
