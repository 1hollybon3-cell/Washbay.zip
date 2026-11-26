package com.example

import com.example.data.BlockedSlot
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.CommissionType
import com.example.data.Customer
import com.example.data.DEFAULT_WASH_SERVICES
import com.example.data.DuoAppMode
import com.example.data.ExpenseCategory
import com.example.data.InventoryItem
import com.example.data.PRESET_MANAGER_PIN
import com.example.data.PRESET_STAFF_PIN
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SOUTH_AFRICA_CITY_PRESETS
import com.example.data.STANDARD_SERVICE_ADDONS
import com.example.data.ScheduleConfig
import com.example.data.ShopExpense
import com.example.data.SlotLock
import com.example.data.StaffProfile
import com.example.data.UserLink
import com.example.data.UserRole
import com.example.data.ZoneDamageCondition
import com.example.data.buildFinancialSummaryCsv
import com.example.data.buildFinancialSummaryText
import com.example.data.calculateBookingDurationMinutes
import com.example.data.calculateBookingTotalZar
import com.example.data.calculateStaffShare
import com.example.data.computeFinancialReportMetrics
import com.example.data.decodeSignatureStrokes
import com.example.data.decodeZoneMarks
import com.example.data.encodeSignatureStrokes
import com.example.data.encodeZoneMarks
import com.example.data.projectLatLngToNormalized
import com.example.data.unprojectNormalizedToLatLng
import com.example.ui.viewmodel.ShopDashboardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WashBayDomainTest {

  @Test
  fun percentageCommissionCalculatesAccuratelyInZar() {
    val staff = StaffProfile(
      id = "s1",
      name = "Thabo",
      commissionType = CommissionType.PERCENTAGE.name,
      commissionValue = 25.0,
    )
    assertEquals(70.0, calculateStaffShare(280.0, staff), 0.001)
    assertEquals(37.5, calculateStaffShare(150.0, staff), 0.001)
  }

  @Test
  fun fixedCommissionCalculatesFlatRatePerWash() {
    val staff = StaffProfile(
      id = "s2",
      name = "Lindiwe",
      commissionType = CommissionType.FIXED.name,
      commissionValue = 45.0,
    )
    assertEquals(45.0, calculateStaffShare(280.0, staff), 0.001)
    assertEquals(45.0, calculateStaffShare(100.0, staff), 0.001)
    assertEquals(0.0, calculateStaffShare(280.0, null), 0.001)
  }

  @Test
  fun lowStockThresholdTriggersAtOrBelowMinimum() {
    val low = InventoryItem(name = "Soap", currentQuantity = 5.0, minStockLevel = 5.0)
    val ok = InventoryItem(name = "Wax", currentQuantity = 6.0, minStockLevel = 5.0)
    assertTrue(low.isLowStock)
    assertFalse(ok.isLowStock)
  }

  @Test
  fun slotAvailabilityRespectsBlockedTimesAndBayCapacity() {
    val state = ShopDashboardState(
      scheduleConfig = ScheduleConfig(
        openDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
        openTimeMinutes = 480L, // 08:00
        closeTimeMinutes = 600L, // 10:00
        slotIntervalMinutes = 30L,
        maxConcurrentBays = 1L,
      ),
      blockedSlots = listOf(
        BlockedSlot(
          id = "blk1",
          date = "2026-11-19",
          startTimeMinutes = 510L, // 08:30
          endTimeMinutes = 540L,
          allDay = false,
          reason = "Maintenance",
        )
      ),
      bookings = listOf(
        Booking(
          id = "b1",
          scheduledDate = "2026-11-19",
          startTimeMinutes = 540L, // 09:00
          durationMinutes = 30L,
          status = BookingStatus.BOOKED.name,
        )
      ),
    )

    val slots = state.computeSlotsForDate("2026-11-19")
    assertEquals(4, slots.size)
    assertTrue(slots[0].isAvailable) // 08:00 open
    assertFalse(slots[1].isAvailable) // 08:30 blocked
    assertEquals("Maintenance", slots[1].blockedReason)
    assertFalse(slots[2].isAvailable) // 09:00 full (1 bay)
    assertEquals("Bays full", slots[2].blockedReason)
    assertTrue(slots[3].isAvailable) // 09:30 open
  }

  @Test
  fun financialPnlAndExportsComputeNetProfitAndPaymentSplitsInZar() {
    val bookings = listOf(
      Booking(
        id = "b1",
        customerName = "Sipho",
        serviceName = "Full Valet",
        servicePriceZar = 300.0,
        scheduledDate = "2026-11-20",
        status = BookingStatus.COMPLETED.name,
        paymentStatus = PaymentStatus.PAID.name,
        paymentMethod = PaymentMethod.CARD.name,
        staffShareZar = 75.0,
      ),
      Booking(
        id = "b2",
        customerName = "Naledi",
        serviceName = "Express Wash",
        servicePriceZar = 120.0,
        scheduledDate = "2026-11-20",
        status = BookingStatus.COMPLETED.name,
        paymentStatus = PaymentStatus.PAID.name,
        paymentMethod = PaymentMethod.CASH.name,
        staffShareZar = 30.0,
      ),
      Booking(
        id = "b3",
        customerName = "Pending",
        serviceName = "Express Wash",
        servicePriceZar = 120.0,
        scheduledDate = "2026-11-20",
        status = BookingStatus.BOOKED.name,
        paymentStatus = PaymentStatus.UNPAID.name,
        paymentMethod = PaymentMethod.NONE.name,
      ),
    )
    val expenses = listOf(
      ShopExpense(
        id = "e1",
        category = ExpenseCategory.SUPPLIES.name,
        description = "25L Foam Soap",
        amountZar = 150.0,
        expenseDate = "2026-11-20",
      )
    )

    val metrics = computeFinancialReportMetrics("Today", bookings, expenses)
    assertEquals(2, metrics.washesCompleted)
    assertEquals(2, metrics.washesPaid)
    assertEquals(420.0, metrics.collectedRevenueZar, 0.001)
    assertEquals(300.0, metrics.cardZar, 0.001)
    assertEquals(120.0, metrics.cashZar, 0.001)
    assertEquals(105.0, metrics.staffSharesZar, 0.001)
    assertEquals(150.0, metrics.expensesZar, 0.001)
    assertEquals(165.0, metrics.netProfitZar, 0.001)

    val textReport = buildFinancialSummaryText("Cape Shine", metrics, expenses)
    assertTrue(textReport.contains("Cape Shine"))
    assertTrue(textReport.contains("25L Foam Soap"))
    assertTrue(textReport.contains("NET PROFIT:"))

    val csvReport = buildFinancialSummaryCsv(metrics, bookings, expenses)
    assertTrue(csvReport.contains("RecordType,Date,CategoryOrService"))
    assertTrue(csvReport.contains("WASH,2026-11-20,Full Valet,Sipho,CARD,300.0,75.0,COMPLETED"))
    assertTrue(csvReport.contains("EXPENSE,2026-11-20,SUPPLIES,25L Foam Soap,,-150.0,0.0,RECORDED"))
  }

  @Test
  fun customerLoyaltyRewardReadyTriggersAtTarget() {
    val nine = Customer(name = "A", phone = "082", loyaltyCount = 9L, loyaltyTarget = 10L)
    val ten = Customer(name = "B", phone = "083", loyaltyCount = 10L, loyaltyTarget = 10L)
    assertFalse(nine.isRewardReady)
    assertTrue(ten.isRewardReady)
  }

  @Test
  fun defaultWashMenuHasExactPricesAcrossAll12VehicleServices() {
    assertEquals(12, DEFAULT_WASH_SERVICES.size)
    val byId = DEFAULT_WASH_SERVICES.associateBy { it.docId }
    // Wash & Dry: R60 / R70 / R80 / R90
    assertEquals(60.0, byId["std_wash_dry_sedan"]?.priceZar ?: -1.0, 0.001)
    assertEquals(70.0, byId["std_wash_dry_compact_suv"]?.priceZar ?: -1.0, 0.001)
    assertEquals(80.0, byId["std_wash_dry_bakkie_suv"]?.priceZar ?: -1.0, 0.001)
    assertEquals(90.0, byId["std_wash_dry_minibus_taxi"]?.priceZar ?: -1.0, 0.001)
    // Wash & Vacuum (+R10): R70 / R80 / R90 / R100
    assertEquals(70.0, byId["std_wash_vac_sedan"]?.priceZar ?: -1.0, 0.001)
    assertEquals(80.0, byId["std_wash_vac_compact_suv"]?.priceZar ?: -1.0, 0.001)
    assertEquals(90.0, byId["std_wash_vac_bakkie_suv"]?.priceZar ?: -1.0, 0.001)
    assertEquals(100.0, byId["std_wash_vac_minibus_taxi"]?.priceZar ?: -1.0, 0.001)
    // Vacuum Only: R30 / R40 / R50 / R60
    assertEquals(30.0, byId["std_vac_only_sedan"]?.priceZar ?: -1.0, 0.001)
    assertEquals(40.0, byId["std_vac_only_compact_suv"]?.priceZar ?: -1.0, 0.001)
    assertEquals(50.0, byId["std_vac_only_bakkie_suv"]?.priceZar ?: -1.0, 0.001)
    assertEquals(60.0, byId["std_vac_only_minibus_taxi"]?.priceZar ?: -1.0, 0.001)
  }

  @Test
  fun bookingTotalStacksCombosExtrasAndCalculatesCommissionOnFullTotal() {
    val byId = STANDARD_SERVICE_ADDONS.associateBy { it.id }
    val selectedAddOns = listOf(
      byId.getValue("combo_wash_wax"),       // +R70, +20m
      byId.getValue("combo_engine_chassis"), // +R40, +15m
      byId.getValue("extra_heavy_soiled_ext"), // +R30, +15m
    )
    // Wash & Vacuum Bakkie/SUV (R90, 45m) + R70 + R40 + R30 = R230, 95m
    val total = calculateBookingTotalZar(90.0, selectedAddOns, redeemLoyalty = false)
    val duration = calculateBookingDurationMinutes(45L, selectedAddOns)
    assertEquals(230.0, total, 0.001)
    assertEquals(95L, duration)

    // Percentage commission applies to the full R230 booking total
    val staff = StaffProfile(
      id = "s1",
      name = "Sipho",
      commissionType = CommissionType.PERCENTAGE.name,
      commissionValue = 25.0,
    )
    assertEquals(57.5, calculateStaffShare(total, staff), 0.001)

    // Loyalty free redemption overrides combined total to R0.00
    assertEquals(0.0, calculateBookingTotalZar(90.0, selectedAddOns, redeemLoyalty = true), 0.001)
  }

  @Test
  fun staffDirectoryCalculatesCommissionAcrossAllCompletedJobsIncludingUnpaid() {
    val staff = StaffProfile(
      id = "st1",
      name = "Bongani",
      commissionType = CommissionType.PERCENTAGE.name,
      commissionValue = 30.0,
    )
    val today = com.example.data.todayIsoDate()
    val state = ShopDashboardState(
      staffList = listOf(staff),
      bookings = listOf(
        // Completed & Paid: R200 total -> R60 commission
        Booking(
          id = "b_paid",
          assignedStaffId = "st1",
          assignedStaffName = "Bongani",
          servicePriceZar = 200.0,
          scheduledDate = today,
          status = BookingStatus.COMPLETED.name,
          paymentStatus = PaymentStatus.PAID.name,
          staffShareZar = 0.0,
          staffSharePaid = false,
        ),
        // Completed & Customer Unpaid: R100 total -> R30 commission
        Booking(
          id = "b_unpaid",
          assignedStaffId = "st1",
          assignedStaffName = "Bongani",
          servicePriceZar = 100.0,
          scheduledDate = today,
          status = BookingStatus.COMPLETED.name,
          paymentStatus = PaymentStatus.UNPAID.name,
          staffShareZar = 0.0,
          staffSharePaid = false,
        ),
        // Still In Progress: R500 -> R0 commission until Completed
        Booking(
          id = "b_prog",
          assignedStaffId = "st1",
          assignedStaffName = "Bongani",
          servicePriceZar = 500.0,
          scheduledDate = today,
          status = BookingStatus.IN_PROGRESS.name,
          paymentStatus = PaymentStatus.UNPAID.name,
        ),
      ),
    )

    val summary = state.staffShareSummaries.single()
    assertEquals(2, summary.carsWashedToday)
    assertEquals(2, summary.totalCarsWashedAllTime)
    assertEquals(300.0, summary.totalJobValueAllTimeZar, 0.001)
    assertEquals(90.0, summary.todayShareZar, 0.001)
    assertEquals(90.0, summary.allTimeShareZar, 0.001)
    assertEquals(90.0, summary.allTimeUnpaidShareZar, 0.001)
    assertEquals(2, summary.unpaidBookings.size)
    assertEquals(0.0, state.effectiveShare(state.bookings[2], staff), 0.001)
  }

  @Test
  fun inspectionZonesAndSignatureStrokesRoundTripCleanly() {
    val marks = mapOf(
      "Front Bumper" to ZoneDamageCondition.SCRATCH,
      "Windshield & Glass" to ZoneDamageCondition.CHIP,
      "Roof" to ZoneDamageCondition.CLEAN,
    )
    val encodedZones = encodeZoneMarks(marks)
    assertEquals(listOf("Front Bumper: Scratch", "Windshield & Glass: Chip / Crack"), encodedZones)

    val decoded = decodeZoneMarks(encodedZones)
    assertEquals(ZoneDamageCondition.SCRATCH, decoded["Front Bumper"])
    assertEquals(ZoneDamageCondition.CHIP, decoded["Windshield & Glass"])
    assertEquals(ZoneDamageCondition.CLEAN, decoded["Roof"])

    val rawStrokes = listOf(
      listOf(0.1f to 0.2f, 0.5f to 0.6f, 0.9f to 0.8f),
      listOf(0.25f to 0.75f),
    )
    val encodedSig = encodeSignatureStrokes(rawStrokes, canvasWidth = 1f, canvasHeight = 1f)
    assertTrue(encodedSig.isNotBlank())
    val decodedSig = decodeSignatureStrokes(encodedSig)
    assertEquals(2, decodedSig.size)
    assertEquals(3, decodedSig[0].size)
    assertEquals(0.1f, decodedSig[0][0].first, 0.01f)
    assertEquals(0.75f, decodedSig[1][0].second, 0.01f)
  }

  @Test
  fun pendingRequestsDoNotBlockSlotsAndCustomerAccountsUseSlotLocks() {
    val cfg = ScheduleConfig(
      openDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
      openTimeMinutes = 480L,
      closeTimeMinutes = 570L,
      slotIntervalMinutes = 30L,
      maxConcurrentBays = 1L,
    )
    // Manager view: 08:00 is PENDING_APPROVAL (should still be open), 08:30 is BOOKED (full)
    val managerState = ShopDashboardState(
      userLink = UserLink(uid = "mgr", role = UserRole.MANAGER.name),
      scheduleConfig = cfg,
      bookings = listOf(
        Booking(
          id = "pending1",
          scheduledDate = "2026-11-22",
          startTimeMinutes = 480L,
          durationMinutes = 30L,
          status = BookingStatus.PENDING_APPROVAL.name,
        ),
        Booking(
          id = "booked1",
          scheduledDate = "2026-11-22",
          startTimeMinutes = 510L,
          durationMinutes = 30L,
          status = BookingStatus.BOOKED.name,
        ),
      ),
    )
    val mgrSlots = managerState.computeSlotsForDate("2026-11-22")
    assertTrue(mgrSlots[0].isAvailable) // 08:00 open despite PENDING_APPROVAL
    assertFalse(mgrSlots[1].isAvailable) // 08:30 full due to BOOKED
    assertTrue(mgrSlots[2].isAvailable) // 09:00 open

    // Customer account view: uses slotLocks only
    val customerState = ShopDashboardState(
      userLink = UserLink(uid = "cust", role = UserRole.CUSTOMER.name),
      scheduleConfig = cfg,
      slotLocks = listOf(
        SlotLock(
          id = "booked1",
          date = "2026-11-22",
          startTimeMinutes = 510L,
          durationMinutes = 30L,
          active = true,
        )
      ),
    )
    val custSlots = customerState.computeSlotsForDate("2026-11-22")
    assertTrue(custSlots[0].isAvailable)
    assertFalse(custSlots[1].isAvailable)
    assertTrue(custSlots[2].isAvailable)
  }

  @Test
  fun mapProjectionAndCityPresetsStayWithinNormalizedBoundsAndRoundTrip() {
    assertTrue(SOUTH_AFRICA_CITY_PRESETS.isNotEmpty())
    SOUTH_AFRICA_CITY_PRESETS.forEach { preset ->
      val (nx, ny) = projectLatLngToNormalized(preset.latitude, preset.longitude)
      assertTrue("${preset.name} x=$nx", nx in 0.08f..0.92f)
      assertTrue("${preset.name} y=$ny", ny in 0.10f..0.90f)
      val (roundLat, roundLng) = unprojectNormalizedToLatLng(nx, ny)
      assertEquals(preset.latitude, roundLat, 0.02)
      assertEquals(preset.longitude, roundLng, 0.02)
    }

    // Extreme coordinates should coerce safely inside canvas bounds
    val (clampedX, clampedY) = projectLatLngToNormalized(0.0, 0.0)
    assertTrue(clampedX in 0.08f..0.92f)
    assertTrue(clampedY in 0.10f..0.90f)
  }

  @Test
  fun duoModeDefaultsToCustomerFrontEvenForManagerAndStaffAccounts() {
    val defaultManagerState = ShopDashboardState(
      userLink = UserLink(uid = "mgr1", role = UserRole.MANAGER.name),
    )
    assertEquals(DuoAppMode.CUSTOMER_FRONT, defaultManagerState.duoMode)
    assertTrue(defaultManagerState.isCustomerExperience)

    val unlockedManagerState = defaultManagerState.copy(
      duoMode = DuoAppMode.MANAGER_OPS,
      isKioskMode = false,
      activeBayStaffId = null,
    )
    assertFalse(unlockedManagerState.isCustomerExperience)
    assertEquals(UserRole.MANAGER, unlockedManagerState.effectiveRole)

    val unlockedBayStaffState = defaultManagerState.copy(
      duoMode = DuoAppMode.STAFF_BAY,
      activeBayStaffId = "staff_1",
      isKioskMode = false,
    )
    assertFalse(unlockedBayStaffState.isCustomerExperience)
    assertTrue(unlockedBayStaffState.isInBayStaffMode)
    assertEquals(UserRole.STAFF, unlockedBayStaffState.effectiveRole)
    assertEquals("staff_1", unlockedBayStaffState.effectiveStaffId)
  }

  @Test
  fun presetPinsMatchSpecificationForManagerAndStaff() {
    assertEquals("1234", PRESET_MANAGER_PIN)
    assertEquals("2222", PRESET_STAFF_PIN)
    assertTrue(PRESET_MANAGER_PIN != PRESET_STAFF_PIN)
  }
}

