package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlockedSlot
import com.example.data.Booking
import com.example.data.BookingSource
import com.example.data.BookingStatus
import com.example.data.CarwashRepository
import com.example.data.CommissionType
import com.example.data.Customer
import com.example.data.CustomerVehicle
import com.example.data.DuoAppMode
import com.example.data.ExpenseCategory
import com.example.data.FinancialReportMetrics
import com.example.data.InventoryChangeType
import com.example.data.InventoryItem
import com.example.data.InventoryLog
import com.example.data.PRESET_MANAGER_PIN
import com.example.data.PRESET_STAFF_PIN
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PublicShopListing
import com.example.data.ScheduleConfig
import com.example.data.ServiceAddOn
import com.example.data.ServiceSupplyUsage
import com.example.data.Shop
import com.example.data.ShopExpense
import com.example.data.SlotLock
import com.example.data.StaffInvite
import com.example.data.StaffProfile
import com.example.data.UserLink
import com.example.data.UserRole
import com.example.data.WashService
import com.example.data.calculateStaffShare
import com.example.data.computeFinancialReportMetrics
import com.example.data.dayOfWeekOneToSeven
import com.example.data.formatMinutesAsTime
import com.example.data.friendlyFirestoreErrorMessage
import com.example.data.isDateInCurrentWeek
import com.example.data.isDateWithinNext7Days
import com.example.data.todayIsoDate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SessionState {
  data object Loading : SessionState
  data class NeedsSetup(val pendingInvite: StaffInvite?) : SessionState
  data class Ready(val userLink: UserLink) : SessionState
  data class Error(val message: String) : SessionState
}

enum class DateFilter(val label: String) {
  TODAY("Today"),
  NEXT_7_DAYS("Next 7 Days"),
  ALL("All Dates"),
  CUSTOM("Pick Date"),
}

data class StaffShareSummary(
  val staff: StaffProfile,
  val carsWashedToday: Int,
  val todayShareZar: Double,
  val todayUnpaidShareZar: Double,
  val weeklyShareZar: Double,
  val weeklyUnpaidShareZar: Double,
  val allTimeShareZar: Double,
  val allTimeUnpaidShareZar: Double,
  val totalCarsWashedAllTime: Int,
  val totalJobValueAllTimeZar: Double,
  val unpaidBookings: List<Booking>,
)

data class AvailableTimeSlot(
  val startMinutes: Long,
  val isAvailable: Boolean,
  val blockedReason: String? = null,
)

