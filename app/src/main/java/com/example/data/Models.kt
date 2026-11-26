package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class UserRole {
  MANAGER,
  STAFF,
  CUSTOMER;

  companion object {
    fun fromRaw(raw: String?): UserRole =
      entries.firstOrNull { it.name == raw } ?: STAFF
  }
}

enum class CommissionType(val label: String) {
  PERCENTAGE("Percentage (%)"),
  FIXED("Fixed Rate (R)");

  companion object {
    fun fromRaw(raw: String?): CommissionType =
      entries.firstOrNull { it.name == raw } ?: PERCENTAGE
  }
}

enum class BookingStatus(val label: String) {
  PENDING_APPROVAL("Pending Approval"),
  BOOKED("Booked"),
  IN_PROGRESS("In Progress"),
  COMPLETED("Completed"),
  CANCELLED("Cancelled"),
  NO_SHOW("No-show");

  companion object {
    fun fromRaw(raw: String?): BookingStatus =
      entries.firstOrNull { it.name == raw } ?: BOOKED
  }
}

enum class BookingSource(val label: String) {
  SHOP("Shop"),
  ONLINE("Online"),
  KIOSK("Kiosk");

  companion object {
    fun fromRaw(raw: String?): BookingSource =
      entries.firstOrNull { it.name == raw } ?: SHOP
  }
}

enum class PaymentStatus(val label: String) {
  UNPAID("Unpaid"),
  PAID("Paid");

  companion object {
    fun fromRaw(raw: String?): PaymentStatus =
      entries.firstOrNull { it.name == raw } ?: UNPAID
  }
}

enum class PaymentMethod(val label: String) {
  NONE("Unset"),
  CASH("Cash"),
  CARD("Card"),
  TRANSFER("Transfer"),
  OTHER("Other");

  companion object {
    fun fromRaw(raw: String?): PaymentMethod =
      entries.firstOrNull { it.name == raw } ?: NONE
  }
}

enum class InventoryChangeType(val label: String) {
  DELIVERY("Delivery"),
  DEDUCTION("Deduction"),
  ADJUSTMENT("Adjustment");

  companion object {
    fun fromRaw(raw: String?): InventoryChangeType =
      entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
  }
}

enum class ExpenseCategory(val label: String) {
  SUPPLIES("Supplies"),
  UTILITIES("Water & Power"),
  RENT("Bay Rent"),
  EQUIPMENT("Equipment"),
  OTHER("Other");

  companion object {
    fun fromRaw(raw: String?): ExpenseCategory =
      entries.firstOrNull { it.name == raw } ?: OTHER
  }
}

val PRE_WASH_INSPECTION_FLAGS = listOf(
  "Interior Valuables Noted",
  "Boot / Spare Checked",
  "Windows Closed",
  "No Loose Accessories",
  "All Clean — No Prior Damage",
)

enum class ZoneDamageCondition(val label: String) {
  CLEAN("Clean"),
  SCRATCH("Scratch"),
  DENT("Dent"),
  CHIP("Chip / Crack"),
  SCUFF("Scuff"),
  MISSING_TRIM("Missing Trim");

  companion object {
    fun fromLabel(raw: String): ZoneDamageCondition =
      entries.firstOrNull { it.label.equals(raw.trim(), ignoreCase = true) || it.name.equals(raw.trim(), ignoreCase = true) }
        ?: CLEAN
  }
}

data class VehicleInspectionZone(
  val id: String,
  val label: String,
  val shortLabel: String,
)

val VEHICLE_INSPECTION_ZONES = listOf(
  VehicleInspectionZone("front_bumper", "Front Bumper", "Front"),
  VehicleInspectionZone("bonnet", "Bonnet / Hood", "Bonnet"),
  VehicleInspectionZone("windshield", "Windshield & Glass", "Glass"),
  VehicleInspectionZone("left_side", "Left Side / Doors", "Left"),
  VehicleInspectionZone("right_side", "Right Side / Doors", "Right"),
  VehicleInspectionZone("roof", "Roof", "Roof"),
  VehicleInspectionZone("rear_boot", "Rear & Boot", "Rear"),
  VehicleInspectionZone("wheels", "Wheels & Rims", "Wheels"),
)

