package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.PublicShopListing
import com.example.data.SERVICE_MENU_CATEGORIES
import com.example.data.SOUTH_AFRICA_CITY_PRESETS
import com.example.data.formatZar
import com.example.data.projectLatLngToNormalized
import com.example.ui.components.DaylightCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AquaContainer
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DaylightCanvas
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.MapBaseSurface
import com.example.ui.theme.MapBlockTint
import com.example.ui.theme.MapParkTint
import com.example.ui.theme.MapRoadMajor
import com.example.ui.theme.MapRoadMinor
import com.example.ui.theme.MapWaterTint
import com.example.ui.theme.MutedInk
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.viewmodel.PublicDirectoryUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerMapHomeScreen(
  directoryState: PublicDirectoryUiState,
  signedInEmail: String?,
  isBusy: Boolean,
  snackbarHostState: SnackbarHostState,
  onRetryDirectory: () -> Unit,
  onSelectShopForBooking: (PublicShopListing) -> Unit,
  onConnectWithShopCode: (String) -> Unit,
  onOpenMyBookings: () -> Unit,
  onOpenHiddenTeamAccess: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("All") }
  var selectedShopId by remember { mutableStateOf<String?>(null) }

  val filteredShops = remember(directoryState.shops, searchQuery, selectedCategory) {
    val q = searchQuery.trim().lowercase()
    directoryState.shops.filter { shop ->
      val matchesQuery = q.isEmpty() ||
        shop.shopName.lowercase().contains(q) ||
        shop.city.lowercase().contains(q) ||
        shop.address.lowercase().contains(q) ||
        shop.joinCode.lowercase().contains(q)
      val matchesCat = selectedCategory == "All" ||
        shop.categories.any { it.equals(selectedCategory, ignoreCase = true) }
      matchesQuery && matchesCat
    }
  }

  LaunchedEffect(filteredShops) {
    if (selectedShopId == null || filteredShops.none { it.shopId == selectedShopId }) {
      selectedShopId = filteredShops.firstOrNull()?.shopId
    }
  }

  val selectedShop = filteredShops.firstOrNull { it.shopId == selectedShopId }

  Scaffold(
    containerColor = DaylightCanvas,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = PureCardSurface,
          titleContentColor = DeepNavyInk,
        ),
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CobaltPrimary,
            ) {
              Icon(
                imageVector = Icons.Default.LocalCarWash,
                contentDescription = "WashBay",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(8.dp).size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "WashBay",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = DeepNavyInk,
              )
              Text(
                text = "Find & book nearby carwashes",
                style = MaterialTheme.typography.labelSmall,
                color = SlateSecondaryInk,
              )
            }
          }
        },
        actions = {
          Surface(
            onClick = onOpenMyBookings,
            shape = RoundedCornerShape(999.dp),
            color = CobaltContainer,
            modifier = Modifier
              .padding(end = 12.dp)
              .height(48.dp)
              .testTag("customer_my_bookings_nav_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = DeepCobaltInk,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (signedInEmail.isNullOrBlank()) "My Bookings" else "Bookings",
                style = MaterialTheme.typography.labelLarge,
                color = DeepCobaltInk,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        },
      )
    },
    bottomBar = {
      CustomerDiscreetFooter(
        signedInEmail = signedInEmail,
        onOpenHiddenTeamAccess = onOpenHiddenTeamAccess,
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      val isWide = maxWidth >= 700.dp

      Column(modifier = Modifier.fillMaxSize()) {
        // Search & Filter Header
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(PureCardSurface)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search carwash name, city, suburb or code") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SlateSecondaryInk) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { searchQuery = "" },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = DaylightCanvas,
              unfocusedContainerColor = DaylightCanvas,
              focusedBorderColor = CobaltPrimary,
              unfocusedBorderColor = CrispBorder,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("customer_map_search_input"),
          )
          Spacer(modifier = Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All") + SERVICE_MENU_CATEGORIES) { cat ->
              FilterChip(
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                label = { Text(cat) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = CobaltContainer,
                  selectedLabelColor = DeepCobaltInk,
                ),
                modifier = Modifier.testTag("map_filter_chip_${cat.lowercase().replace(" ", "_")}"),
              )
            }
          }
        }
        HorizontalDivider(color = CrispBorder)

        if (isWide) {
          // Tablet / Foldable 2-pane Split: Map left, Company List right
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Column(
              modifier = Modifier
                .weight(1.15f)
                .fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CarwashVectorMapCard(
                shops = filteredShops,
                selectedShop = selectedShop,
                isLoading = directoryState.isLoading,
                onSelectPin = { selectedShopId = it.shopId },
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f),
              )
              SelectedShopQuickBanner(
                shop = selectedShop,
                isBusy = isBusy,
                onBookClick = onSelectShopForBooking,
              )
            }

            Box(
              modifier = Modifier
                .weight(0.85f)
                .fillMaxHeight(),
            ) {
              CarwashDirectoryList(
                shops = filteredShops,
                selectedShopId = selectedShopId,
                directoryState = directoryState,
                searchQuery = searchQuery,
                isBusy = isBusy,
                onRetryDirectory = onRetryDirectory,
                onSelectCard = { selectedShopId = it.shopId },
                onBookShop = onSelectShopForBooking,
                onConnectWithCode = onConnectWithShopCode,
              )
            }
          }
        } else {
          // Handheld Vertical Layout: Interactive Map + Directory List
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item {
              CarwashVectorMapCard(
                shops = filteredShops,
                selectedShop = selectedShop,
                isLoading = directoryState.isLoading,
                onSelectPin = { selectedShopId = it.shopId },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(280.dp),
              )
            }

            item {
              SelectedShopQuickBanner(
                shop = selectedShop,
                isBusy = isBusy,
                onBookClick = onSelectShopForBooking,
              )
            }

            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Carwash Locations (${filteredShops.size})",
                  style = MaterialTheme.typography.titleMedium,
                  color = DeepNavyInk,
                  fontWeight = FontWeight.Bold,
                )
                if (directoryState.shops.isNotEmpty()) {
                  Text(
                    text = "Tap any pin or card",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateSecondaryInk,
                  )
                }
              }
            }

            when {
              directoryState.isLoading && directoryState.shops.isEmpty() -> {
                item {
                  DaylightCard {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                      horizontalArrangement = Arrangement.Center,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = CobaltPrimary)
                      Spacer(modifier = Modifier.width(12.dp))
                      Text("Loading carwash map...", color = SlateSecondaryInk)
                    }
                  }
                }
              }

              directoryState.errorMessage != null && directoryState.shops.isEmpty() -> {
                item {
                  EmptyStateCard(
                    title = "Couldn't Load Carwashes",
                    message = directoryState.errorMessage,
                    icon = Icons.Default.LocationOn,
                    actionLabel = "Retry",
                    actionTag = "retry_directory_button",
                    onAction = onRetryDirectory,
                  )
                }
              }

              filteredShops.isEmpty() -> {
                item {
                  val cleanCode = searchQuery.trim().uppercase()
                  val looksLikeCode = cleanCode.matches(Regex("^[A-Z0-9]{4,12}$"))
                  EmptyStateCard(
                    title = if (directoryState.shops.isEmpty()) "No Carwashes Listed Yet" else "No Matching Carwashes",
                    message = if (looksLikeCode) {
                      "Want to open carwash code $cleanCode directly?"
                    } else {
                      "Try clearing filters or search by a 6-character carwash Shop Code."
                    },
                    icon = Icons.Default.DirectionsCar,
                    actionLabel = if (looksLikeCode) "Open Code $cleanCode" else "Clear Filters",
                    actionTag = if (looksLikeCode) "connect_by_code_button" else "clear_map_filters_button",
                    onAction = {
                      if (looksLikeCode) {
                        onConnectWithShopCode(cleanCode)
                      } else {
                        searchQuery = ""
                        selectedCategory = "All"
                      }
                    },
                  )
                }
              }

              else -> {
                items(filteredShops, key = { it.shopId }) { shop ->
                  CarwashDirectoryCard(
                    shop = shop,
                    selected = shop.shopId == selectedShopId,
                    isBusy = isBusy,
                    onClick = { selectedShopId = shop.shopId },
                    onBookClick = { onSelectShopForBooking(shop) },
                  )
                }
              }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
          }
        }
      }
    }
  }
}