data class ShopDashboardState(
  val shop: Shop? = null,
  val publicListing: PublicShopListing? = null,
  val duoMode: DuoAppMode = DuoAppMode.CUSTOMER_FRONT,
  val userLink: UserLink? = null,
  val activeBayStaffId: String? = null,
  val isKioskMode: Boolean = false,
  val bookings: List<Booking> = emptyList(),
  val services: List<WashService> = emptyList(),
  val staffList: List<StaffProfile> = emptyList(),
  val customers: List<Customer> = emptyList(),
  val inventory: List<InventoryItem> = emptyList(),
  val inventoryLogs: List<InventoryLog> = emptyList(),
  val expenses: List<ShopExpense> = emptyList(),
  val scheduleConfig: ScheduleConfig = ScheduleConfig(),
  val blockedSlots: List<BlockedSlot> = emptyList(),
  val slotLocks: List<SlotLock> = emptyList(),
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
) {
  val isRealManager: Boolean
    get() = userLink?.roleEnum() == UserRole.MANAGER

  val isCustomerAccount: Boolean
    get() = userLink?.roleEnum() == UserRole.CUSTOMER

  val isCustomerExperience: Boolean
    get() = isCustomerAccount || (isRealManager && isKioskMode) || duoMode == DuoAppMode.CUSTOMER_FRONT

  val isInBayStaffMode: Boolean
    get() = isRealManager && !isKioskMode && !activeBayStaffId.isNullOrBlank()

  val effectiveRole: UserRole
    get() = when {
      isCustomerAccount -> UserRole.CUSTOMER
      userLink?.roleEnum() == UserRole.STAFF -> UserRole.STAFF
      isKioskMode -> UserRole.CUSTOMER
      isInBayStaffMode -> UserRole.STAFF
      else -> UserRole.MANAGER
    }

  val effectiveStaffId: String?
    get() = when {
      userLink?.roleEnum() == UserRole.STAFF -> userLink.staffId.ifBlank { null }
      isInBayStaffMode -> activeBayStaffId
      else -> null
    }

  val activeBayStaff: StaffProfile?
    get() = staffList.firstOrNull { it.id == activeBayStaffId }

  val visibleBookings: List<Booking>
    get() = if (isInBayStaffMode) {
      bookings.filter { it.assignedStaffId == activeBayStaffId }
    } else {
      bookings
    }

  val pendingApprovalBookings: List<Booking>
    get() = bookings.filter { it.statusEnum() == BookingStatus.PENDING_APPROVAL }

  val todayDate: String
    get() = todayIsoDate()

  val todaysBookings: List<Booking>
    get() = visibleBookings.filter {
      it.scheduledDate == todayDate && it.statusEnum() != BookingStatus.PENDING_APPROVAL
    }

  val upcoming7DaysBookings: List<Booking>
    get() = visibleBookings.filter {
      isDateWithinNext7Days(it.scheduledDate, todayDate) && it.statusEnum() != BookingStatus.PENDING_APPROVAL
    }

  val washesTodayCount: Int
    get() = todaysBookings.count {
      val st = it.statusEnum()
      st != BookingStatus.CANCELLED && st != BookingStatus.NO_SHOW && st != BookingStatus.PENDING_APPROVAL
    }

  val completedWashesTodayCount: Int
    get() = todaysBookings.count { it.statusEnum() == BookingStatus.COMPLETED }

  val estimatedRevenueTodayZar: Double
    get() = todaysBookings
      .filter {
        val st = it.statusEnum()
        st != BookingStatus.CANCELLED && st != BookingStatus.NO_SHOW && st != BookingStatus.PENDING_APPROVAL
      }
      .sumOf { it.servicePriceZar }

  val collectedRevenueTodayZar: Double
    get() = todaysBookings
      .filter { it.paymentStatusEnum() == PaymentStatus.PAID }
      .sumOf { it.servicePriceZar }

  val todaysExpenses: List<ShopExpense>
    get() = expenses.filter { it.expenseDate == todayDate }

  val weeklyExpenses: List<ShopExpense>
    get() = expenses.filter { isDateInCurrentWeek(it.expenseDate, todayDate) }

  val weeklyBookings: List<Booking>
    get() = bookings.filter { isDateInCurrentWeek(it.scheduledDate, todayDate) }

  val todayFinancialMetrics: FinancialReportMetrics
    get() = computeFinancialReportMetrics(
      periodLabel = "Today ($todayDate)",
      bookings = bookings.filter { it.scheduledDate == todayDate },
      expenses = todaysExpenses,
      shareLookup = { effectiveShare(it) },
    )

  val weeklyFinancialMetrics: FinancialReportMetrics
    get() = computeFinancialReportMetrics(
      periodLabel = "Last 7 Days",
      bookings = weeklyBookings,
      expenses = weeklyExpenses,
      shareLookup = { effectiveShare(it) },
    )

  val lowStockItems: List<InventoryItem>
    get() = inventory.filter { it.isLowStock }

  val staffShareSummaries: List<StaffShareSummary>
    get() {
      return staffList.map { staff ->
        val staffBookings = bookings.filter { it.assignedStaffId == staff.id }
        val completedBookings = staffBookings.filter { it.statusEnum() == BookingStatus.COMPLETED }
        val todayCompleted = completedBookings.filter { it.scheduledDate == todayDate }
        val weeklyCompleted = completedBookings.filter { isDateInCurrentWeek(it.scheduledDate, todayDate) }
        val unpaidList = completedBookings.filter { !it.staffSharePaid && effectiveShare(it, staff) > 0.0 }
        StaffShareSummary(
          staff = staff,
          carsWashedToday = todayCompleted.size,
          todayShareZar = todayCompleted.sumOf { effectiveShare(it, staff) },
          todayUnpaidShareZar = todayCompleted.filter { !it.staffSharePaid }.sumOf { effectiveShare(it, staff) },
          weeklyShareZar = weeklyCompleted.sumOf { effectiveShare(it, staff) },
          weeklyUnpaidShareZar = weeklyCompleted.filter { !it.staffSharePaid }.sumOf { effectiveShare(it, staff) },
          allTimeShareZar = completedBookings.sumOf { effectiveShare(it, staff) },
          allTimeUnpaidShareZar = unpaidList.sumOf { effectiveShare(it, staff) },
          totalCarsWashedAllTime = completedBookings.size,
          totalJobValueAllTimeZar = completedBookings.sumOf { it.servicePriceZar },
          unpaidBookings = unpaidList,
        )
      }
    }

  fun effectiveShare(booking: Booking, staff: StaffProfile? = null): Double {
    if (booking.statusEnum() != BookingStatus.COMPLETED) return 0.0
    if (booking.staffShareZar > 0.0) return booking.staffShareZar
    val target = staff ?: staffList.firstOrNull { it.id == booking.assignedStaffId }
    return calculateStaffShare(booking.servicePriceZar, target)
  }

  fun computeSlotsForDate(dateIso: String, ignoreBookingId: String? = null): List<AvailableTimeSlot> {
    val cfg = scheduleConfig
    val interval = cfg.slotIntervalMinutes.coerceAtLeast(15L)
    val dayBlocks = blockedSlots.filter { it.date == dateIso }
    val allDayBlock = dayBlocks.firstOrNull { it.allDay }
    val weekday = dayOfWeekOneToSeven(dateIso).toLong()
    val isClosedDay = cfg.openDays.isNotEmpty() && !cfg.openDays.contains(weekday)

    val useSlotLocks = isCustomerAccount
    val activeDayIntervals: List<Pair<Long, Long>> = if (useSlotLocks) {
      slotLocks
        .filter { it.active && it.date == dateIso && it.id != ignoreBookingId }
        .map { it.startTimeMinutes to (it.startTimeMinutes + it.durationMinutes) }
    } else {
      bookings
        .filter {
          val st = it.statusEnum()
          it.scheduledDate == dateIso &&
            it.id != ignoreBookingId &&
            (st == BookingStatus.BOOKED || st == BookingStatus.IN_PROGRESS)
        }
        .map { it.startTimeMinutes to (it.startTimeMinutes + it.durationMinutes) }
    }

    val result = mutableListOf<AvailableTimeSlot>()
    var t = cfg.openTimeMinutes
    while (t < cfg.closeTimeMinutes) {
      val matchingBlock = allDayBlock ?: dayBlocks.firstOrNull { t >= it.startTimeMinutes && t < it.endTimeMinutes }
      val bookedAtSlot = activeDayIntervals.count { (bStart, bEnd) ->
        t in bStart until bEnd
      }
      val isFull = bookedAtSlot >= cfg.maxConcurrentBays
      val reason = when {
        isClosedDay -> "Closed day"
        matchingBlock != null -> matchingBlock.reason
        isFull -> "Bays full"
        else -> null
      }
      result += AvailableTimeSlot(
        startMinutes = t,
        isAvailable = reason == null,
        blockedReason = reason,
      )
      t += interval
    }
    return result
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModel(
  private val repository: CarwashRepository,
  private val currentUserId: String,
  private val currentUserEmail: String,
) : ViewModel() {

  private val _pendingInvite = MutableStateFlow<StaffInvite?>(null)
  private val _inviteChecked = MutableStateFlow(false)
  private val _duoMode = MutableStateFlow(DuoAppMode.CUSTOMER_FRONT)
  val duoMode: StateFlow<DuoAppMode> = _duoMode.asStateFlow()
  private val _activeBayStaffId = MutableStateFlow<String?>(null)
  private val _isKioskMode = MutableStateFlow(false)
  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarEvents = _snackbarEvents.asSharedFlow()

  private val reconciledSupplyBookingIds = mutableSetOf<String>()
  private val autoSeededMenuShops = mutableSetOf<String>()
  private var lastReconciledSlotLockDigest: String = ""
  private var lastSyncedPublicListingDigest: String = ""

  // Booking filter states
  private val _dateFilter = MutableStateFlow(DateFilter.TODAY)
  val dateFilter: StateFlow<DateFilter> = _dateFilter.asStateFlow()

  private val _customFilterDate = MutableStateFlow(todayIsoDate())
  val customFilterDate: StateFlow<String> = _customFilterDate.asStateFlow()

  private val _statusFilter = MutableStateFlow<BookingStatus?>(null)
  val statusFilter: StateFlow<BookingStatus?> = _statusFilter.asStateFlow()

  init {
    refreshPendingInvite()
  }

  fun refreshPendingInvite() {
    viewModelScope.launch {
      val res = repository.checkPendingInvite()
      _pendingInvite.value = res.getOrNull()
      _inviteChecked.value = true
    }
  }

  private val userLinkFlow: Flow<Result<UserLink?>> =
    repository.observeUserLink(currentUserId)
      .map { Result.success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(Result.failure(firestoreError ?: error))
      }

  val sessionState: StateFlow<SessionState> =
    combine(userLinkFlow, _pendingInvite, _inviteChecked) { linkRes, invite, checked ->
      linkRes.fold(
        onSuccess = { link ->
          if (link != null) {
            SessionState.Ready(link)
          } else if (!checked) {
            SessionState.Loading
          } else {
            SessionState.NeedsSetup(invite)
          }
        },
        onFailure = { err ->
          SessionState.Error(friendlyFirestoreErrorMessage(err, "Unable to load your workspace."))
        },
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = SessionState.Loading,
    )

  val dashboardState: StateFlow<ShopDashboardState> =
    sessionState.flatMapLatest { session ->
      when (session) {
        is SessionState.Ready -> observeShopWorkspace(session.userLink)
        is SessionState.Loading -> flowOf(ShopDashboardState(isLoading = true))
        is SessionState.NeedsSetup -> flowOf(ShopDashboardState(isLoading = false))
        is SessionState.Error -> flowOf(ShopDashboardState(isLoading = false, errorMessage = session.message))
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = ShopDashboardState(isLoading = true),
    )

  private fun observeShopWorkspace(userLink: UserLink): Flow<ShopDashboardState> {
    val shopId = userLink.shopId
    return repository.observeShop(shopId).flatMapLatest { shop ->
      if (shop == null) {
        flowOf(ShopDashboardState(userLink = userLink, isLoading = true))
      } else if (userLink.roleEnum() == UserRole.MANAGER) {
        val ownerUid = shop.ownerUid
        val coreFlow = combine(
          repository.observeBookingsForManager(shopId, ownerUid),
          repository.observeServices(shopId, ownerUid),
          repository.observeStaffForManager(shopId, ownerUid),
          repository.observeCustomers(shopId, ownerUid),
        ) { bookings, services, staff, customers ->
          Quadruple(bookings, services, staff, customers)
        }
        val opsFlow = combine(
          repository.observeInventory(shopId, ownerUid),
          repository.observeInventoryLogs(shopId, ownerUid),
          repository.observeScheduleConfig(shopId),
          repository.observeBlockedSlots(shopId, ownerUid),
          repository.observeExpenses(shopId, ownerUid),
        ) { inventory, logs, schedule, blocks, expenses ->
          Quintuple(inventory, logs, schedule, blocks, expenses)
        }
        val modeAndLocksFlow = combine(
          _activeBayStaffId,
          _isKioskMode,
          _duoMode,
          repository.observeSlotLocks(shopId, ownerUid),
          repository.observeOwnPublicShop(shopId),
        ) { bayStaffId, kiosk, duo, locks, publicListing ->
          Quintuple(bayStaffId, kiosk, duo, locks, publicListing)
        }
        combine(coreFlow, opsFlow, modeAndLocksFlow) { core, ops, modeAndLocks ->
          ShopDashboardState(
            shop = shop,
            publicListing = modeAndLocks.fifth,
            duoMode = modeAndLocks.third,
            userLink = userLink,
            activeBayStaffId = modeAndLocks.first,
            isKioskMode = modeAndLocks.second,
            bookings = core.first,
            services = core.second,
            staffList = core.third,
            customers = core.fourth,
            inventory = ops.first,
            inventoryLogs = ops.second,
            scheduleConfig = ops.third,
            blockedSlots = ops.fourth,
            expenses = ops.fifth,
            slotLocks = modeAndLocks.fourth,
            isLoading = false,
          )
        }.onEach { state ->
          reconcileStaffCompletedSupplies(state)
          ensureDefaultWashMenuSeeded(state)
          reconcileSlotLocksIfNeeded(state)
          ensurePublicShopSyncedIfNeeded(state)
        }
      } else if (userLink.roleEnum() == UserRole.CUSTOMER) {
        val ownerUid = shop.ownerUid
        combine(
          repository.observeServices(shopId, ownerUid),
          repository.observeScheduleConfig(shopId),
          repository.observeBlockedSlots(shopId, ownerUid),
          repository.observeSlotLocks(shopId, ownerUid),
          repository.observeBookingsForCustomer(shopId, currentUserId),
        ) { services, schedule, blocks, locks, ownBookings ->
          ShopDashboardState(
            shop = shop,
            duoMode = DuoAppMode.CUSTOMER_FRONT,
            userLink = userLink,
            services = services.filter { it.active },
            scheduleConfig = schedule,
            blockedSlots = blocks,
            slotLocks = locks,
            bookings = ownBookings,
            isLoading = false,
          )
        }
      } else {
        // Staff phone mode: strictly scoped queries matching security rules (defaults to CUSTOMER_FRONT until PIN unlocked)
        val emailLower = currentUserEmail.trim().lowercase()
        combine(
          repository.observeBookingsForStaff(shopId, currentUserId, emailLower),
          repository.observeOwnStaffProfile(shopId, currentUserId),
          repository.observeScheduleConfig(shopId),
          _duoMode,
        ) { bookings, ownStaff, schedule, duo ->
          ShopDashboardState(
            shop = shop,
            duoMode = duo,
            userLink = userLink,
            bookings = bookings,
            staffList = ownStaff,
            scheduleConfig = schedule,
            isLoading = false,
          )
        }
      }
    }.catch { error ->
      val firestoreError =
        generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      emit(
        ShopDashboardState(
          userLink = userLink,
          isLoading = false,
          errorMessage = friendlyFirestoreErrorMessage(firestoreError ?: error, "Failed to sync shop data."),
        )
      )
    }
  }

  private fun ensurePublicShopSyncedIfNeeded(state: ShopDashboardState) {
    val shop = state.shop ?: return
    if (!state.isRealManager) return
    val activeServices = state.services.filter { it.active }
    val lowestPrice = activeServices.minOfOrNull { it.priceZar } ?: 30.0
    val cats = activeServices.mapNotNull { it.category.trim().ifBlank { null } }.distinct().sorted().joinToString(",")
    val hours = "${formatMinutesAsTime(state.scheduleConfig.openTimeMinutes)}-${formatMinutesAsTime(state.scheduleConfig.closeTimeMinutes)}"
    val digest = "${shop.id}:${shop.name}:$lowestPrice:$cats:$hours:${state.scheduleConfig.maxConcurrentBays}:${state.publicListing != null}"
    if (digest == lastSyncedPublicListingDigest) return
    lastSyncedPublicListingDigest = digest
    viewModelScope.launch {
      repository.syncPublicShopListing(shop, state.publicListing, state.services, state.scheduleConfig)
    }
  }

  private fun reconcileSlotLocksIfNeeded(state: ShopDashboardState) {
    val shop = state.shop ?: return
    if (!state.isRealManager) return
    val digest = state.bookings.joinToString("|") {
      val active = it.statusEnum() == BookingStatus.BOOKED || it.statusEnum() == BookingStatus.IN_PROGRESS
      "${it.id}:${it.scheduledDate}:${it.startTimeMinutes}:${it.durationMinutes}:$active"
    } + "::locks=" + state.slotLocks.size
    if (digest == lastReconciledSlotLockDigest) return
    lastReconciledSlotLockDigest = digest
    viewModelScope.launch {
      repository.reconcileSlotLocks(shop.id, shop.ownerUid, state.bookings, state.slotLocks)
    }
  }

  private fun ensureDefaultWashMenuSeeded(state: ShopDashboardState) {
    val shop = state.shop ?: return
    if (!state.isRealManager) return
    if (autoSeededMenuShops.contains(shop.id)) return
    autoSeededMenuShops.add(shop.id)
    if (state.services.none { it.id.startsWith("std_") }) {
      viewModelScope.launch {
        repository.seedDefaultWashMenuIfMissing(shop.id, shop.ownerUid, state.services)
          .onSuccess { count ->
            if (count > 0) {
              _snackbarEvents.tryEmit("Added $count standard wash menu items")
            }
          }
      }
    }
  }

  private fun reconcileStaffCompletedSupplies(state: ShopDashboardState) {
    val shop = state.shop ?: return
    if (!state.isRealManager) return
    val pending = state.bookings.filter { b ->
      b.scheduledDate == state.todayDate &&
        b.statusEnum() == BookingStatus.COMPLETED &&
        !b.inventoryDeducted &&
        !reconciledSupplyBookingIds.contains(b.id)
    }
    if (pending.isEmpty()) return
    pending.forEach { b ->
      val srv = state.services.firstOrNull { it.id == b.serviceId }
      if (srv != null && srv.supplyUsage.isNotEmpty()) {
        reconciledSupplyBookingIds.add(b.id)
        viewModelScope.launch {
          repository.reconcileCompletedSupplies(shop.id, shop.ownerUid, b, srv, state.inventory)
        }
      }
    }
  }

  // --- ACTIONS ---

  fun setDateFilter(filter: DateFilter) {
    _dateFilter.value = filter
  }

  fun setCustomFilterDate(dateIso: String) {
    _customFilterDate.value = dateIso
    _dateFilter.value = DateFilter.CUSTOM
  }

  fun setStatusFilter(status: BookingStatus?) {
    _statusFilter.value = status
  }

  fun createShop(shopName: String, managerPin: String) {
    runAction("Carwash workspace created") {
      repository.createShopWorkspace(shopName, managerPin)
    }
  }

  fun acceptInvite(invite: StaffInvite) {
    runAction("Joined ${invite.shopName} as Staff") {
      repository.acceptStaffInvite(invite)
    }
  }

  fun joinShopByCode(code: String) {
    runAction("Joined carwash workspace") {
      repository.joinShopWithCode(code)
    }
  }

  fun joinShopAsCustomer(code: String) {
    runAction("Connected to carwash booking portal") {
      repository.joinShopAsCustomer(code)
    }
  }

  fun leaveCustomerShop() {
    runAction("Exited carwash portal") {
      repository.leaveCustomerShop()
    }
  }

  fun enterBayStaffMode(staffId: String) {
    _isKioskMode.value = false
    _activeBayStaffId.value = staffId
    _duoMode.value = DuoAppMode.STAFF_BAY
    val staffName = dashboardState.value.staffList.firstOrNull { it.id == staffId }?.name ?: "Staff"
    _snackbarEvents.tryEmit("Bay Mode active for $staffName")
  }

  fun enterKioskMode() {
    _activeBayStaffId.value = null
    _duoMode.value = DuoAppMode.MANAGER_OPS
    _isKioskMode.value = true
    _snackbarEvents.tryEmit("Customer Kiosk Mode active — PIN locked")
  }

  fun unlockManagerOpsWithPin(enteredPin: String): Boolean {
    return if (enteredPin.trim() == PRESET_MANAGER_PIN) {
      _activeBayStaffId.value = null
      _isKioskMode.value = false
      _duoMode.value = DuoAppMode.MANAGER_OPS
      _snackbarEvents.tryEmit("Manager Operations unlocked")
      true
    } else {
      false
    }
  }

  fun verifyStaffRegistrationPin(enteredPin: String): Boolean =
    enteredPin.trim() == PRESET_STAFF_PIN

  fun registerEmployeeAndEnterBayMode(
    name: String,
    phone: String,
    roleTitle: String,
    linkedEmail: String,
    commissionType: CommissionType,
    commissionValue: Double,
    onRegistered: () -> Unit = {},
  ) {
    val shop = dashboardState.value.shop ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = try {
        repository.saveStaffMember(
          shopId = shop.id,
          shopName = shop.name,
          ownerUid = shop.ownerUid,
          existing = null,
          name = name,
          phone = phone,
          roleTitle = roleTitle,
          active = true,
          linkedEmail = linkedEmail,
          commissionType = commissionType,
          commissionValue = commissionValue,
        )
      } finally {
        _isBusy.value = false
      }
      res.onSuccess { newStaffId ->
        _isKioskMode.value = false
        _activeBayStaffId.value = newStaffId
        _duoMode.value = DuoAppMode.STAFF_BAY
        _snackbarEvents.emit("Registered ${name.trim()} · Employee Bay Mode active")
        onRegistered()
      }.onFailure { err ->
        _snackbarEvents.emit(friendlyFirestoreErrorMessage(err, "Unable to register employee."))
      }
    }
  }

  fun unlockStaffBayWithPin(enteredPin: String, staffId: String): Boolean {
    val clean = enteredPin.trim()
    return if (clean == PRESET_MANAGER_PIN || clean == PRESET_STAFF_PIN) {
      _isKioskMode.value = false
      _activeBayStaffId.value = staffId
      _duoMode.value = DuoAppMode.STAFF_BAY
      val staffName = dashboardState.value.staffList.firstOrNull { it.id == staffId }?.name ?: "Employee"
      _snackbarEvents.tryEmit("Employee Bay Mode unlocked for $staffName")
      true
    } else {
      false
    }
  }

  fun unlockSignedInStaffWithPin(enteredPin: String): Boolean {
    return if (enteredPin.trim() == PRESET_STAFF_PIN) {
      _duoMode.value = DuoAppMode.STAFF_BAY
      _snackbarEvents.tryEmit("Employee shift view unlocked")
      true
    } else {
      false
    }
  }

  fun lockToCustomerFront() {
    _isKioskMode.value = false
    _activeBayStaffId.value = null
    _duoMode.value = DuoAppMode.CUSTOMER_FRONT
    _snackbarEvents.tryEmit("Customer view active")
  }

  fun exitLockedModeWithPin(enteredPin: String): Boolean {
    return if (enteredPin.trim() == PRESET_MANAGER_PIN) {
      _activeBayStaffId.value = null
      _isKioskMode.value = false
      _duoMode.value = DuoAppMode.MANAGER_OPS
      _snackbarEvents.tryEmit("Returned to Manager Mode")
      true
    } else {
      false
    }
  }

  fun submitOnlineBookingRequest(
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: WashService,
    selectedAddOns: List<ServiceAddOn>,
    scheduledDate: String,
    startTimeMinutes: Long,
    notes: String,
    onSubmitted: () -> Unit = {},
  ) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val source = if (state.isKioskMode) BookingSource.KIOSK else BookingSource.ONLINE
    viewModelScope.launch {
      _isBusy.value = true
      val res = try {
        repository.submitOnlineBookingRequest(
          shopId = shop.id,
          ownerUid = shop.ownerUid,
          source = source,
          customerName = customerName,
          customerPhone = customerPhone,
          carDetails = carDetails,
          carPlate = carPlate,
          service = service,
          selectedAddOns = selectedAddOns,
          scheduledDate = scheduledDate,
          startTimeMinutes = startTimeMinutes,
          notes = notes,
        )
      } finally {
        _isBusy.value = false
      }
      res.onSuccess {
        _snackbarEvents.emit("Booking request submitted for manager approval")
        onSubmitted()
      }.onFailure { err ->
        _snackbarEvents.emit(friendlyFirestoreErrorMessage(err, "Unable to submit booking request."))
      }
    }
  }

  fun cancelOwnPendingBooking(bookingId: String) {
    val shop = dashboardState.value.shop ?: return
    runAction("Booking request cancelled") {
      repository.cancelOwnPendingBooking(shop.id, bookingId)
    }
  }

  fun approvePendingBooking(booking: Booking, assignedStaff: StaffProfile? = null) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val fallbackStaff = assignedStaff ?: state.staffList.firstOrNull { it.id == booking.assignedStaffId }
    runAction("Booking approved & bay slot reserved") {
      repository.approvePendingBooking(shop.id, shop.ownerUid, booking, fallbackStaff)
    }
  }

  fun declinePendingBooking(booking: Booking) {
    updateBookingStatus(booking, BookingStatus.CANCELLED)
  }

  fun updateShopSettings(
    newName: String,
    newPin: String,
    address: String,
    city: String,
    latitude: Double,
    longitude: Double,
    listed: Boolean,
  ) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    runAction("Shop settings & map listing saved") {
      repository.updateShopSettings(
        shop = shop,
        newName = newName,
        newPin = newPin,
        address = address,
        city = city,
        latitude = latitude,
        longitude = longitude,
        listed = listed,
        services = state.services,
        scheduleConfig = state.scheduleConfig,
      )
    }
  }

  fun saveScheduleConfig(
    openDays: List<Long>,
    openTimeMinutes: Long,
    closeTimeMinutes: Long,
    slotIntervalMinutes: Long,
    maxConcurrentBays: Long,
  ) {
    val shop = dashboardState.value.shop ?: return
    runAction("Working hours saved") {
      repository.saveScheduleConfig(
        shop.id,
        shop.ownerUid,
        openDays,
        openTimeMinutes,
        closeTimeMinutes,
        slotIntervalMinutes,
        maxConcurrentBays,
      )
    }
  }

  fun addBlockedSlot(
    date: String,
    startTimeMinutes: Long,
    endTimeMinutes: Long,
    allDay: Boolean,
    reason: String,
  ) {
    val shop = dashboardState.value.shop ?: return
    runAction("Time block added") {
      repository.addBlockedSlot(shop.id, shop.ownerUid, date, startTimeMinutes, endTimeMinutes, allDay, reason)
    }
  }

  fun deleteBlockedSlot(blockId: String) {
    val shop = dashboardState.value.shop ?: return
    runAction("Time block removed") {
      repository.deleteBlockedSlot(shop.id, blockId)
    }
  }

  fun restoreDefaultWashMenu() {
    val state = dashboardState.value
    val shop = state.shop ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = try {
        repository.seedDefaultWashMenuIfMissing(shop.id, shop.ownerUid, state.services)
      } finally {
        _isBusy.value = false
      }
      res.onSuccess { count ->
        if (count > 0) _snackbarEvents.emit("Added $count standard wash menu items")
        else _snackbarEvents.emit("All 12 standard wash items are already on your menu")
      }.onFailure { err ->
        _snackbarEvents.emit(friendlyFirestoreErrorMessage(err, "Unable to restore default menu."))
      }
    }
  }

  fun saveService(
    serviceId: String?,
    name: String,
    category: String,
    priceZar: Double,
    durationMinutes: Long,
    active: Boolean,
    supplyUsage: List<ServiceSupplyUsage> = emptyList(),
  ) {
    val shop = dashboardState.value.shop ?: return
    runAction(if (serviceId == null) "Service added" else "Service updated") {
      repository.saveService(shop.id, shop.ownerUid, serviceId, name, category, priceZar, durationMinutes, active, supplyUsage)
    }
  }

  fun deleteService(serviceId: String) {
    val shop = dashboardState.value.shop ?: return
    runAction("Service deleted") {
      repository.deleteService(shop.id, serviceId)
    }
  }

  fun saveCustomer(
    customerId: String?,
    name: String,
    phone: String,
    notes: String,
    vehicles: List<CustomerVehicle> = emptyList(),
    loyaltyCount: Long = 0L,
    loyaltyTarget: Long = 10L,
    totalWashes: Long = 0L,
  ) {
    val shop = dashboardState.value.shop ?: return
    runAction(if (customerId == null) "Customer added" else "Customer updated") {
      repository.saveCustomer(
        shopId = shop.id,
        ownerUid = shop.ownerUid,
        customerId = customerId,
        name = name,
        phone = phone,
        notes = notes,
        vehicles = vehicles,
        loyaltyCount = loyaltyCount,
        loyaltyTarget = loyaltyTarget,
        totalWashes = totalWashes,
      ).map { }
    }
  }

  fun saveStaffMember(
    existing: StaffProfile?,
    name: String,
    phone: String,
    roleTitle: String,
    active: Boolean,
    linkedEmail: String,
    commissionType: CommissionType,
    commissionValue: Double,
  ) {
    val shop = dashboardState.value.shop ?: return
    runAction(if (existing == null) "Staff member added" else "Staff profile updated") {
      repository.saveStaffMember(
        shopId = shop.id,
        shopName = shop.name,
        ownerUid = shop.ownerUid,
        existing = existing,
        name = name,
        phone = phone,
        roleTitle = roleTitle,
        active = active,
        linkedEmail = linkedEmail,
        commissionType = commissionType,
        commissionValue = commissionValue,
      )
    }
  }

  fun saveBooking(
    existing: Booking?,
    customerId: String,
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: WashService,
    selectedAddOns: List<ServiceAddOn>,
    scheduledDate: String,
    startTimeMinutes: Long,
    assignedStaff: StaffProfile?,
    notes: String,
    redeemLoyalty: Boolean = false,
  ) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val existingCustomer = state.customers.firstOrNull { it.id == customerId }
    runAction(if (existing == null) "Booking created" else "Booking updated") {
      repository.saveBooking(
        shopId = shop.id,
        ownerUid = shop.ownerUid,
        existing = existing,
        customerId = customerId,
        existingCustomer = existingCustomer,
        customerName = customerName,
        customerPhone = customerPhone,
        carDetails = carDetails,
        carPlate = carPlate,
        service = service,
        selectedAddOns = selectedAddOns,
        scheduledDate = scheduledDate,
        startTimeMinutes = startTimeMinutes,
        assignedStaff = assignedStaff,
        notes = notes,
        redeemLoyalty = redeemLoyalty,
      )
    }
  }

  fun savePreWashInspectionAndMaybeTransition(
    booking: Booking,
    flags: List<String>,
    zones: List<String>,
    notes: String,
    signatureEncoded: String,
    signedBy: String,
    transitionToStatusAfterSave: BookingStatus? = null,
  ) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val inspectorName = if (state.isInBayStaffMode) state.activeBayStaff?.name else null
    viewModelScope.launch {
      _isBusy.value = true
      val inspRes = try {
        repository.savePreWashInspection(
          shopId = shop.id,
          bookingId = booking.id,
          flags = flags,
          zones = zones,
          notes = notes,
          signatureEncoded = signatureEncoded,
          signedBy = signedBy,
          inspectorNameOverride = inspectorName,
        )
      } finally {
        _isBusy.value = false
      }
      inspRes.onFailure { err ->
        _snackbarEvents.emit(friendlyFirestoreErrorMessage(err, "Unable to save pre-wash inspection."))
        return@launch
      }
      if (transitionToStatusAfterSave != null) {
        val inspectedBooking = booking.copy(
          inspectionDone = true,
          inspectionFlags = flags,
          inspectionZones = zones,
          inspectionNotes = notes,
          inspectionSignature = signatureEncoded,
          inspectionSignedBy = signedBy,
        )
        updateBookingStatus(inspectedBooking, transitionToStatusAfterSave)
      } else {
        _snackbarEvents.emit("Pre-wash inspection & signature saved")
      }
    }
  }

  fun updateBookingStatus(booking: Booking, newStatus: BookingStatus) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    if (state.effectiveRole == UserRole.MANAGER || state.isInBayStaffMode) {
      val staff = state.staffList.firstOrNull { it.id == booking.assignedStaffId }
      val service = state.services.firstOrNull { it.id == booking.serviceId }
      val customer = state.customers.firstOrNull { it.id == booking.customerId }
      val hasAutoDeduction = newStatus == BookingStatus.COMPLETED && !booking.inventoryDeducted && service?.supplyUsage?.isNotEmpty() == true
      val message = if (hasAutoDeduction) {
        "Marked ${newStatus.label} · supplies deducted"
      } else {
        "Marked ${newStatus.label}"
      }
      runAction(message) {
        repository.updateBookingStatusAsManager(
          shopId = shop.id,
          ownerUid = shop.ownerUid,
          booking = booking,
          newStatus = newStatus,
          assignedStaff = staff,
          service = service,
          inventoryItems = state.inventory,
          customer = customer,
        )
      }
    } else {
      runAction("Marked ${newStatus.label}") {
        repository.updateBookingStatusAsStaff(shop.id, booking, newStatus)
      }
    }
  }

  fun assignStaff(booking: Booking, staff: StaffProfile?) {
    val shop = dashboardState.value.shop ?: return
    runAction(if (staff == null) "Staff unassigned" else "Assigned to ${staff.name}") {
      repository.assignStaffToBooking(shop.id, booking, staff)
    }
  }

  fun updatePayment(booking: Booking, paymentStatus: PaymentStatus, paymentMethod: PaymentMethod) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val staff = state.staffList.firstOrNull { it.id == booking.assignedStaffId }
    runAction(
      if (paymentStatus == PaymentStatus.PAID) "Marked Paid (${paymentMethod.label})"
      else "Marked Unpaid"
    ) {
      repository.updateBookingPayment(shop.id, booking, paymentStatus, paymentMethod, staff)
    }
  }

  fun markStaffSharesPaid(staffName: String, bookings: List<Booking>) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val pairs = bookings.map { b -> b to state.effectiveShare(b) }
    runAction("Marked $staffName's shares paid") {
      repository.markStaffSharesPaid(shop.id, pairs)
    }
  }

  fun toggleSingleSharePaid(booking: Booking, paid: Boolean) {
    val state = dashboardState.value
    val shop = state.shop ?: return
    val share = state.effectiveShare(booking)
    runAction(if (paid) "Share marked paid" else "Share marked unpaid") {
      repository.toggleSingleSharePaid(shop.id, booking, share, paid)
    }
  }

  fun createInventoryItem(name: String, unit: String, initialQty: Double, minStockLevel: Double) {
    val shop = dashboardState.value.shop ?: return
    runAction("Stock item added") {
      repository.createInventoryItem(shop.id, shop.ownerUid, name, unit, initialQty, minStockLevel)
    }
  }

  fun updateInventoryMeta(itemId: String, name: String, unit: String, minStockLevel: Double) {
    val shop = dashboardState.value.shop ?: return
    runAction("Stock item updated") {
      repository.updateInventoryMeta(shop.id, itemId, name, unit, minStockLevel)
    }
  }

  fun adjustStock(item: InventoryItem, type: InventoryChangeType, amount: Double, note: String) {
    val shop = dashboardState.value.shop ?: return
    runAction("${type.label} recorded for ${item.name}") {
      repository.adjustInventoryStock(shop.id, shop.ownerUid, item, type, amount, note)
    }
  }

  fun deleteInventoryItem(itemId: String) {
    val shop = dashboardState.value.shop ?: return
    runAction("Stock item removed") {
      repository.deleteInventoryItem(shop.id, itemId)
    }
  }

  fun saveExpense(
    expenseId: String?,
    category: ExpenseCategory,
    description: String,
    amountZar: Double,
    expenseDate: String,
  ) {
    val shop = dashboardState.value.shop ?: return
    runAction(if (expenseId == null) "Expense recorded" else "Expense updated") {
      repository.saveExpense(shop.id, shop.ownerUid, expenseId, category, description, amountZar, expenseDate)
    }
  }

  fun deleteExpense(expenseId: String) {
    val shop = dashboardState.value.shop ?: return
    runAction("Expense deleted") {
      repository.deleteExpense(shop.id, expenseId)
    }
  }

  private fun <T> runAction(successMessage: String, block: suspend () -> Result<T>) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = try {
        block()
      } finally {
        _isBusy.value = false
      }
      res.onSuccess {
        _snackbarEvents.emit(successMessage)
      }.onFailure { err ->
        _snackbarEvents.emit(friendlyFirestoreErrorMessage(err, "Action failed. Please try again."))
      }
    }
  }
}

private data class Quadruple<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)

private data class Quintuple<A, B, C, D, E>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
  val fifth: E,
)
