package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.CarwashRepository
import com.example.data.DuoAppMode
import com.example.data.PublicShopListing
import com.example.data.RepeatBookingDraft
import com.example.data.UserRole
import com.example.ui.components.DaylightCard
import com.example.ui.components.ManagerPinUnlockDialog
import com.example.ui.screens.AuthCardContent
import com.example.ui.screens.BookingFormDialog
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.CustomerMapHomeScreen
import com.example.ui.screens.CustomerPortalScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HiddenTeamAccessDialog
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PreWashInspectionDialog
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.ShopHubScreen
import com.example.ui.screens.ShopSetupScreen
import com.example.ui.screens.StaffAndPayScreen
import com.example.ui.screens.signOut
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DaylightCanvas
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk
import com.example.ui.theme.WashBayTheme
import com.example.ui.viewmodel.DateFilter
import com.example.ui.viewmodel.PublicDirectoryUiState
import com.example.ui.viewmodel.PublicDirectoryViewModel
import com.example.ui.viewmodel.SessionState
import com.example.ui.viewmodel.ShopDashboardState
import com.example.ui.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class MainDestination(val label: String, val icon: ImageVector) {
  DASHBOARD("Home", Icons.Default.Dashboard),
  BOOKINGS("Bookings", Icons.Default.DirectionsCar),
  CUSTOMERS("Customers", Icons.Default.People),
  STAFF_PAY("Staff & Pay", Icons.Default.Payments),
  SHOP("Shop", Icons.Default.Storefront),
}

enum class ShopSubScreen(val title: String) {
  HUB("Shop Hub"),
  FINANCE("Expenses & Profit"),
  INVENTORY("Inventory & Stock"),
  SERVICES("Services & Pricing"),
  SCHEDULE("Schedule & Blocks"),
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      WashBayTheme {
        AppRoot()
      }
    }
  }
}

@Composable
fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  val directoryViewModel: PublicDirectoryViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        PublicDirectoryViewModel(repository = CarwashRepository(app))
      }
    },
  )
  val directoryState by directoryViewModel.uiState.collectAsStateWithLifecycle()

  var pendingJoinCode by remember { mutableStateOf<String?>(null) }
  var pendingShopName by remember { mutableStateOf<String?>(null) }
  var openCustomerPortalOnShop by remember { mutableStateOf(false) }
  var desiredCustomerPortalTab by remember { mutableIntStateOf(0) }
  var showCustomerAuthDialog by remember { mutableStateOf(false) }
  var showHiddenTeamDialog by remember { mutableStateOf(false) }
  var showTeamSetupScreen by remember { mutableStateOf(false) }

  val guestSnackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  if (user == null) {
    CustomerMapHomeScreen(
      directoryState = directoryState,
      signedInEmail = null,
      isBusy = false,
      snackbarHostState = guestSnackbarHostState,
      onRetryDirectory = { directoryViewModel.retry() },
      onSelectShopForBooking = { shop ->
        pendingJoinCode = shop.joinCode
        pendingShopName = shop.shopName
        desiredCustomerPortalTab = 0
        openCustomerPortalOnShop = true
        showCustomerAuthDialog = true
      },
      onConnectWithShopCode = { code ->
        pendingJoinCode = code
        pendingShopName = "Carwash ($code)"
        desiredCustomerPortalTab = 0
        openCustomerPortalOnShop = true
        showCustomerAuthDialog = true
      },
      onOpenMyBookings = {
        pendingShopName = null
        desiredCustomerPortalTab = 1
        showCustomerAuthDialog = true
      },
      onOpenHiddenTeamAccess = { showHiddenTeamDialog = true },
    )

    if (showCustomerAuthDialog) {
      CustomerAuthModalDialog(
        shopName = pendingShopName,
        onDismiss = { showCustomerAuthDialog = false },
        onAuthSuccess = {
          showCustomerAuthDialog = false
          scope.launch {
            guestSnackbarHostState.showSnackbar("Signed in!")
          }
        },
      )
    }

    if (showHiddenTeamDialog) {
      HiddenTeamAccessDialog(
        isSignedIn = false,
        userEmail = null,
        sessionState = null,
        dashboardState = null,
        isBusy = false,
        onDismiss = { showHiddenTeamDialog = false },
        onUnlockManagerOps = { false },
        onVerifyStaffRegistrationPin = { false },
        onRegisterEmployeeAndEnterBayMode = { _, _, _, _, _, _, _ -> },
        onUnlockSignedInStaff = { false },
        onOpenTeamSetup = {},
        onSignOut = {},
      )
    }
  } else {
    key(user.uid) {
      AuthenticatedDuoWorkspace(
        currentUser = user,
        directoryState = directoryState,
        onRetryDirectory = { directoryViewModel.retry() },
        pendingJoinCode = pendingJoinCode,
        onClearPendingJoinCode = {
          pendingJoinCode = null
          pendingShopName = null
        },
        openCustomerPortalOnShop = openCustomerPortalOnShop,
        onSetOpenCustomerPortal = { openCustomerPortalOnShop = it },
        desiredCustomerPortalTab = desiredCustomerPortalTab,
        onSetDesiredCustomerPortalTab = { desiredCustomerPortalTab = it },
        showHiddenTeamDialog = showHiddenTeamDialog,
        onSetShowHiddenTeamDialog = { showHiddenTeamDialog = it },
        showTeamSetupScreen = showTeamSetupScreen,
        onSetShowTeamSetupScreen = { showTeamSetupScreen = it },
      )
    }
  }
}