@Composable
private fun CarwashDirectoryList(
  shops: List<PublicShopListing>,
  selectedShopId: String?,
  directoryState: PublicDirectoryUiState,
  searchQuery: String,
  isBusy: Boolean,
  onRetryDirectory: () -> Unit,
  onSelectCard: (PublicShopListing) -> Unit,
  onBookShop: (PublicShopListing) -> Unit,
  onConnectWithCode: (String) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Text(
        text = "Carwash Companies (${shops.size})",
        style = MaterialTheme.typography.titleMedium,
        color = DeepNavyInk,
        fontWeight = FontWeight.Bold,
      )
    }
    if (directoryState.errorMessage != null && directoryState.shops.isEmpty()) {
      item {
        EmptyStateCard(
          title = "Couldn't Load Carwashes",
          message = directoryState.errorMessage,
          icon = Icons.Default.LocationOn,
          actionLabel = "Retry",
          onAction = onRetryDirectory,
        )
      }
    } else if (shops.isEmpty() && !directoryState.isLoading) {
      val cleanCode = searchQuery.trim().uppercase()
      val looksLikeCode = cleanCode.matches(Regex("^[A-Z0-9]{4,12}$"))
      item {
        EmptyStateCard(
          title = "No Carwashes Found",
          message = if (looksLikeCode) "Connect directly using Shop Code $cleanCode." else "Adjust your search or category filter.",
          icon = Icons.Default.DirectionsCar,
          actionLabel = if (looksLikeCode) "Open Code $cleanCode" else null,
          onAction = if (looksLikeCode) ({ onConnectWithCode(cleanCode) }) else null,
        )
      }
    } else {
      items(shops, key = { it.shopId }) { shop ->
        CarwashDirectoryCard(
          shop = shop,
          selected = shop.shopId == selectedShopId,
          isBusy = isBusy,
          onClick = { onSelectCard(shop) },
          onBookClick = { onBookShop(shop) },
        )
      }
    }
  }
}