enum class ServiceAddOnGroup(val label: String) {
  COMBO("Combos"),
  EXTRA("Extras"),
}

data class ServiceAddOn(
  val id: String,
  val name: String,
  val shortLabel: String,
  val priceZar: Double,
  val extraDurationMinutes: Long,
  val group: ServiceAddOnGroup,
)

val STANDARD_SERVICE_ADDONS: List<ServiceAddOn> = listOf(
  ServiceAddOn(
    id = "combo_wash_wax",
    name = "Wash & Wax (Polish after wash)",
    shortLabel = "Wash & Wax",
    priceZar = 70.0,
    extraDurationMinutes = 20L,
    group = ServiceAddOnGroup.COMBO,
  ),
  ServiceAddOn(
    id = "combo_engine_chassis",
    name = "Engine Cleaner / Chassis",
    shortLabel = "Engine / Chassis",
    priceZar = 40.0,
    extraDurationMinutes = 15L,
    group = ServiceAddOnGroup.COMBO,
  ),
  ServiceAddOn(
    id = "combo_valet",
    name = "Valet Cleaning",
    shortLabel = "Valet Cleaning",
    priceZar = 220.0,
    extraDurationMinutes = 60L,
    group = ServiceAddOnGroup.COMBO,
  ),
  ServiceAddOn(
    id = "extra_heavy_soiled_ext",
    name = "Heavy Soiled Vehicle (Exterior)",
    shortLabel = "Heavy Soiled Ext",
    priceZar = 30.0,
    extraDurationMinutes = 15L,
    group = ServiceAddOnGroup.EXTRA,
  ),
  ServiceAddOn(
    id = "extra_super_dirty_int",
    name = "Super Dirty Interior",
    shortLabel = "Super Dirty Int",
    priceZar = 40.0,
    extraDurationMinutes = 20L,
    group = ServiceAddOnGroup.EXTRA,
  ),
)

data class DefaultServiceTemplate(
  val docId: String,
  val name: String,
  val category: String,
  val priceZar: Double,
  val durationMinutes: Long,
)

val SERVICE_MENU_CATEGORIES = listOf(
  "Wash & Dry",
  "Wash & Vacuum",
  "Vacuum Only",
  "Custom",
)

val DEFAULT_WASH_SERVICES: List<DefaultServiceTemplate> = listOf(
  DefaultServiceTemplate("std_wash_dry_sedan", "Wash & Dry - Sedan", "Wash & Dry", 60.0, 25L),
  DefaultServiceTemplate("std_wash_dry_compact_suv", "Wash & Dry - Compact SUV", "Wash & Dry", 70.0, 30L),
  DefaultServiceTemplate("std_wash_dry_bakkie_suv", "Wash & Dry - Bakkie / SUV", "Wash & Dry", 80.0, 35L),
  DefaultServiceTemplate("std_wash_dry_minibus_taxi", "Wash & Dry - Minibus Taxi (16-Seater)", "Wash & Dry", 90.0, 45L),
  DefaultServiceTemplate("std_wash_vac_sedan", "Wash & Vacuum - Sedan", "Wash & Vacuum", 70.0, 35L),
  DefaultServiceTemplate("std_wash_vac_compact_suv", "Wash & Vacuum - Compact SUV", "Wash & Vacuum", 80.0, 40L),
  DefaultServiceTemplate("std_wash_vac_bakkie_suv", "Wash & Vacuum - Bakkie / SUV", "Wash & Vacuum", 90.0, 45L),
  DefaultServiceTemplate("std_wash_vac_minibus_taxi", "Wash & Vacuum - Minibus Taxi (16-Seater)", "Wash & Vacuum", 100.0, 55L),
  DefaultServiceTemplate("std_vac_only_sedan", "Vacuum Only - Sedan", "Vacuum Only", 30.0, 15L),
  DefaultServiceTemplate("std_vac_only_compact_suv", "Vacuum Only - Compact SUV", "Vacuum Only", 40.0, 20L),
  DefaultServiceTemplate("std_vac_only_bakkie_suv", "Vacuum Only - Bakkie / SUV", "Vacuum Only", 50.0, 25L),
  DefaultServiceTemplate("std_vac_only_minibus_taxi", "Vacuum Only - Minibus Taxi (16-Seater)", "Vacuum Only", 60.0, 30L),
)

