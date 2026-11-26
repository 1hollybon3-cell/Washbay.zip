package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.PRESET_MANAGER_PIN
import com.example.data.PRESET_STAFF_PIN
import com.example.data.StaffInvite
import com.example.ui.components.DaylightCard
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.DaylightCanvas
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.SlateSecondaryInk

@Composable
fun ShopSetupScreen(
  userEmail: String,
  isEmailVerified: Boolean,
  pendingInvite: StaffInvite?,
  isBusy: Boolean,
  onCreateShop: (String, String) -> Unit,
  onAcceptInvite: (StaffInvite) -> Unit,
  onJoinByCode: (String) -> Unit,
  onJoinAsCustomer: (String) -> Unit,
  onResendVerification: () -> Unit,
  onRefreshVerification: () -> Unit,
  onSignOut: () -> Unit,
  onBackToCustomerMap: (() -> Unit)? = null,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var shopName by remember { mutableStateOf("") }
  var joinCode by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }
  var verificationSentHint by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(DaylightCanvas)
      .safeDrawingPadding()
      .padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (onBackToCustomerMap != null) {
          IconButton(
            onClick = onBackToCustomerMap,
            modifier = Modifier.testTag("setup_back_to_map_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to carwash map",
              tint = DeepNavyInk,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Set Up Your Carwash",
            style = MaterialTheme.typography.headlineMedium,
            color = DeepNavyInk,
          )
          Text(
            text = "Signed in as $userEmail",
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
          )
        }
        IconButton(
          onClick = onSignOut,
          modifier = Modifier.testTag("setup_sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = "Sign out",
            tint = SlateSecondaryInk,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      if (!isEmailVerified) {
        DaylightCard(
          containerColor = AmberSurface,
          borderColor = AmberWarning.copy(alpha = 0.4f),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.MarkEmailUnread,
              contentDescription = null,
              tint = AmberWarning,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Email not verified yet",
              style = MaterialTheme.typography.titleSmall,
              color = DeepNavyInk,
              fontWeight = FontWeight.Bold,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = if (verificationSentHint) {
              "Verification email sent to $userEmail. Open the link in your inbox, then tap Refresh."
            } else {
              "Verify $userEmail to auto-claim staff invites from your manager, or join with your Shop Code below."
            },
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                verificationSentHint = true
                onResendVerification()
              },
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text("Resend Email")
            }
            Button(
              onClick = onRefreshVerification,
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text("Refresh")
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }

      if (pendingInvite != null) {
        DaylightCard(
          containerColor = EmeraldSurface,
          borderColor = EmeraldGreen.copy(alpha = 0.4f),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Badge,
              contentDescription = null,
              tint = EmeraldGreen,
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Staff Invitation Found",
                style = MaterialTheme.typography.titleMedium,
                color = EmeraldGreen,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Join ${pendingInvite.shopName} as ${pendingInvite.staffName}",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepNavyInk,
              )
            }
          }
          Spacer(modifier = Modifier.height(14.dp))
          Button(
            onClick = { onAcceptInvite(pendingInvite) },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("accept_invite_button"),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
          ) {
            Text("Join as Staff")
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedTab == 0,
          onClick = {
            selectedTab = 0
            validationError = null
          },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
          modifier = Modifier.testTag("create_shop_tab"),
        ) {
          Text("Manager")
        }
        SegmentedButton(
          selected = selectedTab == 1,
          onClick = {
            selectedTab = 1
            validationError = null
          },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
          modifier = Modifier.testTag("join_shop_tab"),
        ) {
          Text("Staff")
        }
        SegmentedButton(
          selected = selectedTab == 2,
          onClick = {
            selectedTab = 2
            validationError = null
          },
          shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
          modifier = Modifier.testTag("customer_portal_tab"),
        ) {
          Text("Book Online")
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      if (selectedTab == 0) {
        DaylightCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Storefront,
              contentDescription = null,
              tint = CobaltPrimary,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Create Carwash Workspace",
              style = MaterialTheme.typography.titleLarge,
              color = DeepNavyInk,
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          OutlinedTextField(
            value = shopName,
            onValueChange = {
              shopName = it
              validationError = null
            },
            label = { Text("Carwash Name") },
            placeholder = { Text("e.g. Cape Shine Carwash") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("shop_name_input"),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CobaltContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                text = "Preset Access PINs",
                style = MaterialTheme.typography.labelLarge,
                color = DeepCobaltInk,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Manager: $PRESET_MANAGER_PIN · Staff: $PRESET_STAFF_PIN",
                style = MaterialTheme.typography.bodySmall,
                color = DeepCobaltInk,
              )
            }
          }
          if (validationError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = validationError.orEmpty(),
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          Spacer(modifier = Modifier.height(16.dp))
          Button(
            onClick = {
              when {
                shopName.trim().isEmpty() -> validationError = "Enter your carwash business name."
                else -> onCreateShop(shopName, PRESET_MANAGER_PIN)
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("create_shop_submit_button"),
          ) {
            if (isBusy) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
            } else {
              Text("Launch Manager Workspace", fontWeight = FontWeight.Bold)
            }
          }
        }
      } else if (selectedTab == 1) {
        DaylightCard {
          Text(
            text = "Join Your Team's Carwash",
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Ask your manager for the 6-character Shop Code found in Shop Hub, and make sure they added your email ($userEmail) to your staff profile.",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondaryInk,
          )
          Spacer(modifier = Modifier.height(14.dp))
          OutlinedTextField(
            value = joinCode,
            onValueChange = {
              joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12)
              validationError = null
            },
            label = { Text("Shop Code") },
            placeholder = { Text("e.g. WB4K92") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth().testTag("join_code_input"),
          )
          if (validationError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = validationError.orEmpty(),
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          Spacer(modifier = Modifier.height(16.dp))
          OutlinedButton(
            onClick = {
              if (joinCode.length < 4) {
                validationError = "Enter the Shop Code from your manager."
              } else {
                onJoinByCode(joinCode)
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("join_shop_submit_button"),
          ) {
            Text("Join Carwash as Staff", fontWeight = FontWeight.Bold)
          }
        }
      } else {
        DaylightCard {
          Text(
            text = "Book a Carwash Online",
            style = MaterialTheme.typography.titleLarge,
            color = DeepNavyInk,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Enter your carwash's 6-character Shop Code to browse packages, pick an available bay slot, and send an online booking request.",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondaryInk,
          )
          Spacer(modifier = Modifier.height(14.dp))
          OutlinedTextField(
            value = joinCode,
            onValueChange = {
              joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12)
              validationError = null
            },
            label = { Text("Carwash Shop Code") },
            placeholder = { Text("e.g. WB4K92") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth().testTag("customer_join_code_input"),
          )
          if (validationError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = validationError.orEmpty(),
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          Spacer(modifier = Modifier.height(16.dp))
          Button(
            onClick = {
              if (joinCode.length < 4) {
                validationError = "Enter the Shop Code provided by the carwash."
              } else {
                onJoinAsCustomer(joinCode)
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("join_customer_submit_button"),
          ) {
            if (isBusy) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
            } else {
              Text("Open Customer Booking Portal", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