@Composable
private fun CarwashVectorMapCard(
  shops: List<PublicShopListing>,
  selectedShop: PublicShopListing?,
  isLoading: Boolean,
  onSelectPin: (PublicShopListing) -> Unit,
  modifier: Modifier = Modifier,
) {
  var zoom by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }

  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(20.dp))
      .testTag("customer_carwash_map"),
    shape = RoundedCornerShape(20.dp),
    color = MapBaseSurface,
    border = BorderStroke(1.dp, CrispBorder),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .clipToBounds()
        .pointerInput(Unit) {
          detectTransformGestures { _, pan, gestureZoom, _ ->
            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.2f)
            zoom = nextZoom
            val maxPanX = size.width * (nextZoom - 1f) * 0.55f + 120f
            val maxPanY = size.height * (nextZoom - 1f) * 0.55f + 120f
            panOffset = Offset(
              x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
              y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY),
            )
          }
        },
    ) {
      val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
      val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

      fun mapPoint(normX: Float, normY: Float): Offset {
        val cx = widthPx / 2f
        val cy = heightPx / 2f
        val px = normX * widthPx
        val py = normY * heightPx
        return Offset(
          x = cx + (px - cx) * zoom + panOffset.x,
          y = cy + (py - cy) * zoom + panOffset.y,
        )
      }

      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Neighborhood blocks & greenbelts
        drawRoundRect(
          color = MapParkTint,
          topLeft = mapPoint(0.10f, 0.14f),
          size = Size(w * 0.20f * zoom, h * 0.18f * zoom),
          cornerRadius = CornerRadius(24f, 24f),
        )
        drawRoundRect(
          color = MapParkTint,
          topLeft = mapPoint(0.66f, 0.22f),
          size = Size(w * 0.22f * zoom, h * 0.20f * zoom),
          cornerRadius = CornerRadius(24f, 24f),
        )
        drawRoundRect(
          color = MapBlockTint,
          topLeft = mapPoint(0.34f, 0.12f),
          size = Size(w * 0.26f * zoom, h * 0.28f * zoom),
          cornerRadius = CornerRadius(18f, 18f),
        )
        drawRoundRect(
          color = MapBlockTint,
          topLeft = mapPoint(0.42f, 0.48f),
          size = Size(w * 0.30f * zoom, h * 0.24f * zoom),
          cornerRadius = CornerRadius(18f, 18f),
        )

        // Coastal / river ribbon on lower edge
        val waterPath = Path().apply {
          val p0 = mapPoint(0f, 0.86f)
          val p1 = mapPoint(0.45f, 0.92f)
          val p2 = mapPoint(1f, 0.78f)
          val p3 = mapPoint(1f, 1.05f)
          val p4 = mapPoint(0f, 1.05f)
          moveTo(p0.x, p0.y)
          quadraticTo(p1.x, p1.y, p2.x, p2.y)
          lineTo(p3.x, p3.y)
          lineTo(p4.x, p4.y)
          close()
        }
        drawPath(path = waterPath, color = MapWaterTint)

        // Secondary street grid
        val gridRatios = listOf(0.18f, 0.36f, 0.54f, 0.72f, 0.88f)
        gridRatios.forEach { r ->
          drawLine(
            color = MapRoadMinor,
            start = mapPoint(r, 0f),
            end = mapPoint(r, 1f),
            strokeWidth = 2.5f * zoom.coerceAtMost(1.8f),
          )
          drawLine(
            color = MapRoadMinor,
            start = mapPoint(0f, r),
            end = mapPoint(1f, r),
            strokeWidth = 2.5f * zoom.coerceAtMost(1.8f),
          )
        }

        // Major arterial highways connecting regions
        val arteries = listOf(
          mapPoint(0.12f, 0.80f) to mapPoint(0.72f, 0.28f),
          mapPoint(0.08f, 0.42f) to mapPoint(0.92f, 0.56f),
          mapPoint(0.68f, 0.10f) to mapPoint(0.88f, 0.78f),
        )
        arteries.forEach { (start, end) ->
          drawLine(
            color = MapRoadMajor,
            start = start,
            end = end,
            strokeWidth = 7f * zoom.coerceAtMost(1.8f),
            cap = StrokeCap.Round,
          )
        }
      }

      // Regional city captions
      SOUTH_AFRICA_CITY_PRESETS.forEach { city ->
        val (nx, ny) = projectLatLngToNormalized(city.latitude, city.longitude)
        val pt = mapPoint(nx, ny)
        if (pt.x in 24f..(widthPx - 60f) && pt.y in 20f..(heightPx - 20f)) {
          Text(
            text = city.name,
            style = MaterialTheme.typography.labelSmall,
            color = MutedInk.copy(alpha = 0.75f),
            modifier = Modifier.offset {
              IntOffset((pt.x - 24f).roundToInt(), (pt.y + 18f).roundToInt())
            },
          )
        }
      }

      // Clickable Carwash Pins
      shops.forEachIndexed { idx, shop ->
        val (nx, ny) = projectLatLngToNormalized(shop.latitude, shop.longitude)
        // Small deterministic nudge if two shops share identical city coordinates
        val offsetIndex = shops.take(idx).count {
          val (px, py) = projectLatLngToNormalized(it.latitude, it.longitude)
          kotlin.math.abs(px - nx) < 0.04f && kotlin.math.abs(py - ny) < 0.04f
        }
        val adjustedX = (nx + (offsetIndex % 3) * 0.06f - if (offsetIndex > 0) 0.04f else 0f).coerceIn(0.10f, 0.88f)
        val adjustedY = (ny + (offsetIndex / 3) * 0.08f).coerceIn(0.12f, 0.84f)
        val screenPt = mapPoint(adjustedX, adjustedY)
        val isSelected = selectedShop?.shopId == shop.shopId

        Surface(
          onClick = { onSelectPin(shop) },
          shape = RoundedCornerShape(999.dp),
          color = if (isSelected) CobaltPrimary else PureCardSurface,
          border = BorderStroke(
            width = if (isSelected) 2.dp else 1.5.dp,
            color = if (isSelected) PureCardSurface else CobaltPrimary,
          ),
          shadowElevation = if (isSelected) 6.dp else 2.dp,
          modifier = Modifier
            .offset {
              IntOffset((screenPt.x - 58f).roundToInt(), (screenPt.y - 24f).roundToInt())
            }
            .testTag("map_shop_pin_${shop.shopId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.LocalCarWash,
              contentDescription = shop.shopName,
              tint = if (isSelected) PureCardSurface else CobaltPrimary,
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = "R${shop.startingPriceZar.toInt()}+",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (isSelected) PureCardSurface else DeepNavyInk,
            )
          }
        }
      }

      // Live Badge Top Left
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = PureCardSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, CrispBorder),
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(10.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(if (isLoading) CobaltPrimary else EmeraldGreen),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${shops.size} active carwash${if (shops.size == 1) "" else "es"}",
            style = MaterialTheme.typography.labelSmall,
            color = DeepNavyInk,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      // Zoom / Reset Controls Top Right
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = PureCardSurface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, CrispBorder),
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(10.dp),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          IconButton(
            onClick = { zoom = (zoom + 0.4f).coerceAtMost(3.2f) },
            modifier = Modifier.size(48.dp).testTag("map_zoom_in_button"),
          ) {
            Icon(Icons.Default.Add, contentDescription = "Zoom in", tint = DeepNavyInk)
          }
          HorizontalDivider(color = CrispBorder, modifier = Modifier.width(28.dp))
          IconButton(
            onClick = { zoom = (zoom - 0.4f).coerceAtLeast(1f) },
            modifier = Modifier.size(48.dp).testTag("map_zoom_out_button"),
          ) {
            Icon(Icons.Default.Remove, contentDescription = "Zoom out", tint = DeepNavyInk)
          }
          HorizontalDivider(color = CrispBorder, modifier = Modifier.width(28.dp))
          IconButton(
            onClick = {
              zoom = 1f
              panOffset = Offset.Zero
            },
            modifier = Modifier.size(48.dp).testTag("map_reset_button"),
          ) {
            Icon(Icons.Default.MyLocation, contentDescription = "Reset map view", tint = CobaltPrimary)
          }
        }
      }
    }
  }
}