@Keep
@IgnoreExtraProperties
data class UserLink(
  @DocumentId val id: String = "",
  val uid: String = "",
  val email: String = "",
  val displayName: String = "",
  val shopId: String = "",
  val role: String = UserRole.MANAGER.name,
  val staffId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun roleEnum(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class ShopCodeLookup(
  @DocumentId val id: String = "",
  val shopId: String = "",
  val shopName: String = "",
  val ownerUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StaffInvite(
  @DocumentId val id: String = "",
  val shopId: String = "",
  val shopName: String = "",
  val ownerUid: String = "",
  val staffId: String = "",
  val staffName: String = "",
  val email: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

const val PRESET_MANAGER_PIN = "1234"
const val PRESET_STAFF_PIN = "2222"

enum class DuoAppMode {
  CUSTOMER_FRONT,
  MANAGER_OPS,
  STAFF_BAY,
}

@Keep
@IgnoreExtraProperties
data class Shop(
  @DocumentId val id: String = "",
  val name: String = "",
  val joinCode: String = "",
  val ownerUid: String = "",
  val managerPin: String = "1234",
  val staffPin: String = "2222",
  val currencyCode: String = "ZAR",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicShopListing(
  @DocumentId val id: String = "",
  val shopId: String = "",
  val shopName: String = "",
  val joinCode: String = "",
  val ownerUid: String = "",
  val address: String = "",
  val city: String = "Johannesburg",
  val latitude: Double = -26.2041,
  val longitude: Double = 28.0473,
  val startingPriceZar: Double = 30.0,
  val openHoursLabel: String = "08:00 - 17:00",
  val baysCount: Long = 2L,
  val categories: List<String> = emptyList(),
  val listed: Boolean = true,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CityMapPreset(
  val name: String,
  val suburbHint: String,
  val latitude: Double,
  val longitude: Double,
)

val SOUTH_AFRICA_CITY_PRESETS = listOf(
  CityMapPreset("Johannesburg", "Sandton / Rosebank", -26.1467, 28.0436),
  CityMapPreset("Pretoria", "Hatfield / Menlyn", -25.7479, 28.2293),
  CityMapPreset("Cape Town", "CBD / Sea Point", -33.9249, 18.4241),
  CityMapPreset("Durban", "Umhlanga / Berea", -29.8587, 31.0218),
  CityMapPreset("Gqeberha", "Summerstrand", -33.9608, 25.6022),
  CityMapPreset("Bloemfontein", "Westdene", -29.0852, 26.1596),
)

// South Africa / regional bounding box for normalized [0f..1f] vector map placement
private const val MAP_MIN_LAT = -36.0
private const val MAP_MAX_LAT = -21.5
private const val MAP_MIN_LNG = 15.5
private const val MAP_MAX_LNG = 33.5

fun projectLatLngToNormalized(latitude: Double, longitude: Double): Pair<Float, Float> {
  val x = ((longitude - MAP_MIN_LNG) / (MAP_MAX_LNG - MAP_MIN_LNG)).toFloat().coerceIn(0.08f, 0.92f)
  val y = (1.0 - (latitude - MAP_MIN_LAT) / (MAP_MAX_LAT - MAP_MIN_LAT)).toFloat().coerceIn(0.10f, 0.90f)
  return x to y
}

fun unprojectNormalizedToLatLng(normX: Float, normY: Float): Pair<Double, Double> {
  val clampedX = normX.coerceIn(0.05f, 0.95f).toDouble()
  val clampedY = normY.coerceIn(0.05f, 0.95f).toDouble()
  val lng = MAP_MIN_LNG + clampedX * (MAP_MAX_LNG - MAP_MIN_LNG)
  val lat = MAP_MIN_LAT + (1.0 - clampedY) * (MAP_MAX_LAT - MAP_MIN_LAT)
  val roundLat = kotlin.math.round(lat * 10000.0) / 10000.0
  val roundLng = kotlin.math.round(lng * 10000.0) / 10000.0
  return roundLat to roundLng
}

@Keep
@IgnoreExtraProperties
data class ShopMember(
  @DocumentId val id: String = "",
  val uid: String = "",
  val shopId: String = "",
  val ownerUid: String = "",
  val email: String = "",
  val displayName: String = "",
  val role: String = UserRole.STAFF.name,
  val staffId: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StaffProfile(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val name: String = "",
  val phone: String = "",
  val roleTitle: String = "Washer",
  val active: Boolean = true,
  val linkedEmail: String = "",
  val linkedUid: String = "",
  val commissionType: String = CommissionType.PERCENTAGE.name,
  val commissionValue: Double = 25.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun commissionTypeEnum(): CommissionType = CommissionType.fromRaw(commissionType)
}

@Keep
@IgnoreExtraProperties
data class ServiceSupplyUsage(
  val inventoryItemId: String = "",
  val itemName: String = "",
  val unit: String = "",
  val quantityUsed: Double = 0.0,
)

@Keep
@IgnoreExtraProperties
data class WashService(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val name: String = "",
  val category: String = "",
  val priceZar: Double = 0.0,
  val durationMinutes: Long = 30L,
  val active: Boolean = true,
  val supplyUsage: List<ServiceSupplyUsage> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomerVehicle(
  val makeModel: String = "",
  val plate: String = "",
  val color: String = "",
)

@Keep
@IgnoreExtraProperties
data class Customer(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val name: String = "",
  val phone: String = "",
  val notes: String = "",
  val vehicles: List<CustomerVehicle> = emptyList(),
  val loyaltyCount: Long = 0L,
  val loyaltyTarget: Long = 10L,
  val totalWashes: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isRewardReady: Boolean
    get() = loyaltyTarget > 0L && loyaltyCount >= loyaltyTarget
}

@Keep
@IgnoreExtraProperties
data class Booking(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val bookingSource: String = BookingSource.SHOP.name,
  val customerUid: String = "",
  val customerId: String = "",
  val customerName: String = "",
  val customerPhone: String = "",
  val carDetails: String = "",
  val carPlate: String = "",
  val serviceId: String = "",
  val serviceName: String = "",
  val servicePriceZar: Double = 0.0,
  val addOnNames: List<String> = emptyList(),
  val addOnTotalZar: Double = 0.0,
  val scheduledDate: String = "",
  val startTimeMinutes: Long = 540L,
  val durationMinutes: Long = 30L,
  val status: String = BookingStatus.BOOKED.name,
  val assignedStaffId: String = "",
  val assignedStaffName: String = "",
  val assignedStaffUid: String = "",
  val assignedStaffEmail: String = "",
  val paymentStatus: String = PaymentStatus.UNPAID.name,
  val paymentMethod: String = PaymentMethod.NONE.name,
  val staffShareZar: Double = 0.0,
  val staffSharePaid: Boolean = false,
  val staffSharePaidAt: Timestamp? = null,
  val completedAt: Timestamp? = null,
  val inspectionDone: Boolean = false,
  val inspectionFlags: List<String> = emptyList(),
  val inspectionZones: List<String> = emptyList(),
  val inspectionNotes: String = "",
  val inspectionSignature: String = "",
  val inspectionSignedBy: String = "",
  val inspectionAt: Timestamp? = null,
  val inspectedBy: String = "",
  val inventoryDeducted: Boolean = false,
  val loyaltyRedeemed: Boolean = false,
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun statusEnum(): BookingStatus = BookingStatus.fromRaw(status)
  fun bookingSourceEnum(): BookingSource = BookingSource.fromRaw(bookingSource)
  fun paymentStatusEnum(): PaymentStatus = PaymentStatus.fromRaw(paymentStatus)
  fun paymentMethodEnum(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class SlotLock(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val date: String = "",
  val startTimeMinutes: Long = 540L,
  val durationMinutes: Long = 30L,
  val active: Boolean = true,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ScheduleConfig(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val openDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L),
  val openTimeMinutes: Long = 480L,
  val closeTimeMinutes: Long = 1020L,
  val slotIntervalMinutes: Long = 30L,
  val maxConcurrentBays: Long = 2L,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BlockedSlot(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val date: String = "",
  val startTimeMinutes: Long = 480L,
  val endTimeMinutes: Long = 1020L,
  val allDay: Boolean = false,
  val reason: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val name: String = "",
  val unit: String = "L",
  val currentQuantity: Double = 0.0,
  val minStockLevel: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isLowStock: Boolean
    get() = currentQuantity <= minStockLevel
}

@Keep
@IgnoreExtraProperties
data class InventoryLog(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val itemId: String = "",
  val itemName: String = "",
  val changeType: String = InventoryChangeType.DELIVERY.name,
  val deltaQuantity: Double = 0.0,
  val resultingQuantity: Double = 0.0,
  val note: String = "",
  val actorName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun changeTypeEnum(): InventoryChangeType = InventoryChangeType.fromRaw(changeType)
}

@Keep
@IgnoreExtraProperties
data class ShopExpense(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val category: String = ExpenseCategory.SUPPLIES.name,
  val description: String = "",
  val amountZar: Double = 0.0,
  val expenseDate: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun categoryEnum(): ExpenseCategory = ExpenseCategory.fromRaw(category)
}

data class RepeatBookingDraft(
  val customerId: String,
  val customerName: String,
  val customerPhone: String,
  val carDetails: String,
  val carPlate: String,
  val serviceId: String = "",
  val addOnNames: List<String> = emptyList(),
  val redeemLoyalty: Boolean = false,
)

data class FinancialReportMetrics(
  val periodLabel: String,
  val washesCompleted: Int,
  val washesPaid: Int,
  val collectedRevenueZar: Double,
  val cashZar: Double,
  val cardZar: Double,
  val transferZar: Double,
  val otherZar: Double,
  val staffSharesZar: Double,
  val expensesZar: Double,
  val netProfitZar: Double,
)

// --- DOMAIN & FORMATTING HELPERS ---

fun calculateBookingTotalZar(
  basePriceZar: Double,
  addOns: List<ServiceAddOn>,
  redeemLoyalty: Boolean,
): Double {
  if (redeemLoyalty) return 0.0
  val sum = basePriceZar.coerceAtLeast(0.0) + addOns.sumOf { it.priceZar.coerceAtLeast(0.0) }
  return kotlin.math.round(sum * 100.0) / 100.0
}

fun calculateBookingDurationMinutes(
  baseDurationMinutes: Long,
  addOns: List<ServiceAddOn>,
): Long {
  val total = baseDurationMinutes + addOns.sumOf { it.extraDurationMinutes.coerceAtLeast(0L) }
  return total.coerceIn(5L, 600L)
}

fun encodeZoneMarks(marks: Map<String, ZoneDamageCondition>): List<String> {
  return VEHICLE_INSPECTION_ZONES.mapNotNull { zone ->
    val cond = marks[zone.label] ?: ZoneDamageCondition.CLEAN
    if (cond != ZoneDamageCondition.CLEAN) "${zone.label}: ${cond.label}" else null
  }.take(16)
}

fun decodeZoneMarks(raw: List<String>): Map<String, ZoneDamageCondition> {
  val map = linkedMapOf<String, ZoneDamageCondition>()
  VEHICLE_INSPECTION_ZONES.forEach { map[it.label] = ZoneDamageCondition.CLEAN }
  raw.forEach { entry ->
    val parts = entry.split(":", limit = 2)
    if (parts.size == 2) {
      val zoneName = parts[0].trim()
      val cond = ZoneDamageCondition.fromLabel(parts[1])
      if (map.containsKey(zoneName)) {
        map[zoneName] = cond
      }
    }
  }
  return map
}

fun encodeSignatureStrokes(
  strokes: List<List<Pair<Float, Float>>>,
  canvasWidth: Float,
  canvasHeight: Float,
  maxLength: Int = 3600,
): String {
  if (canvasWidth <= 0f || canvasHeight <= 0f || strokes.isEmpty()) return ""
  val sb = StringBuilder()
  for (stroke in strokes) {
    if (stroke.isEmpty()) continue
    val downsampled = if (stroke.size > 40) {
      val step = (stroke.size / 36).coerceAtLeast(1)
      stroke.filterIndexed { index, _ -> index == 0 || index == stroke.lastIndex || index % step == 0 }
    } else {
      stroke
    }
    val encodedStroke = downsampled.joinToString(";") { (x, y) ->
      val nx = ((x / canvasWidth).coerceIn(0f, 1f) * 999f).toInt()
      val ny = ((y / canvasHeight).coerceIn(0f, 1f) * 999f).toInt()
      "$nx,$ny"
    }
    if (sb.isNotEmpty()) sb.append("|")
    if (sb.length + encodedStroke.length > maxLength) break
    sb.append(encodedStroke)
  }
  return sb.toString()
}

fun decodeSignatureStrokes(encoded: String): List<List<Pair<Float, Float>>> {
  if (encoded.isBlank()) return emptyList()
  return encoded.split("|").mapNotNull { strokeStr ->
    val pts = strokeStr.split(";").mapNotNull { ptStr ->
      val xy = ptStr.split(",")
      if (xy.size != 2) return@mapNotNull null
      val x = xy[0].toIntOrNull()?.coerceIn(0, 999)?.div(999f) ?: return@mapNotNull null
      val y = xy[1].toIntOrNull()?.coerceIn(0, 999)?.div(999f) ?: return@mapNotNull null
      x to y
    }
    if (pts.isEmpty()) null else pts
  }
}

fun calculateStaffShare(
  servicePriceZar: Double,
  staff: StaffProfile?,
): Double {
  if (staff == null) return 0.0
  return when (staff.commissionTypeEnum()) {
    CommissionType.PERCENTAGE -> {
      val raw = servicePriceZar * (staff.commissionValue.coerceIn(0.0, 100.0) / 100.0)
      kotlin.math.round(raw * 100.0) / 100.0
    }
    CommissionType.FIXED -> {
      val raw = staff.commissionValue.coerceAtLeast(0.0)
      kotlin.math.round(raw * 100.0) / 100.0
    }
  }
}

fun computeFinancialReportMetrics(
  periodLabel: String,
  bookings: List<Booking>,
  expenses: List<ShopExpense>,
  shareLookup: (Booking) -> Double = { it.staffShareZar },
): FinancialReportMetrics {
  val completed = bookings.count { it.statusEnum() == BookingStatus.COMPLETED }
  val paidBookings = bookings.filter {
    it.paymentStatusEnum() == PaymentStatus.PAID &&
      it.statusEnum() != BookingStatus.CANCELLED &&
      it.statusEnum() != BookingStatus.NO_SHOW
  }
  val collected = paidBookings.sumOf { it.servicePriceZar }
  val cash = paidBookings.filter { it.paymentMethodEnum() == PaymentMethod.CASH }.sumOf { it.servicePriceZar }
  val card = paidBookings.filter { it.paymentMethodEnum() == PaymentMethod.CARD }.sumOf { it.servicePriceZar }
  val transfer = paidBookings.filter { it.paymentMethodEnum() == PaymentMethod.TRANSFER }.sumOf { it.servicePriceZar }
  val other = paidBookings.filter {
    it.paymentMethodEnum() == PaymentMethod.OTHER || it.paymentMethodEnum() == PaymentMethod.NONE
  }.sumOf { it.servicePriceZar }
  val shares = bookings.filter {
    it.statusEnum() == BookingStatus.COMPLETED
  }.sumOf { shareLookup(it) }
  val totalExpenses = expenses.sumOf { it.amountZar }
  val net = kotlin.math.round((collected - shares - totalExpenses) * 100.0) / 100.0

  return FinancialReportMetrics(
    periodLabel = periodLabel,
    washesCompleted = completed,
    washesPaid = paidBookings.size,
    collectedRevenueZar = collected,
    cashZar = cash,
    cardZar = card,
    transferZar = transfer,
    otherZar = other,
    staffSharesZar = shares,
    expensesZar = totalExpenses,
    netProfitZar = net,
  )
}

fun buildFinancialSummaryText(
  shopName: String,
  metrics: FinancialReportMetrics,
  expenses: List<ShopExpense>,
): String = buildString {
  appendLine("=== $shopName · ${metrics.periodLabel} Summary ===")
  appendLine("Completed Washes: ${metrics.washesCompleted} (${metrics.washesPaid} paid)")
  appendLine("Collected Revenue: ${formatZar(metrics.collectedRevenueZar)}")
  appendLine("  - Cash: ${formatZar(metrics.cashZar)}")
  appendLine("  - Card: ${formatZar(metrics.cardZar)}")
  appendLine("  - Transfer: ${formatZar(metrics.transferZar)}")
  if (metrics.otherZar > 0.0) {
    appendLine("  - Other: ${formatZar(metrics.otherZar)}")
  }
  appendLine("Staff Shares: -${formatZar(metrics.staffSharesZar)}")
  appendLine("Shop Expenses (${expenses.size}): -${formatZar(metrics.expensesZar)}")
  appendLine("NET PROFIT: ${formatZar(metrics.netProfitZar)}")
  if (expenses.isNotEmpty()) {
    appendLine()
    appendLine("Expenses Breakdown:")
    expenses.forEach { exp ->
      appendLine("• ${exp.expenseDate} [${exp.categoryEnum().label}] ${exp.description}: ${formatZar(exp.amountZar)}")
    }
  }
}

fun buildFinancialSummaryCsv(
  metrics: FinancialReportMetrics,
  bookings: List<Booking>,
  expenses: List<ShopExpense>,
): String = buildString {
  appendLine("RecordType,Date,CategoryOrService,DescriptionOrCustomer,PaymentMethod,AmountZAR,StaffShareZAR,Status")
  bookings.forEach { b ->
    val safeCustomer = b.customerName.replace(",", " ")
    val safeService = b.serviceName.replace(",", " ")
    appendLine("WASH,${b.scheduledDate},$safeService,$safeCustomer,${b.paymentMethod},${b.servicePriceZar},${b.staffShareZar},${b.status}")
  }
  expenses.forEach { e ->
    val safeDesc = e.description.replace(",", " ")
    appendLine("EXPENSE,${e.expenseDate},${e.category},$safeDesc,,${-e.amountZar},0.0,RECORDED")
  }
  appendLine("SUMMARY,,Net Profit,${metrics.periodLabel},,${metrics.netProfitZar},${metrics.staffSharesZar},")
}

fun formatZar(amount: Double): String {
  val fmt = NumberFormat.getNumberInstance(Locale("en", "ZA")).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
  }
  return "R ${fmt.format(amount)}"
}

fun formatQuantity(qty: Double): String {
  return if (qty % 1.0 == 0.0) qty.toLong().toString()
  else String.format(Locale.US, "%.1f", qty)
}

fun formatMinutesAsTime(minutes: Long): String {
  val safe = minutes.coerceIn(0L, 1439L)
  val h = (safe / 60L).toInt()
  val m = (safe % 60L).toInt()
  return String.format(Locale.US, "%02d:%02d", h, m)
}

fun todayIsoDate(): String {
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  return fmt.format(Date())
}

fun addDaysIsoDate(baseIso: String, offsetDays: Int): String {
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  val date = runCatching { fmt.parse(baseIso) }.getOrNull() ?: Date()
  val cal = Calendar.getInstance().apply {
    time = date
    add(Calendar.DAY_OF_YEAR, offsetDays)
  }
  return fmt.format(cal.time)
}

fun dayOfWeekOneToSeven(isoDate: String): Int {
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  val date = runCatching { fmt.parse(isoDate) }.getOrNull() ?: return 1
  val cal = Calendar.getInstance().apply { time = date }
  return when (cal.get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY -> 1
    Calendar.TUESDAY -> 2
    Calendar.WEDNESDAY -> 3
    Calendar.THURSDAY -> 4
    Calendar.FRIDAY -> 5
    Calendar.SATURDAY -> 6
    Calendar.SUNDAY -> 7
    else -> 1
  }
}

fun formatFriendlyDate(isoDate: String): String {
  val today = todayIsoDate()
  val tomorrow = addDaysIsoDate(today, 1)
  return when (isoDate) {
    today -> "Today ($isoDate)"
    tomorrow -> "Tomorrow ($isoDate)"
    else -> {
      val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val outFmt = SimpleDateFormat("EEE, dd MMM", Locale.US)
      val d = runCatching { inFmt.parse(isoDate) }.getOrNull() ?: return isoDate
      outFmt.format(d)
    }
  }
}

fun formatTimestampShort(ts: Timestamp?): String {
  val date = ts?.toDate() ?: return "Just now"
  val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.US)
  return fmt.format(date)
}

fun isDateWithinNext7Days(isoDate: String, today: String = todayIsoDate()): Boolean {
  val end = addDaysIsoDate(today, 7)
  return isoDate > today && isoDate <= end
}

fun isDateInCurrentWeek(isoDate: String, today: String = todayIsoDate()): Boolean {
  val start = addDaysIsoDate(today, -6)
  return isoDate in start..today
}
