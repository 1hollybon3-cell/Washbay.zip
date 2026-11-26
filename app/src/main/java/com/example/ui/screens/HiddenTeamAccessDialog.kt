package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.CommissionType
import com.example.data.PRESET_MANAGER_PIN
import com.example.data.PRESET_STAFF_PIN
import com.example.data.UserRole
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.SessionState
import com.example.ui.viewmodel.ShopDashboardState

@Composable
fun HiddenTeamAccessDialog(
  isSignedIn: Boolean,
  userEmail: String?,
  sessionState: SessionState?,
  dashboardState: ShopDashboardState?,
  isBusy: Boolean = false,
  onDismiss: () -> Unit,
  onUnlockManagerOps: (pin: String) -> Boolean,
  onVerifyStaffRegistrationPin: (pin: String) -> Boolean,
  onRegisterEmployeeAndEnterBayMode: (
    name: String,
    phone: String,
    roleTitle: String,
    linkedEmail: String,
    commissionType: CommissionType,
    commissionValue: Double,
    onRegistered: () -> Unit,
  ) -> Unit,
  onUnlockSignedInStaff: (pin: String) -> Boolean,
  onOpenTeamSetup: () -> Unit,
  onSignOut: () -> Unit,
) {
  var pin by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf<String?>(null) }
  var showRegisterEmployeeStep by remember { mutableStateOf(false) }

  // New employee registration form state (revealed on Staff PIN 2222)
  var empName by remember { mutableStateOf("") }
  var empPhone by remember { mutableStateOf("") }
  var empRoleTitle by remember { mutableStateOf("Washer") }
  var empEmail by remember { mutableStateOf("") }
  var empCommType by remember { mutableStateOf(CommissionType.PERCENTAGE) }
  var empCommValue by remember { mutableStateOf("25") }
  var empFormError by remember { mutableStateOf<String?>(null) }

  val readyLink = (sessionState as? SessionState.Ready)?.userLink
  val isManager = readyLink?.roleEnum() == UserRole.MANAGER && dashboardState?.shop != null
  val isStaff = readyLink?.roleEnum() == UserRole.STAFF && dashboardState?.shop != null

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = when {
          showRegisterEmployeeStep -> Icons.Default.PersonAdd
          isStaff -> Icons.Default.Badge
          else -> Icons.Default.Lock
        },
        contentDescription = null,
        tint = CobaltPrimary,
      )
    },
    title = {
      Text(
        text = when {
          isManager && showRegisterEmployeeStep -> "Register New Employee"
          isManager -> "Team & Manager Access"
          isStaff -> "Staff Shift Unlock"
          else -> "Team Sign-In Required"
        },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when {
          !isSignedIn -> {
            AuthCardContent(
              isTeamAuth = true,
              subtitleOverride = "Shop account must be signed in before entering Manager or Staff PINs.",
              onAuthSuccess = {
                // Once signed in, dialog updates automatically to PIN or shop setup state.
              },
            )
          }

          sessionState is SessionState.NeedsSetup -> {
            Text(
              text = "Signed in as ${userEmail.orEmpty()}. Register your carwash or join your team with a Shop Code before using team PINs.",
              style = MaterialTheme.typography.bodyMedium,
              color = SlateSecondaryInk,
            )
            Button(
              onClick = {
                onDismiss()
                onOpenTeamSetup()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("open_team_setup_button"),
            ) {
              Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Register / Join Carwash Team", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { onSignOut() },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
              Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Sign Out")
            }
          }

          isManager && dashboardState != null && !showRegisterEmployeeStep -> {
            Text(
              text = "${dashboardState.shop?.name ?: "Carwash"} · Enter 4-digit Manager PIN to open Operations, or Staff PIN to register a new employee.",
              style = MaterialTheme.typography.bodySmall,
              color = SlateSecondaryInk,
            )
            OutlinedTextField(
              value = pin,
              onValueChange = {
                if (it.length <= 4 && it.all { ch -> ch.isDigit() }) {
                  pin = it
                  pinError = null
                }
              },
              label = { Text("4-Digit PIN") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              isError = pinError != null,
              supportingText = pinError?.let { msg -> { Text(msg) } },
              modifier = Modifier.fillMaxWidth().testTag("hidden_manager_pin_input"),
            )

            Button(
              onClick = {
                when {
                  pin.length != 4 -> pinError = "Enter all 4 digits."
                  onUnlockManagerOps(pin) -> {
                    pin = ""
                    onDismiss()
                  }
                  onVerifyStaffRegistrationPin(pin) -> {
                    pin = ""
                    pinError = null
                    showRegisterEmployeeStep = true
                  }
                  else -> pinError = "Incorrect PIN. Try again."
                }
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("unlock_manager_ops_button"),
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Continue", fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(onClick = { onSignOut() }) {
                Text("Switch Account", color = CrimsonAlert)
              }
            }
          }

          isManager && dashboardState != null && showRegisterEmployeeStep -> {
            Text(
              text = "Enter your employee profile details to register under ${dashboardState.shop?.name ?: "this shop"} and launch Employee Bay Mode.",
              style = MaterialTheme.typography.bodySmall,
              color = SlateSecondaryInk,
            )
            OutlinedTextField(
              value = empName,
              onValueChange = { empName = it; empFormError = null },
              label = { Text("Employee Full Name *") },
              placeholder = { Text("e.g. Thabo Mokoena") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("register_emp_name_input"),
            )
            OutlinedTextField(
              value = empPhone,
              onValueChange = { empPhone = it },
              label = { Text("Phone Number") },
              placeholder = { Text("e.g. 082 123 4567") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              modifier = Modifier.fillMaxWidth().testTag("register_emp_phone_input"),
            )
            OutlinedTextField(
              value = empRoleTitle,
              onValueChange = { empRoleTitle = it },
              label = { Text("Role / Bay Title") },
              placeholder = { Text("Washer / Detailer") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("register_emp_role_input"),
            )
            OutlinedTextField(
              value = empEmail,
              onValueChange = { empEmail = it },
              label = { Text("Team Email (optional invite)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              modifier = Modifier.fillMaxWidth().testTag("register_emp_email_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = empCommType == CommissionType.PERCENTAGE,
                onClick = { empCommType = CommissionType.PERCENTAGE },
                label = { Text("Percentage (%)") },
              )
              FilterChip(
                selected = empCommType == CommissionType.FIXED,
                onClick = { empCommType = CommissionType.FIXED },
                label = { Text("Fixed Rate (R)") },
              )
            }
            OutlinedTextField(
              value = empCommValue,
              onValueChange = { empCommValue = it; empFormError = null },
              label = {
                Text(
                  if (empCommType == CommissionType.PERCENTAGE) "Commission (%)" else "Fixed Pay per Wash (ZAR)"
                )
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("register_emp_commission_input"),
            )
            if (empFormError != null) {
              Text(
                text = empFormError.orEmpty(),
                color = CrimsonAlert,
                style = MaterialTheme.typography.bodySmall,
              )
            }
            Button(
              onClick = {
                val parsedComm = empCommValue.toDoubleOrNull()
                when {
                  empName.trim().isEmpty() -> empFormError = "Employee name is required."
                  parsedComm == null || parsedComm < 0.0 -> empFormError = "Enter a valid commission amount."
                  empCommType == CommissionType.PERCENTAGE && parsedComm > 100.0 ->
                    empFormError = "Percentage cannot exceed 100%."
                  else -> {
                    onRegisterEmployeeAndEnterBayMode(
                      empName,
                      empPhone,
                      empRoleTitle,
                      empEmail,
                      empCommType,
                      parsedComm,
                    ) {
                      onDismiss()
                    }
                  }
                }
              },
              enabled = !isBusy,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("register_emp_submit_button"),
            ) {
              if (isBusy) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Register & Open Bay Mode", fontWeight = FontWeight.Bold)
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
              TextButton(
                onClick = {
                  showRegisterEmployeeStep = false
                  empFormError = null
                },
                modifier = Modifier.testTag("register_emp_back_button"),
              ) {
                Text("Back to PIN")
              }
            }
          }

          isStaff && dashboardState != null -> {
            Text(
              text = "${dashboardState.shop?.name ?: "Carwash"} · Enter the 4-digit Staff PIN to unlock your Employee Bay shift.",
              style = MaterialTheme.typography.bodySmall,
              color = SlateSecondaryInk,
            )
            OutlinedTextField(
              value = pin,
              onValueChange = {
                if (it.length <= 4 && it.all { ch -> ch.isDigit() }) {
                  pin = it
                  pinError = null
                }
              },
              label = { Text("4-Digit Staff PIN") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              isError = pinError != null,
              supportingText = pinError?.let { msg -> { Text(msg) } },
              modifier = Modifier.fillMaxWidth().testTag("hidden_staff_pin_input"),
            )
            Button(
              onClick = {
                when {
                  pin.length != 4 -> pinError = "Enter all 4 digits."
                  onUnlockSignedInStaff(pin) -> {
                    pin = ""
                    onDismiss()
                  }
                  pin == PRESET_MANAGER_PIN ->
                    pinError = "Signed in as Staff. Enter Staff PIN ($PRESET_STAFF_PIN)."
                  else -> pinError = "Incorrect Staff PIN. Try again."
                }
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("unlock_signed_staff_button"),
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Unlock Employee Shift", fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(onClick = { onSignOut() }) {
                Text("Switch Account", color = CrimsonAlert)
              }
            }
          }

          else -> {
            Text(
              text = "Signed in as customer ${userEmail.orEmpty()}. Sign out and sign in with your shop account before using team PINs.",
              style = MaterialTheme.typography.bodyMedium,
              color = SlateSecondaryInk,
            )
            OutlinedButton(
              onClick = { onSignOut() },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("switch_to_team_signout_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Sign Out for Team Login")
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