@Composable
private fun SelectedShopQuickBanner(
  shop: PublicShopListing?,
  isBusy: Boolean,
  onBookClick: (PublicShopListing) -> Unit,
) {
  AnimatedVisibility(
    visible = shop != null,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
  ) {
    if (shop != null) {
      DaylightCard(
        containerColor = PureCardSurface,
        borderColor = CobaltPrimary.copy(alpha = 0.45f),
        modifier = Modifier.testTag("selected_map_shop_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = shop.shopName,
                style = MaterialTheme.typography.titleMedium,
                color = DeepNavyInk,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              StatusPill(
                text = "From R${shop.startingPriceZar.toInt()}",
                foreground = EmeraldGreen,
                background = EmeraldSurface,
              )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
              text = listOfNotNull(
                shop.address.ifBlank { null },
                shop.city.ifBlank { null },
              ).joinToString(" · ").ifBlank { "Open for online booking" },
              style = MaterialTheme.typography.bodySmall,
              color = SlateSecondaryInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${shop.openHoursLabel} · ${shop.baysCount} wash bay(s)",
              style = MaterialTheme.typography.labelSmall,
              color = AquaSecondary,
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Button(
            onClick = { onBookClick(shop) },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
            modifier = Modifier.height(48.dp).testTag("selected_shop_book_button"),
          ) {
            Text("Book Online", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarwashDirectoryCard(
  shop: PublicShopListing,
  selected: Boolean,
  isBusy: Boolean,
  onClick: () -> Unit,
  onBookClick: () -> Unit,
) {
  DaylightCard(
    onClick = onClick,
    borderColor = if (selected) CobaltPrimary else CrispBorder,
    modifier = Modifier.testTag("shop_listing_card_${shop.shopId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (selected) CobaltPrimary else CobaltContainer,
        ) {
          Icon(
            imageVector = Icons.Default.Storefront,
            contentDescription = null,
            tint = if (selected) PureCardSurface else CobaltPrimary,
            modifier = Modifier.padding(10.dp).size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = shop.shopName,
            style = MaterialTheme.typography.titleMedium,
            color = DeepNavyInk,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = listOfNotNull(
              shop.city.ifBlank { null },
              shop.address.ifBlank { null },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = SlateSecondaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      StatusPill(
        text = "From ${formatZar(shop.startingPriceZar)}",
        foreground = DeepCobaltInk,
        background = CobaltContainer,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Schedule, contentDescription = null, tint = AquaSecondary, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = shop.openHoursLabel,
          style = MaterialTheme.typography.labelSmall,
          color = SlateSecondaryInk,
        )
      }
      Text(
        text = "• ${shop.baysCount} bay(s) · Code ${shop.joinCode}",
        style = MaterialTheme.typography.labelSmall,
        color = SlateSecondaryInk,
      )
    }

    if (shop.categories.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        shop.categories.take(4).forEach { cat ->
          StatusPill(
            text = cat,
            foreground = AquaSecondary,
            background = AquaContainer,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      if (selected) {
        Button(
          onClick = onBookClick,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(48.dp).testTag("directory_book_btn_${shop.shopId}"),
        ) {
          Text("Book Online", fontWeight = FontWeight.SemiBold)
        }
      } else {
        OutlinedButton(
          onClick = onBookClick,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(48.dp).testTag("directory_book_btn_${shop.shopId}"),
        ) {
          Text("Select & Book")
        }
      }
    }
  }
}

@Composable
private fun CustomerDiscreetFooter(
  signedInEmail: String?,
  onOpenHiddenTeamAccess: () -> Unit,
) {
  Surface(
    color = PureCardSurface,
    border = BorderStroke(1.dp, CrispBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "WashBay · Customer Booking",
          style = MaterialTheme.typography.labelMedium,
          color = SlateSecondaryInk,
        )
        Text(
          text = if (signedInEmail.isNullOrBlank()) {
            "Browse local carwashes & book bays online"
          } else {
            "Signed in: $signedInEmail"
          },
          style = MaterialTheme.typography.labelSmall,
          color = MutedInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Discreet transparent trigger with a very faint translucent dot in the trailing footer corner
      val interactionSource = remember { MutableInteractionSource() }
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, radius = 24.dp),
            role = Role.Button,
            onClickLabel = "Team access",
            onClick = onOpenHiddenTeamAccess,
          )
          .semantics { contentDescription = "Team access" }
          .testTag("secret_team_pin_button"),
      ) {
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(MutedInk.copy(alpha = 0.20f)),
        )
      }
    }
  }
}
