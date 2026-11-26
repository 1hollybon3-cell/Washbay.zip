package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.PRESET_MANAGER_PIN
import com.example.data.PRESET_STAFF_PIN
import com.example.data.PublicShopListing
import com.example.data.SOUTH_AFRICA_CITY_PRESETS
import com.example.data.UserRole
import com.example.data.formatZar
import com.example.data.projectLatLngToNormalized
import com.example.data.unprojectNormalizedToLatLng
import com.example.ui.components.DaylightCard
import com.example.ui.components.StatusPill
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
import com.example.ui.theme.MapBaseSurface
import com.example.ui.theme.MapRoadMajor
import com.example.ui.theme.MapRoadMinor
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.ShopDashboardState
import kotlin.math.roundToInt

@Composable
fun ShopHubScreen(
  state: ShopDashboardState,
  onOpenFinance: () -> Unit,
  onOpenInventory: () -> Unit,
  onOpenServices: () -> Unit,
  onOpenSchedule: () -> Unit,
  onEnterBayStaffMode: (String) -> Unit,
  onEnterKioskMode: () -> Unit,
  onSwitchToCustomerFront: () -> Unit,
  onUpdateShopSettings: (
    newName: String,
    newPin: String,
    address: String,
    city: String,
    latitude: Double,
    longitude: Double,
    listed: Boolean,
  ) -> Unit,
  onSignOut: () -> Unit,
) {
  val isManager = state.effectiveRole == UserRole.MANAGER
  var showSettingsDialog by remember { mutableStateOf(false) }
  var showBaySwitchDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      DaylightCard {
        Text(
          text = state.shop?.name ?: "WashBay",
          style = MaterialTheme.typography.headlineSmall,
          color = DeepNavyInk,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Signed in: ${state.userLink?.email.orEmpty()} · Role: ${state.effectiveRole.name}",
          style = MaterialTheme.typography.bodySmall,
          color = SlateSecondaryInk,
        )
        if (isManager && state.shop != null) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CobaltContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Shop Code (Staff & Online Customers)", style = MaterialTheme.typography.labelSmall, color = DeepCobaltInk)
                Text(
                  text = state.shop.joinCode,
                  style = MaterialTheme.typography.titleLarge,
                  color = DeepCobaltInk,
                  fontWeight = FontWeight.Bold,
                )
              }
              TextButton(
                onClick = { showSettingsDialog = true },
                modifier = Modifier.testTag("shop_settings_button"),
              ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Settings")
              }
            }
          }
        }
      }
    }

    if (isManager) {
      item {
        val todayProfit = state.todayFinancialMetrics.netProfitZar
        val positive = todayProfit >= 0.0
        HubActionTile(
          title = "Expenses & Profit Reports",
          subtitle = "Record daily expenses in ZAR, view net profit & export reports",
          badgeText = formatZar(todayProfit),
          badgeFg = if (positive) EmeraldGreen else CrimsonAlert,
          badgeBg = if (positive) EmeraldSurface else CrimsonSurface,
          icon = Icons.Default.AccountBalanceWallet,
          iconBg = if (positive) EmeraldSurface else CrimsonSurface,
          iconFg = if (positive) EmeraldGreen else CrimsonAlert,
          tag = "hub_finance_tile",
          onClick = onOpenFinance,
        )
      }

      item {
        val lowCount = state.lowStockItems.size
        HubActionTile(
          title = "Inventory & Stock",
          subtitle = "${state.inventory.size} tracked items · Add deliveries or deduct usage",
          badgeText = if (lowCount > 0) "$lowCount Low" else "OK",
          badgeFg = if (lowCount > 0) AmberWarning else EmeraldGreen,
          badgeBg = if (lowCount > 0) AmberSurface else EmeraldSurface,
          icon = Icons.Default.Inventory2,
          iconBg = if (lowCount > 0) AmberSurface else CobaltContainer,
          iconFg = if (lowCount > 0) AmberWarning else CobaltPrimary,
          tag = "hub_inventory_tile",
          onClick = onOpenInventory,
        )
      }

      item {
        HubActionTile(
          title = "Services & Pricing",
          subtitle = "${state.services.size} wash packages · Edit ZAR prices & durations",
          badgeText = "${state.services.count { it.active }} Active",
          badgeFg = CobaltPrimary,
          badgeBg = CobaltContainer,
          icon = Icons.Default.LocalCarWash,
          iconBg = CobaltContainer,
          iconFg = CobaltPrimary,
          tag = "hub_services_tile",
          onClick = onOpenServices,
        )
      }

      item {
        HubActionTile(
          title = "Schedule & Blocked Times",
          subtitle = "Working hours, wash bays & closed time slots",
          badgeText = "${state.blockedSlots.size} Blocks",
          badgeFg = AquaSecondary,
          badgeBg = AquaContainer,
          icon = Icons.Default.Schedule,
          iconBg = AquaContainer,
          iconFg = AquaSecondary,
          tag = "hub_schedule_tile",
          onClick = onOpenSchedule,
        )
      }

      item {
        HubActionTile(
          title = "Bay Mode (Shared Device)",
          subtitle = "Switch this device to a staff member's limited job view with Manager PIN lock",
          badgeText = "PIN Lock",
          badgeFg = DeepNavyInk,
          badgeBg = CobaltContainer,
          icon = Icons.Default.Badge,
          iconBg = CobaltContainer,
          iconFg = CobaltPrimary,
          tag = "hub_bay_mode_tile",
          onClick = { showBaySwitchDialog = true },
        )
      }

      item {
        HubActionTile(
          title = "Customer Kiosk Mode",
          subtitle = "Hand device to walk-up customers to self-book a wash (Manager PIN locked)",
          badgeText = "PIN Lock",
          badgeFg = AquaSecondary,
          badgeBg = AquaContainer,
          icon = Icons.Default.EventAvailable,
          iconBg = AquaContainer,
          iconFg = AquaSecondary,
          tag = "hub_kiosk_mode_tile",
          onClick = onEnterKioskMode,
        )
      }

      item {
        val listed = state.publicListing?.listed ?: true
        HubActionTile(
          title = "Customer Map Front",
          subtitle = "Switch back to the public carwash finder view (${if (listed) "Listed on map" else "Hidden from map"})",
          badgeText = if (listed) "Live" else "Hidden",
          badgeFg = if (listed) EmeraldGreen else AmberWarning,
          badgeBg = if (listed) EmeraldSurface else AmberSurface,
          icon = Icons.Default.LocationOn,
          iconBg = CobaltContainer,
          iconFg = CobaltPrimary,
          tag = "hub_customer_front_tile",
          onClick = onSwitchToCustomerFront,
        )
      }
    }

    item {
      Spacer(modifier = Modifier.height(6.dp))
      OutlinedButton(
        onClick = onSignOut,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Sign Out", fontWeight = FontWeight.SemiBold)
      }
    }

    item { Spacer(modifier = Modifier.height(72.dp)) }
  }

  if (showSettingsDialog && state.shop != null) {
    ShopSettingsDialog(
      currentName = state.shop.name,
      currentPin = state.shop.managerPin,
      publicListing = state.publicListing,
      onDismiss = { showSettingsDialog = false },
      onSave = { n, p, addr, city, lat, lng, listed ->
        onUpdateShopSettings(n, p, addr, city, lat, lng, listed)
        showSettingsDialog = false
      },
    )
  }

  if (showBaySwitchDialog) {
    val activeStaff = state.staffList.filter { it.active }
    AlertDialog(
      onDismissRequest = { showBaySwitchDialog = false },
      title = { Text("Switch to Bay Staff View") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Pick a staff member to show only their assigned washes on this shared device. Exiting Bay Mode requires your 4-digit Manager PIN.",
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
          )
          if (activeStaff.isEmpty()) {
            Text(
              text = "Add active staff members in Staff & Pay first.",
              color = CrimsonAlert,
              style = MaterialTheme.typography.bodyMedium,
            )
          } else {
            activeStaff.forEach { st ->
              Button(
                onClick = {
                  onEnterBayStaffMode(st.id)
                  showBaySwitchDialog = false
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("${st.name} (${st.roleTitle})")
              }
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showBaySwitchDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun HubActionTile(
  title: String,
  subtitle: String,
  badgeText: String,
  badgeFg: Color,
  badgeBg: Color,
  icon: ImageVector,
  iconBg: Color,
  iconFg: Color,
  tag: String,
  onClick: () -> Unit,
) {
  DaylightCard(onClick = onClick, modifier = Modifier.testTag(tag)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(shape = RoundedCornerShape(14.dp), color = iconBg) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconFg,
          modifier = Modifier.padding(12.dp).size(24.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(text = title, style = MaterialTheme.typography.titleMedium, color = DeepNavyInk)
          StatusPill(text = badgeText, foreground = badgeFg, background = badgeBg)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SlateSecondaryInk)
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = "Open $title",
        tint = SlateSecondaryInk,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopSettingsDialog(
  currentName: String,
  currentPin: String,
  publicListing: PublicShopListing?,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    pin: String,
    address: String,
    city: String,
    latitude: Double,
    longitude: Double,
    listed: Boolean,
  ) -> Unit,
) {
  val defaultCity = SOUTH_AFRICA_CITY_PRESETS.first()
  var name by remember { mutableStateOf(currentName) }
  var address by remember { mutableStateOf(publicListing?.address?.ifBlank { defaultCity.suburbHint } ?: defaultCity.suburbHint) }
  var city by remember { mutableStateOf(publicListing?.city?.ifBlank { defaultCity.name } ?: defaultCity.name) }
  var latitude by remember { mutableDoubleStateOf(publicListing?.latitude ?: defaultCity.latitude) }
  var longitude by remember { mutableDoubleStateOf(publicListing?.longitude ?: defaultCity.longitude) }
  var listed by remember { mutableStateOf(publicListing?.listed ?: true) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Shop & Map Settings") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; error = null },
          label = { Text("Carwash Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_shop_name_input"),
        )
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
              text = "Manager: $PRESET_MANAGER_PIN · Staff Registration & Shift: $PRESET_STAFF_PIN",
              style = MaterialTheme.typography.bodySmall,
              color = DeepCobaltInk,
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Show on Customer Map", style = MaterialTheme.typography.titleSmall, color = DeepNavyInk)
            Text(
              text = if (listed) "Visible to customers browsing WashBay" else "Hidden from public map",
              style = MaterialTheme.typography.bodySmall,
              color = SlateSecondaryInk,
            )
          }
          Switch(
            checked = listed,
            onCheckedChange = { listed = it },
            modifier = Modifier.testTag("settings_listed_switch"),
          )
        }

        Text("City Preset", style = MaterialTheme.typography.labelLarge, color = CobaltPrimary)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SOUTH_AFRICA_CITY_PRESETS.forEach { preset ->
            FilterChip(
              selected = city.equals(preset.name, ignoreCase = true),
              onClick = {
                city = preset.name
                if (address.isBlank() || SOUTH_AFRICA_CITY_PRESETS.any { it.suburbHint == address }) {
                  address = preset.suburbHint
                }
                latitude = preset.latitude
                longitude = preset.longitude
              },
              label = { Text(preset.name) },
            )
          }
        }

        OutlinedTextField(
          value = city,
          onValueChange = { city = it },
          label = { Text("City / Region") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_city_input"),
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text("Street Address / Suburb") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_address_input"),
        )

        Text(
          text = "Tap map to fine-tune pin (${String.format("%.3f", latitude)}, ${String.format("%.3f", longitude)})",
          style = MaterialTheme.typography.labelSmall,
          color = SlateSecondaryInk,
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MapBaseSurface,
          border = BorderStroke(1.dp, CrispBorder),
          modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(14.dp)),
        ) {
          BoxWithConstraints(
            modifier = Modifier
              .fillMaxSize()
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  val nx = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                  val ny = (offset.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0.10f, 0.90f)
                  val (newLat, newLng) = unprojectNormalizedToLatLng(nx, ny)
                  latitude = newLat
                  longitude = newLng
                }
              },
          ) {
            val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val (pinX, pinY) = projectLatLngToNormalized(latitude, longitude)

            Canvas(modifier = Modifier.fillMaxSize()) {
              listOf(0.25f, 0.5f, 0.75f).forEach { r ->
                drawLine(MapRoadMinor, Offset(size.width * r, 0f), Offset(size.width * r, size.height), strokeWidth = 2f)
                drawLine(MapRoadMinor, Offset(0f, size.height * r), Offset(size.width, size.height * r), strokeWidth = 2f)
              }
              drawLine(MapRoadMajor, Offset(0f, size.height * 0.55f), Offset(size.width, size.height * 0.42f), strokeWidth = 5f)
            }

            Surface(
              shape = RoundedCornerShape(999.dp),
              color = CobaltPrimary,
              border = BorderStroke(2.dp, PureCardSurface),
              modifier = Modifier.offset {
                IntOffset((pinX * wPx - 16f).roundToInt(), (pinY * hPx - 16f).roundToInt())
              },
            ) {
              Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Selected pin location",
                tint = PureCardSurface,
                modifier = Modifier.padding(5.dp).size(18.dp),
              )
            }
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
          when {
            name.trim().isEmpty() -> error = "Shop name is required."
            else -> onSave(name, PRESET_MANAGER_PIN, address, city, latitude, longitude, listed)
          }
        },
        modifier = Modifier.testTag("settings_save_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