@Composable
private fun AuthenticatedDuoWorkspace(
  currentUser: FirebaseUser,
  directoryState: PublicDirectoryUiState,
  onRetryDirectory: () -> Unit,
  pendingJoinCode: String?,
  onClearPendingJoinCode: () -> Unit,
  openCustomerPortalOnShop: Boolean,
  onSetOpenCustomerPortal: (Boolean) -> Unit,
  desiredCustomerPortalTab: Int,
  onSetDesiredCustomerPortalTab: (Int) -> Unit,
  showHiddenTeamDialog: Boolean,
  onSetShowHiddenTeamDialog: (Boolean) -> Unit,
  showTeamSetupScreen: Boolean,
  onSetShowTeamSetupScreen: (Boolean) -> Unit,
) {
  val currentUserId = currentUser.uid
  val currentUserEmail = currentUser.email.orEmpty()
  val context = LocalContext.current
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val scope = rememberCoroutineScope()
  var isEmailVerified by remember(currentUser.uid, currentUser.isEmailVerified) {
    mutableStateOf(currentUser.isEmailVerified)
  }

  val viewModel: ShopViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        ShopViewModel(
          repository = CarwashRepository(app),
          currentUserId = currentUserId,
          currentUserEmail = currentUserEmail,
        )
      }
    },
  )

  val session by viewModel.sessionState.collectAsStateWithLifecycle()
  val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
  val duoMode by viewModel.duoMode.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.snackbarEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  // Handle pending carwash selection made while signed out or switching shops
  LaunchedEffect(session, pendingJoinCode, dashboardState.shop?.joinCode, showTeamSetupScreen) {
    val code = pendingJoinCode ?: return@LaunchedEffect
    when (val s = session) {
      is SessionState.NeedsSetup -> {
        if (!showTeamSetupScreen) {
          viewModel.joinShopAsCustomer(code)
          onClearPendingJoinCode()
          onSetOpenCustomerPortal(true)
        }
      }
      is SessionState.Ready -> {
        when (s.userLink.roleEnum()) {
          UserRole.CUSTOMER -> {
            if (!dashboardState.shop?.joinCode.equals(code, ignoreCase = true)) {
              viewModel.joinShopAsCustomer(code)
            }
            onClearPendingJoinCode()
            onSetOpenCustomerPortal(true)
          }
          UserRole.MANAGER -> {
            if (dashboardState.shop != null) {
              if (dashboardState.shop?.joinCode.equals(code, ignoreCase = true)) {
                onSetOpenCustomerPortal(true)
              } else {
                snackbarHostState.showSnackbar(
                  "Signed in as manager for ${dashboardState.shop?.name}. Sign out in Team Portal to book other shops."
                )
              }
              onClearPendingJoinCode()
            }
          }
          UserRole.STAFF -> {
            if (dashboardState.shop != null) {
              snackbarHostState.showSnackbar(
                "Signed in as staff for ${dashboardState.shop?.name}. Tap the footer dot to unlock your shift."
              )
              onClearPendingJoinCode()
            }
          }
        }
      }
      else -> Unit
    }
  }

  fun handleShopBookFromMap(shop: PublicShopListing) {
    when (val s = session) {
      is SessionState.NeedsSetup -> {
        viewModel.joinShopAsCustomer(shop.joinCode)
        onSetDesiredCustomerPortalTab(0)
        onSetOpenCustomerPortal(true)
      }
      is SessionState.Ready -> {
        when (s.userLink.roleEnum()) {
          UserRole.CUSTOMER -> {
            if (s.userLink.shopId != shop.shopId) {
              viewModel.joinShopAsCustomer(shop.joinCode)
            }
            onSetDesiredCustomerPortalTab(0)
            onSetOpenCustomerPortal(true)
          }
          UserRole.MANAGER -> {
            if (s.userLink.shopId == shop.shopId) {
              onSetDesiredCustomerPortalTab(0)
              onSetOpenCustomerPortal(true)
            } else {
              scope.launch {
                snackbarHostState.showSnackbar(
                  "You are signed in as manager for ${dashboardState.shop?.name ?: "your shop"}. Tap 'Book Online' on your own carwash or sign out in the footer portal."
                )
              }
            }
          }
          UserRole.STAFF -> {
            scope.launch {
              snackbarHostState.showSnackbar(
                "Signed in as team staff. Sign out via the footer dot to book as a customer."
              )
            }
          }
        }
      }
      else -> Unit
    }
  }

  fun handleOpenMyBookings() {
    when (val s = session) {
      is SessionState.Ready -> {
        if (s.userLink.roleEnum() == UserRole.CUSTOMER || s.userLink.roleEnum() == UserRole.MANAGER) {
          onSetDesiredCustomerPortalTab(1)
          onSetOpenCustomerPortal(true)
        } else {
          scope.launch {
            snackbarHostState.showSnackbar("Staff accounts view assigned bay jobs via the footer access dot.")
          }
        }
      }
      is SessionState.NeedsSetup -> {
        scope.launch {
          snackbarHostState.showSnackbar("Pick any carwash on the map and tap Book Online to get started.")
        }
      }
      else -> Unit
    }
  }

  // Decide between Hidden Team Setup / Backstage Shell vs Default Customer Map Front
  if (session is SessionState.NeedsSetup && showTeamSetupScreen) {
    val setupSession = session as SessionState.NeedsSetup
    ShopSetupScreen(
      userEmail = currentUserEmail,
      isEmailVerified = isEmailVerified,
      pendingInvite = setupSession.pendingInvite,
      isBusy = isBusy,
      onCreateShop = { name, pin ->
        viewModel.createShop(name, pin)
        onSetShowTeamSetupScreen(false)
      },
      onAcceptInvite = { invite ->
        viewModel.acceptInvite(invite)
        onSetShowTeamSetupScreen(false)
      },
      onJoinByCode = { code ->
        viewModel.joinShopByCode(code)
        onSetShowTeamSetupScreen(false)
      },
      onJoinAsCustomer = { code ->
        viewModel.joinShopAsCustomer(code)
        onSetShowTeamSetupScreen(false)
        onSetDesiredCustomerPortalTab(0)
        onSetOpenCustomerPortal(true)
      },
      onResendVerification = {
        scope.launch { runCatching { currentUser.sendEmailVerification().await() } }
      },
      onRefreshVerification = {
        scope.launch {
          runCatching {
            currentUser.reload().await()
            isEmailVerified = Firebase.auth.currentUser?.isEmailVerified ?: isEmailVerified
          }
          viewModel.refreshPendingInvite()
        }
      },
      onSignOut = {
        onSetShowTeamSetupScreen(false)
        signOut(credentialManager = credentialManager, scope = scope)
      },
      onBackToCustomerMap = { onSetShowTeamSetupScreen(false) },
    )
    return
  }

  val inBackstageOps = session is SessionState.Ready && duoMode != DuoAppMode.CUSTOMER_FRONT

  if (!inBackstageOps) {
    val readyRole = (session as? SessionState.Ready)?.userLink?.roleEnum()
    val showSelectedPortal =
      openCustomerPortalOnShop &&
        session is SessionState.Ready &&
        (readyRole == UserRole.CUSTOMER || readyRole == UserRole.MANAGER)

    if (showSelectedPortal) {
      CustomerSelectedShopScreen(
        state = dashboardState,
        isBusy = isBusy,
        initialTab = desiredCustomerPortalTab,
        snackbarHostState = snackbarHostState,
        onBackToMap = { onSetOpenCustomerPortal(false) },
        onSubmitBookingRequest = { cName, cPhone, car, plate, srv, addOns, date, time, notes, onDone ->
          viewModel.submitOnlineBookingRequest(
            customerName = cName,
            customerPhone = cPhone,
            carDetails = car,
            carPlate = plate,
            service = srv,
            selectedAddOns = addOns,
            scheduledDate = date,
            startTimeMinutes = time,
            notes = notes,
            onSubmitted = onDone,
          )
        },
        onCancelPendingBooking = { bookingId -> viewModel.cancelOwnPendingBooking(bookingId) },
        onSignOut = {
          onSetOpenCustomerPortal(false)
          signOut(credentialManager = credentialManager, scope = scope)
        },
      )
    } else {
      CustomerMapHomeScreen(
        directoryState = directoryState,
        signedInEmail = currentUserEmail.ifBlank { null },
        isBusy = isBusy,
        snackbarHostState = snackbarHostState,
        onRetryDirectory = onRetryDirectory,
        onSelectShopForBooking = { shop -> handleShopBookFromMap(shop) },
        onConnectWithShopCode = { code ->
          when (val s = session) {
            is SessionState.NeedsSetup -> {
              viewModel.joinShopAsCustomer(code)
              onSetDesiredCustomerPortalTab(0)
              onSetOpenCustomerPortal(true)
            }
            is SessionState.Ready -> {
              if (s.userLink.roleEnum() == UserRole.CUSTOMER) {
                viewModel.joinShopAsCustomer(code)
                onSetDesiredCustomerPortalTab(0)
                onSetOpenCustomerPortal(true)
              } else if (dashboardState.shop?.joinCode.equals(code, ignoreCase = true)) {
                onSetDesiredCustomerPortalTab(0)
                onSetOpenCustomerPortal(true)
              } else {
                scope.launch {
                  snackbarHostState.showSnackbar("Sign out via the footer access dot to connect as a customer.")
                }
              }
            }
            else -> Unit
          }
        },
        onOpenMyBookings = { handleOpenMyBookings() },
        onOpenHiddenTeamAccess = { onSetShowHiddenTeamDialog(true) },
      )
    }

    if (showHiddenTeamDialog) {
      HiddenTeamAccessDialog(
        isSignedIn = true,
        userEmail = currentUserEmail,
        sessionState = session,
        dashboardState = dashboardState,
        isBusy = isBusy,
        onDismiss = { onSetShowHiddenTeamDialog(false) },
        onUnlockManagerOps = { pin -> viewModel.unlockManagerOpsWithPin(pin) },
        onVerifyStaffRegistrationPin = { pin -> viewModel.verifyStaffRegistrationPin(pin) },
        onRegisterEmployeeAndEnterBayMode = { name, phone, roleTitle, linkedEmail, commType, commVal, onDone ->
          viewModel.registerEmployeeAndEnterBayMode(
            name = name,
            phone = phone,
            roleTitle = roleTitle,
            linkedEmail = linkedEmail,
            commissionType = commType,
            commissionValue = commVal,
            onRegistered = onDone,
          )
        },
        onUnlockSignedInStaff = { pin -> viewModel.unlockSignedInStaffWithPin(pin) },
        onOpenTeamSetup = { onSetShowTeamSetupScreen(true) },
        onSignOut = {
          onSetOpenCustomerPortal(false)
          signOut(credentialManager = credentialManager, scope = scope)
        },
      )
    }
    return
  }

  // Unlocked Hidden Operations / Kiosk / Bay Staff Workspace
  when (val s = session) {
    SessionState.Loading -> {
      Box(
        modifier = Modifier.fillMaxSize().background(DaylightCanvas),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = CobaltPrimary)
      }
    }

    is SessionState.Error -> {
      Box(
        modifier = Modifier.fillMaxSize().background(DaylightCanvas).padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        DaylightCard {
          Text("Unable to load workspace", style = MaterialTheme.typography.titleLarge, color = CrimsonAlert)
          Spacer(modifier = Modifier.height(8.dp))
          Text(s.message, style = MaterialTheme.typography.bodyMedium, color = DeepNavyInk)
          Spacer(modifier = Modifier.height(16.dp))
          Button(onClick = { viewModel.refreshPendingInvite() }) { Text("Retry") }
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(onClick = { viewModel.lockToCustomerFront() }) { Text("Customer View") }
        }
      }
    }

    is SessionState.Ready -> {
      CarwashMainShell(
        viewModel = viewModel,
        state = dashboardState,
        isBusy = isBusy,
        snackbarHostState = snackbarHostState,
        onLockToCustomerFront = {
          onSetOpenCustomerPortal(false)
          viewModel.lockToCustomerFront()
        },
        onSignOut = {
          onSetOpenCustomerPortal(false)
          signOut(credentialManager = credentialManager, scope = scope)
        },
      )
    }

    is SessionState.NeedsSetup -> {
      viewModel.lockToCustomerFront()
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerSelectedShopScreen(
  state: ShopDashboardState,
  isBusy: Boolean,
  initialTab: Int,
  snackbarHostState: SnackbarHostState,
  onBackToMap: () -> Unit,
  onSubmitBookingRequest: (
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: com.example.data.WashService,
    selectedAddOns: List<com.example.data.ServiceAddOn>,
    scheduledDate: String,
    startTimeMinutes: Long,
    notes: String,
    onSubmitted: () -> Unit,
  ) -> Unit,
  onCancelPendingBooking: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  BackHandler { onBackToMap() }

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
        navigationIcon = {
          IconButton(
            onClick = onBackToMap,
            modifier = Modifier.testTag("customer_back_to_map_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to carwash map")
          }
        },
        title = {
          Column {
            Text(
              text = state.shop?.name ?: "WashBay",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Online Customer Portal",
              style = MaterialTheme.typography.labelSmall,
              color = AquaSecondary,
            )
          }
        },
        actions = {
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.testTag("customer_sign_out_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = SlateSecondaryInk)
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      when {
        state.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = CobaltPrimary)
          }
        }
        state.errorMessage != null -> {
          Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            DaylightCard {
              Text("Sync Error", style = MaterialTheme.typography.titleLarge, color = CrimsonAlert)
              Spacer(modifier = Modifier.height(6.dp))
              Text(state.errorMessage, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
        else -> {
          CustomerPortalScreen(
            state = state,
            isBusy = isBusy,
            initialTab = initialTab,
            onSubmitBookingRequest = onSubmitBookingRequest,
            onCancelPendingBooking = onCancelPendingBooking,
            onSwitchShop = onBackToMap,
          )
        }
      }
    }
  }
}

@Composable
private fun CustomerAuthModalDialog(
  shopName: String?,
  onDismiss: () -> Unit,
  onAuthSuccess: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (shopName.isNullOrBlank()) "Customer Account" else "Book at $shopName",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 480.dp)
          .verticalScroll(rememberScrollState()),
      ) {
        AuthCardContent(
          isTeamAuth = false,
          subtitleOverride = if (shopName.isNullOrBlank()) {
            "Sign in or create a free customer account to view and manage your online carwash bookings."
          } else {
            "Sign in or create a free account to pick your wash package and bay slot at $shopName."
          },
          onAuthSuccess = onAuthSuccess,
        )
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

private data class InspectionRequest(
  val booking: Booking,
  val transitionTarget: BookingStatus? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarwashMainShell(
  viewModel: ShopViewModel,
  state: ShopDashboardState,
  isBusy: Boolean,
  snackbarHostState: SnackbarHostState,
  onLockToCustomerFront: () -> Unit,
  onSignOut: () -> Unit,
) {
  val isManager = state.effectiveRole == UserRole.MANAGER
  var activeTab by remember { mutableStateOf(MainDestination.DASHBOARD) }
  var shopSubScreen by remember { mutableStateOf(ShopSubScreen.HUB) }
  var showPinUnlockDialog by remember { mutableStateOf(false) }
  var showNewBookingDialog by remember { mutableStateOf(false) }
  var repeatBookingDraft by remember { mutableStateOf<RepeatBookingDraft?>(null) }
  var editingBooking by remember { mutableStateOf<Booking?>(null) }
  var inspectionRequest by remember { mutableStateOf<InspectionRequest?>(null) }

  fun requestStatusTransition(booking: Booking, targetStatus: BookingStatus) {
    val requiresInspection =
      (targetStatus == BookingStatus.IN_PROGRESS || targetStatus == BookingStatus.COMPLETED) &&
        !booking.inspectionDone
    if (requiresInspection) {
      inspectionRequest = InspectionRequest(booking = booking, transitionTarget = targetStatus)
    } else {
      viewModel.updateBookingStatus(booking, targetStatus)
    }
  }

  val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
  val customDate by viewModel.customFilterDate.collectAsStateWithLifecycle()
  val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()

  if (state.isKioskMode) {
    BackHandler { showPinUnlockDialog = true }

    Scaffold(
      containerColor = DaylightCanvas,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        Column {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
              containerColor = PureCardSurface,
              titleContentColor = DeepNavyInk,
            ),
            title = {
              Column {
                Text(
                  text = state.shop?.name ?: "WashBay",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Customer Kiosk Mode",
                  style = MaterialTheme.typography.labelSmall,
                  color = AmberWarning,
                )
              }
            },
            actions = {
              TextButton(
                onClick = { showPinUnlockDialog = true },
                modifier = Modifier.testTag("exit_kiosk_mode_button"),
              ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Manager PIN", color = AmberWarning)
              }
            },
          )
          Surface(color = AmberSurface, modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Self-Service Kiosk Active",
                style = MaterialTheme.typography.labelMedium,
                color = AmberWarning,
              )
              Text(
                text = "PIN to exit",
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning,
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
      ) {
        when {
          state.isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = CobaltPrimary)
            }
          }
          state.errorMessage != null -> {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
              DaylightCard {
                Text("Sync Error", style = MaterialTheme.typography.titleLarge, color = CrimsonAlert)
                Spacer(modifier = Modifier.height(6.dp))
                Text(state.errorMessage, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
          else -> {
            CustomerPortalScreen(
              state = state,
              isBusy = isBusy,
              onSubmitBookingRequest = { cName, cPhone, car, plate, srv, addOns, date, time, notes, onDone ->
                viewModel.submitOnlineBookingRequest(
                  customerName = cName,
                  customerPhone = cPhone,
                  carDetails = car,
                  carPlate = plate,
                  service = srv,
                  selectedAddOns = addOns,
                  scheduledDate = date,
                  startTimeMinutes = time,
                  notes = notes,
                  onSubmitted = onDone,
                )
              },
              onCancelPendingBooking = { bookingId -> viewModel.cancelOwnPendingBooking(bookingId) },
              onSwitchShop = onLockToCustomerFront,
            )
          }
        }
      }
    }

    if (showPinUnlockDialog) {
      ManagerPinUnlockDialog(
        modeLabel = "Customer Kiosk Mode",
        onDismiss = { showPinUnlockDialog = false },
        onVerifyPin = { pin -> viewModel.exitLockedModeWithPin(pin) },
      )
    }
    return
  }

  // Ensure staff mode stays on allowed tabs
  val visibleTabs = remember(isManager) {
    if (isManager) MainDestination.entries
    else listOf(MainDestination.DASHBOARD, MainDestination.BOOKINGS, MainDestination.STAFF_PAY)
  }
  LaunchedEffect(visibleTabs) {
    if (activeTab !in visibleTabs) {
      activeTab = MainDestination.DASHBOARD
      shopSubScreen = ShopSubScreen.HUB
    }
  }

  // Hardware/gesture back handling for nested Shop sub-screens and non-home tabs
  BackHandler(enabled = (activeTab == MainDestination.SHOP && shopSubScreen != ShopSubScreen.HUB) || activeTab != MainDestination.DASHBOARD) {
    if (activeTab == MainDestination.SHOP && shopSubScreen != ShopSubScreen.HUB) {
      shopSubScreen = ShopSubScreen.HUB
    } else {
      activeTab = MainDestination.DASHBOARD
    }
  }

  val topTitle = when {
    activeTab == MainDestination.SHOP && shopSubScreen != ShopSubScreen.HUB -> shopSubScreen.title
    activeTab == MainDestination.DASHBOARD -> state.shop?.name ?: "WashBay"
    !isManager && activeTab == MainDestination.BOOKINGS -> "My Assigned Jobs"
    !isManager && activeTab == MainDestination.STAFF_PAY -> "My Earnings"
    else -> activeTab.label
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize().background(DaylightCanvas)) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = DaylightCanvas,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        Column {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
              containerColor = PureCardSurface,
              titleContentColor = DeepNavyInk,
            ),
            navigationIcon = {
              if (activeTab == MainDestination.SHOP && shopSubScreen != ShopSubScreen.HUB) {
                IconButton(
                  onClick = { shopSubScreen = ShopSubScreen.HUB },
                  modifier = Modifier.testTag("back_to_shop_hub"),
                ) {
                  Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
              }
            },
            title = {
              Column {
                Text(
                  text = topTitle,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                if (state.isInBayStaffMode) {
                  Text(
                    text = "Bay Mode · ${state.activeBayStaff?.name ?: "Staff"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning,
                  )
                } else if (!isManager) {
                  Text(
                    text = "Staff View · ${state.shop?.name ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltPrimary,
                  )
                }
              }
            },
            actions = {
              if (state.isInBayStaffMode) {
                TextButton(
                  onClick = { showPinUnlockDialog = true },
                  modifier = Modifier.testTag("exit_bay_mode_button"),
                ) {
                  Icon(Icons.Default.LockOpen, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Manager PIN", color = AmberWarning)
                }
              }
              TextButton(
                onClick = onLockToCustomerFront,
                modifier = Modifier.testTag("lock_to_customer_front_button"),
              ) {
                Icon(Icons.Default.Lock, contentDescription = "Return to Customer View", tint = SlateSecondaryInk, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Customer View", color = SlateSecondaryInk)
              }
            },
          )

          if (state.isInBayStaffMode) {
            Surface(color = AmberSurface, modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.Badge, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Shared Device locked to ${state.activeBayStaff?.name ?: "Staff"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberWarning,
                  )
                }
                Text(
                  text = "PIN for Manager",
                  style = MaterialTheme.typography.labelSmall,
                  color = AmberWarning,
                )
              }
            }
          }
        }
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = PureCardSurface) {
            visibleTabs.forEach { tab ->
              val label = when {
                !isManager && tab == MainDestination.DASHBOARD -> "My Day"
                !isManager && tab == MainDestination.BOOKINGS -> "My Jobs"
                !isManager && tab == MainDestination.STAFF_PAY -> "My Pay"
                else -> tab.label
              }
              NavigationBarItem(
                selected = activeTab == tab,
                onClick = {
                  activeTab = tab
                  if (tab != MainDestination.SHOP) shopSubScreen = ShopSubScreen.HUB
                },
                icon = { Icon(tab.icon, contentDescription = label) },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
      floatingActionButton = {
        if (isManager && (activeTab == MainDestination.DASHBOARD || activeTab == MainDestination.BOOKINGS)) {
          FloatingActionButton(
            onClick = { showNewBookingDialog = true },
            containerColor = CobaltPrimary,
            contentColor = PureCardSurface,
            modifier = Modifier.testTag("fab_new_booking"),
          ) {
            Icon(Icons.Default.Add, contentDescription = "New booking")
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            containerColor = PureCardSurface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            visibleTabs.forEach { tab ->
              val label = when {
                !isManager && tab == MainDestination.DASHBOARD -> "My Day"
                !isManager && tab == MainDestination.BOOKINGS -> "My Jobs"
                !isManager && tab == MainDestination.STAFF_PAY -> "My Pay"
                else -> tab.label
              }
              NavigationRailItem(
                selected = activeTab == tab,
                onClick = {
                  activeTab = tab
                  if (tab != MainDestination.SHOP) shopSubScreen = ShopSubScreen.HUB
                },
                icon = { Icon(tab.icon, contentDescription = label) },
                label = { Text(label) },
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
              )
            }
          }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
          when {
            state.isLoading -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CobaltPrimary)
              }
            }

            state.errorMessage != null -> {
              Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                DaylightCard {
                  Text("Sync Error", style = MaterialTheme.typography.titleLarge, color = CrimsonAlert)
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(state.errorMessage, style = MaterialTheme.typography.bodyMedium)
                }
              }
            }

            else -> {
              when (activeTab) {
                MainDestination.DASHBOARD -> DashboardScreen(
                  state = state,
                  onNewBooking = { showNewBookingDialog = true },
                  onViewAllBookings = {
                    viewModel.setDateFilter(DateFilter.TODAY)
                    viewModel.setStatusFilter(null)
                    activeTab = MainDestination.BOOKINGS
                  },
                  onViewUpcoming7Days = {
                    viewModel.setDateFilter(DateFilter.NEXT_7_DAYS)
                    viewModel.setStatusFilter(null)
                    activeTab = MainDestination.BOOKINGS
                  },
                  onReviewPendingRequests = {
                    viewModel.setDateFilter(DateFilter.ALL)
                    viewModel.setStatusFilter(BookingStatus.PENDING_APPROVAL)
                    activeTab = MainDestination.BOOKINGS
                  },
                  onApprovePendingBooking = { b -> viewModel.approvePendingBooking(b) },
                  onDeclinePendingBooking = { b -> viewModel.declinePendingBooking(b) },
                  onOpenInventory = {
                    activeTab = MainDestination.SHOP
                    shopSubScreen = ShopSubScreen.INVENTORY
                  },
                  onOpenStaffPay = { activeTab = MainDestination.STAFF_PAY },
                  onOpenFinance = {
                    activeTab = MainDestination.SHOP
                    shopSubScreen = ShopSubScreen.FINANCE
                  },
                  onQuickStatusChange = { b, st -> requestStatusTransition(b, st) },
                  onInspectBooking = { b -> inspectionRequest = InspectionRequest(b, null) },
                  onOpenBookingDetail = { b ->
                    if (isManager) editingBooking = b else activeTab = MainDestination.BOOKINGS
                  },
                )

                MainDestination.BOOKINGS -> BookingsScreen(
                  state = state,
                  dateFilter = dateFilter,
                  customDate = customDate,
                  statusFilter = statusFilter,
                  onDateFilterChange = { viewModel.setDateFilter(it) },
                  onCustomDateChange = { viewModel.setCustomFilterDate(it) },
                  onStatusFilterChange = { viewModel.setStatusFilter(it) },
                  onNewBooking = { showNewBookingDialog = true },
                  onEditBooking = { editingBooking = it },
                  onStatusChange = { b, st -> requestStatusTransition(b, st) },
                  onApprovePending = { b -> viewModel.approvePendingBooking(b) },
                  onDeclinePending = { b -> viewModel.declinePendingBooking(b) },
                  onAssignStaff = { b, staff -> viewModel.assignStaff(b, staff) },
                  onUpdatePayment = { b, ps, pm -> viewModel.updatePayment(b, ps, pm) },
                  onInspectBooking = { b -> inspectionRequest = InspectionRequest(b, null) },
                )

                MainDestination.CUSTOMERS -> CustomersScreen(
                  state = state,
                  onSaveCustomer = { id, n, p, notes, vehicles, lc, lt, tw ->
                    viewModel.saveCustomer(id, n, p, notes, vehicles, lc, lt, tw)
                  },
                  onRepeatBooking = { draft -> repeatBookingDraft = draft },
                )

                MainDestination.STAFF_PAY -> StaffAndPayScreen(
                  state = state,
                  onSaveStaff = { ex, n, p, r, act, email, cType, cVal ->
                    viewModel.saveStaffMember(ex, n, p, r, act, email, cType, cVal)
                  },
                  onMarkAllSharesPaid = { name, list -> viewModel.markStaffSharesPaid(name, list) },
                  onToggleSingleSharePaid = { booking, paid -> viewModel.toggleSingleSharePaid(booking, paid) },
                  onSwitchBayMode = { staffId ->
                    viewModel.enterBayStaffMode(staffId)
                    activeTab = MainDestination.DASHBOARD
                  },
                )

                MainDestination.SHOP -> when (shopSubScreen) {
                  ShopSubScreen.HUB -> ShopHubScreen(
                    state = state,
                    onOpenFinance = { shopSubScreen = ShopSubScreen.FINANCE },
                    onOpenInventory = { shopSubScreen = ShopSubScreen.INVENTORY },
                    onOpenServices = { shopSubScreen = ShopSubScreen.SERVICES },
                    onOpenSchedule = { shopSubScreen = ShopSubScreen.SCHEDULE },
                    onEnterBayStaffMode = { staffId ->
                      viewModel.enterBayStaffMode(staffId)
                      activeTab = MainDestination.DASHBOARD
                    },
                    onEnterKioskMode = { viewModel.enterKioskMode() },
                    onSwitchToCustomerFront = onLockToCustomerFront,
                    onUpdateShopSettings = { n, p, addr, city, lat, lng, listed ->
                      viewModel.updateShopSettings(n, p, addr, city, lat, lng, listed)
                    },
                    onSignOut = onSignOut,
                  )

                  ShopSubScreen.FINANCE -> FinanceScreen(
                    state = state,
                    onSaveExpense = { id, cat, desc, amt, date ->
                      viewModel.saveExpense(id, cat, desc, amt, date)
                    },
                    onDeleteExpense = { id -> viewModel.deleteExpense(id) },
                  )

                  ShopSubScreen.INVENTORY -> InventoryScreen(
                    state = state,
                    onCreateItem = { n, u, q, m -> viewModel.createInventoryItem(n, u, q, m) },
                    onUpdateMeta = { id, n, u, m -> viewModel.updateInventoryMeta(id, n, u, m) },
                    onAdjustStock = { item, type, amt, note -> viewModel.adjustStock(item, type, amt, note) },
                    onDeleteItem = { id -> viewModel.deleteInventoryItem(id) },
                  )

                  ShopSubScreen.SERVICES -> ServicesScreen(
                    state = state,
                    onSaveService = { id, n, cat, p, d, act, usage ->
                      viewModel.saveService(id, n, cat, p, d, act, usage)
                    },
                    onDeleteService = { id -> viewModel.deleteService(id) },
                    onRestoreDefaultMenu = { viewModel.restoreDefaultWashMenu() },
                  )

                  ShopSubScreen.SCHEDULE -> ScheduleScreen(
                    state = state,
                    onSaveConfig = { days, openM, closeM, interval, bays ->
                      viewModel.saveScheduleConfig(days, openM, closeM, interval, bays)
                    },
                    onAddBlockedSlot = { d, s, e, all, r -> viewModel.addBlockedSlot(d, s, e, all, r) },
                    onDeleteBlockedSlot = { id -> viewModel.deleteBlockedSlot(id) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showNewBookingDialog) {
    BookingFormDialog(
      state = state,
      existing = null,
      onDismiss = { showNewBookingDialog = false },
      onSave = { custId, cName, cPhone, car, plate, srv, addOns, date, time, staff, notes, redeemLoyalty ->
        viewModel.saveBooking(null, custId, cName, cPhone, car, plate, srv, addOns, date, time, staff, notes, redeemLoyalty)
      },
    )
  }

  repeatBookingDraft?.let { draft ->
    BookingFormDialog(
      state = state,
      existing = null,
      repeatDraft = draft,
      onDismiss = { repeatBookingDraft = null },
      onSave = { custId, cName, cPhone, car, plate, srv, addOns, date, time, staff, notes, redeemLoyalty ->
        viewModel.saveBooking(null, custId, cName, cPhone, car, plate, srv, addOns, date, time, staff, notes, redeemLoyalty)
      },
    )
  }

  editingBooking?.let { target ->
    BookingFormDialog(
      state = state,
      existing = target,
      onDismiss = { editingBooking = null },
      onSave = { custId, cName, cPhone, car, plate, srv, addOns, date, time, staff, notes, redeemLoyalty ->
        viewModel.saveBooking(target, custId, cName, cPhone, car, plate, srv, addOns, date, time, staff, notes, redeemLoyalty)
      },
    )
  }

  inspectionRequest?.let { req ->
    PreWashInspectionDialog(
      booking = req.booking,
      transitionTarget = req.transitionTarget,
      onDismiss = { inspectionRequest = null },
      onSave = { flags, zones, notes, sig, signedBy ->
        viewModel.savePreWashInspectionAndMaybeTransition(
          booking = req.booking,
          flags = flags,
          zones = zones,
          notes = notes,
          signatureEncoded = sig,
          signedBy = signedBy,
          transitionToStatusAfterSave = req.transitionTarget,
        )
      },
    )
  }

  if (showPinUnlockDialog) {
    ManagerPinUnlockDialog(
      modeLabel = if (state.isKioskMode) "Customer Kiosk Mode" else "Bay Mode",
      onDismiss = { showPinUnlockDialog = false },
      onVerifyPin = { pin -> viewModel.exitLockedModeWithPin(pin) },
    )
  }
}
