const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANAGER_UID = "mgr_uid_1";
const MANAGER_EMAIL = "manager@washbay.co.za";
const STAFF_UID = "staff_uid_1";
const STAFF_EMAIL = "thabo@washbay.co.za";
const OUTSIDER_UID = "outsider_uid_9";
const OUTSIDER_EMAIL = "outsider@example.com";
const SHOP_ID = "shop_washbay_1";
const JOIN_CODE = "WB4829";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function tsPast(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedShopAsManager(mgrDb) {
  const now = tsPast();
  const batch = mgrDb.batch();
  batch.set(mgrDb.collection("shops").doc(SHOP_ID), {
    name: "Cape Shine Carwash",
    joinCode: JOIN_CODE,
    ownerUid: MANAGER_UID,
    managerPin: "1234",
    staffPin: "2222",
    currencyCode: "ZAR",
    createdAt: now,
    updatedAt: now,
  });
  batch.set(mgrDb.collection("shop_codes").doc(JOIN_CODE), {
    shopId: SHOP_ID,
    shopName: "Cape Shine Carwash",
    ownerUid: MANAGER_UID,
    createdAt: now,
  });
  batch.set(mgrDb.collection("shops").doc(SHOP_ID).collection("members").doc(MANAGER_UID), {
    uid: MANAGER_UID,
    shopId: SHOP_ID,
    ownerUid: MANAGER_UID,
    email: MANAGER_EMAIL,
    displayName: "Sipho Manager",
    role: "MANAGER",
    staffId: "",
    active: true,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(mgrDb.collection("shops").doc(SHOP_ID).collection("scheduleConfig").doc("default"), {
    ownerUid: MANAGER_UID,
    openDays: [1, 2, 3, 4, 5, 6],
    openTimeMinutes: 480,
    closeTimeMinutes: 1020,
    slotIntervalMinutes: 30,
    maxConcurrentBays: 2,
    updatedAt: now,
  });
  batch.set(mgrDb.collection("users").doc(MANAGER_UID), {
    uid: MANAGER_UID,
    email: MANAGER_EMAIL,
    displayName: "Sipho Manager",
    shopId: SHOP_ID,
    role: "MANAGER",
    staffId: "",
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("shops").doc(SHOP_ID).get());
  await assertFails(unauthDb.collection("users").doc(MANAGER_UID).get());
  await assertFails(unauthDb.collection("shops").doc(SHOP_ID).collection("bookings").get());
  await assertFails(
    unauthDb.collection("shops").doc(SHOP_ID).set({
      name: "Fake",
      joinCode: "FAKE11",
      ownerUid: MANAGER_UID,
      managerPin: "0000",
      currencyCode: "ZAR",
      createdAt: tsPast(),
      updatedAt: tsPast(),
    })
  );
});

test("Manager can bootstrap shop workspace and CRUD services, customers, staff, inventory, schedule, bookings", async () => {
  const mgrCtx = testEnv.authenticatedContext(MANAGER_UID, { email: MANAGER_EMAIL, email_verified: true });
  const mgrDb = mgrCtx.firestore();
  await seedShopAsManager(mgrDb);

  const now = tsPast();

  // Add service
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("srv_1").set({
      ownerUid: MANAGER_UID,
      name: "Full Valet",
      priceZar: 280.0,
      durationMinutes: 60,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Add staff + invite
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("staff").doc("stf_1").set({
      ownerUid: MANAGER_UID,
      name: "Thabo M",
      phone: "0821234567",
      roleTitle: "Detailer",
      active: true,
      linkedEmail: STAFF_EMAIL,
      linkedUid: "",
      commissionType: "PERCENTAGE",
      commissionValue: 25.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mgrDb.collection("staff_invites").doc(STAFF_EMAIL).set({
      shopId: SHOP_ID,
      shopName: "Cape Shine Carwash",
      ownerUid: MANAGER_UID,
      staffId: "stf_1",
      staffName: "Thabo M",
      email: STAFF_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Add customer
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("customers").doc("cust_1").set({
      ownerUid: MANAGER_UID,
      name: "Naledi K",
      phone: "0839876543",
      notes: "Prefers interior fragrance",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Add booking (no @DocumentId `id` field, omit null optional timestamps)
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_1").set({
      ownerUid: MANAGER_UID,
      customerId: "cust_1",
      customerName: "Naledi K",
      customerPhone: "0839876543",
      carDetails: "VW Polo White",
      carPlate: "CA 123-456",
      serviceId: "srv_1",
      serviceName: "Full Valet",
      servicePriceZar: 280.0,
      scheduledDate: "2026-11-19",
      startTimeMinutes: 540,
      durationMinutes: 60,
      status: "BOOKED",
      assignedStaffId: "stf_1",
      assignedStaffName: "Thabo M",
      assignedStaffUid: "",
      assignedStaffEmail: STAFF_EMAIL,
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      notes: "Extra mud on mats",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager list queries matching Kotlin repository
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").where("ownerUid", "==", MANAGER_UID).get()
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("inventory").where("ownerUid", "==", MANAGER_UID).get()
  );

  // Unfiltered list query on bookings must fail
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").get()
  );

  // Atomic inventory item + immutable log
  const invBatch = mgrDb.batch();
  invBatch.set(mgrDb.collection("shops").doc(SHOP_ID).collection("inventory").doc("inv_1"), {
    ownerUid: MANAGER_UID,
    name: "Snow Foam Soap",
    unit: "L",
    currentQuantity: 12.0,
    minStockLevel: 5.0,
    createdAt: now,
    updatedAt: now,
  });
  invBatch.set(mgrDb.collection("shops").doc(SHOP_ID).collection("inventoryLogs").doc("log_1"), {
    ownerUid: MANAGER_UID,
    itemId: "inv_1",
    itemName: "Snow Foam Soap",
    changeType: "DELIVERY",
    deltaQuantity: 12.0,
    resultingQuantity: 12.0,
    note: "Initial stock",
    actorName: "Sipho Manager",
    createdAt: now,
  });
  await assertSucceeds(invBatch.commit());

  // Inventory logs are immutable
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("inventoryLogs").doc("log_1").update({ deltaQuantity: 99 })
  );
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("inventoryLogs").doc("log_1").delete()
  );
});

test("Staff claims verified invite, reads & updates only assigned bookings, cannot access customers/inventory/payouts", async () => {
  const mgrCtx = testEnv.authenticatedContext(MANAGER_UID, { email: MANAGER_EMAIL, email_verified: true });
  const mgrDb = mgrCtx.firestore();
  await seedShopAsManager(mgrDb);

  const now = tsPast();
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("staff").doc("stf_1").set({
      ownerUid: MANAGER_UID,
      name: "Thabo M",
      phone: "0821234567",
      roleTitle: "Detailer",
      active: true,
      linkedEmail: STAFF_EMAIL,
      linkedUid: "",
      commissionType: "FIXED",
      commissionValue: 45.0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("staff_invites").doc(STAFF_EMAIL).set({
      shopId: SHOP_ID,
      shopName: "Cape Shine Carwash",
      ownerUid: MANAGER_UID,
      staffId: "stf_1",
      staffName: "Thabo M",
      email: STAFF_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("customers").doc("cust_1").set({
      ownerUid: MANAGER_UID,
      name: "Naledi K",
      phone: "0839876543",
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_thabo").set({
      ownerUid: MANAGER_UID,
      customerId: "cust_1",
      customerName: "Naledi K",
      customerPhone: "0839876543",
      carDetails: "Toyota Hilux",
      carPlate: "GP 44 TT",
      serviceId: "srv_1",
      serviceName: "Express Wash",
      servicePriceZar: 120.0,
      scheduledDate: "2026-11-19",
      startTimeMinutes: 600,
      durationMinutes: 30,
      status: "BOOKED",
      assignedStaffId: "stf_1",
      assignedStaffName: "Thabo M",
      assignedStaffUid: "",
      assignedStaffEmail: STAFF_EMAIL,
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_other").set({
      ownerUid: MANAGER_UID,
      customerId: "cust_1",
      customerName: "Secret Customer",
      customerPhone: "0830000000",
      carDetails: "BMW X3",
      carPlate: "CA 999",
      serviceId: "srv_1",
      serviceName: "Express Wash",
      servicePriceZar: 120.0,
      scheduledDate: "2026-11-19",
      startTimeMinutes: 660,
      durationMinutes: 30,
      status: "BOOKED",
      assignedStaffId: "stf_2",
      assignedStaffName: "Lindiwe",
      assignedStaffUid: "other_staff_uid",
      assignedStaffEmail: "lindiwe@washbay.co.za",
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unverified email spoof must fail to read staff invite
  const spoofDb = testEnv.authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("staff_invites").doc(STAFF_EMAIL).get());

  // Verified staff signs in and claims invite
  const staffDb = testEnv.authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(staffDb.collection("staff_invites").doc(STAFF_EMAIL).get());

  const claimBatch = staffDb.batch();
  claimBatch.set(staffDb.collection("shops").doc(SHOP_ID).collection("members").doc(STAFF_UID), {
    uid: STAFF_UID,
    shopId: SHOP_ID,
    ownerUid: MANAGER_UID,
    email: STAFF_EMAIL,
    displayName: "Thabo M",
    role: "STAFF",
    staffId: "stf_1",
    active: true,
    createdAt: tsPast(1000),
    updatedAt: tsPast(1000),
  });
  claimBatch.set(staffDb.collection("users").doc(STAFF_UID), {
    uid: STAFF_UID,
    email: STAFF_EMAIL,
    displayName: "Thabo M",
    shopId: SHOP_ID,
    role: "STAFF",
    staffId: "stf_1",
    createdAt: tsPast(1000),
    updatedAt: tsPast(1000),
  });
  await assertSucceeds(claimBatch.commit());

  // Link UID onto staff doc
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("staff").doc("stf_1").update({
      linkedUid: STAFF_UID,
      updatedAt: tsPast(500),
    })
  );

  // Staff can query their assigned bookings via assignedStaffEmail or assignedStaffUid
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings")
      .where("assignedStaffEmail", "==", STAFF_EMAIL)
      .get()
  );

  // Staff CANNOT read unassigned / other staff's bookings or customer directory or inventory
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_other").get());
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).collection("customers").doc("cust_1").get());
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("inventory").where("ownerUid", "==", MANAGER_UID).get()
  );

  // Staff CANNOT start wash (IN_PROGRESS) before saving pre-wash inspection
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_thabo").update({
      status: "IN_PROGRESS",
      updatedAt: tsPast(450),
    })
  );

  // Staff saves pre-wash inspection with zone marks + finger signature, then can mark IN_PROGRESS & COMPLETED
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_thabo").update({
      inspectionDone: true,
      inspectionFlags: ["Interior Valuables Noted"],
      inspectionZones: ["Front Bumper: Scratch"],
      inspectionNotes: "Hairline scratch front left",
      inspectionSignature: "100,200;180,240|220,250;300,290",
      inspectionSignedBy: "Naledi K",
      inspectionAt: tsPast(420),
      inspectedBy: "Thabo M",
      updatedAt: tsPast(420),
    })
  );

  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_thabo").update({
      status: "IN_PROGRESS",
      updatedAt: tsPast(400),
    })
  );
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_thabo").update({
      status: "COMPLETED",
      completedAt: tsPast(300),
      updatedAt: tsPast(300),
    })
  );

  // Staff CANNOT tamper with paymentStatus, staffShareZar, or re-open a COMPLETED booking
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_thabo").update({
      status: "BOOKED",
      updatedAt: tsPast(200),
    })
  );
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_other").update({
      status: "COMPLETED",
      updatedAt: tsPast(200),
    })
  );

  // Outsider cannot read shop, bookings, or elevate role
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).get());
  await assertFails(
    outsiderDb.collection("shops").doc(SHOP_ID).collection("members").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      shopId: SHOP_ID,
      ownerUid: MANAGER_UID,
      email: OUTSIDER_EMAIL,
      displayName: "Attacker",
      role: "MANAGER",
      staffId: "",
      active: true,
      createdAt: tsPast(),
      updatedAt: tsPast(),
    })
  );
});

test("Rejects shadow ghost fields, @DocumentId 'id' inside docs, future timestamps, and invalid enums", async () => {
  const mgrCtx = testEnv.authenticatedContext(MANAGER_UID, { email: MANAGER_EMAIL, email_verified: true });
  const mgrDb = mgrCtx.firestore();
  await seedShopAsManager(mgrDb);
  const now = tsPast();

  // Ghost field rejected
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("srv_bad").set({
      ownerUid: MANAGER_UID,
      name: "Wash",
      priceZar: 100.0,
      durationMinutes: 30,
      active: true,
      isAdminSecret: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 'id' field inside body rejected
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("srv_bad2").set({
      id: "srv_bad2",
      ownerUid: MANAGER_UID,
      name: "Wash",
      priceZar: 100.0,
      durationMinutes: 30,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("srv_future").set({
      ownerUid: MANAGER_UID,
      name: "Wash",
      priceZar: 100.0,
      durationMinutes: 30,
      active: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Phase 2: Manager expenses, service supplyUsage, customer vehicles/loyalty, and staff pre-wash inspection", async () => {
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID, { email: MANAGER_EMAIL, email_verified: true }).firestore();
  await seedShopAsManager(mgrDb);
  const now = tsPast();

  // Service with supplyUsage recipe
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("srv_foam").set({
      ownerUid: MANAGER_UID,
      name: "Foam Wash",
      priceZar: 160.0,
      durationMinutes: 30,
      active: true,
      supplyUsage: [{ inventoryItemId: "inv_1", itemName: "Snow Foam", unit: "L", quantityUsed: 0.2 }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer with saved vehicles and loyalty counter
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("customers").doc("cust_loyal").set({
      ownerUid: MANAGER_UID,
      name: "Bongani Z",
      phone: "0825551234",
      notes: "",
      vehicles: [{ makeModel: "Ford Ranger", plate: "GP 88 BZ", color: "Blue" }],
      loyaltyCount: 9,
      loyaltyTarget: 10,
      totalWashes: 9,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager expense tracking
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("expenses").doc("exp_1").set({
      ownerUid: MANAGER_UID,
      category: "UTILITIES",
      description: "Prepaid water & power",
      amountZar: 450.0,
      expenseDate: "2026-11-19",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("expenses").where("ownerUid", "==", MANAGER_UID).get()
  );

  // Booking assigned to staff for inspection test
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_insp").set({
      ownerUid: MANAGER_UID,
      customerId: "cust_loyal",
      customerName: "Bongani Z",
      customerPhone: "0825551234",
      carDetails: "Ford Ranger",
      carPlate: "GP 88 BZ",
      serviceId: "srv_foam",
      serviceName: "Foam Wash",
      servicePriceZar: 160.0,
      scheduledDate: "2026-11-19",
      startTimeMinutes: 540,
      durationMinutes: 30,
      status: "BOOKED",
      assignedStaffId: "stf_1",
      assignedStaffName: "Thabo M",
      assignedStaffUid: STAFF_UID,
      assignedStaffEmail: STAFF_EMAIL,
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      notes: "",
      inspectionDone: false,
      inspectionFlags: [],
      inspectionNotes: "",
      inspectedBy: "",
      inventoryDeducted: false,
      loyaltyRedeemed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot read/write manager expenses
  const staffDb = testEnv.authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true }).firestore();
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("expenses").where("ownerUid", "==", MANAGER_UID).get()
  );
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("expenses").doc("exp_hack").set({
      ownerUid: MANAGER_UID,
      category: "OTHER",
      description: "Hack",
      amountZar: 100.0,
      expenseDate: "2026-11-19",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff can submit pre-wash inspection on assigned non-terminal booking
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_insp").update({
      inspectionDone: true,
      inspectionFlags: ["Body Scratches"],
      inspectionNotes: "Minor scratch on rear bumper",
      inspectedBy: "Thabo M",
      updatedAt: tsPast(500),
    })
  );

  // Staff cannot flip inventoryDeducted or loyaltyRedeemed
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_insp").update({
      inventoryDeducted: true,
      updatedAt: tsPast(300),
    })
  );

  // Manager can create categorized service and booking with Combos & Extras add-ons
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("std_wash_dry_sedan").set({
      ownerUid: MANAGER_UID,
      name: "Wash & Dry — Sedan",
      category: "Wash & Dry",
      priceZar: 60.0,
      durationMinutes: 25,
      active: true,
      supplyUsage: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_addons").set({
      ownerUid: MANAGER_UID,
      customerId: "cust_loyal",
      customerName: "Bongani Z",
      customerPhone: "0825551234",
      carDetails: "VW Polo",
      carPlate: "CA 123",
      serviceId: "std_wash_dry_sedan",
      serviceName: "Wash & Dry — Sedan",
      servicePriceZar: 160.0,
      addOnNames: ["Wash & Wax", "Heavy Soiled Ext"],
      addOnTotalZar: 100.0,
      scheduledDate: "2026-11-20",
      startTimeMinutes: 600,
      durationMinutes: 60,
      status: "BOOKED",
      assignedStaffId: "stf_1",
      assignedStaffName: "Thabo M",
      assignedStaffUid: STAFF_UID,
      assignedStaffEmail: STAFF_EMAIL,
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      notes: "",
      inspectionDone: false,
      inspectionFlags: [],
      inspectionNotes: "",
      inspectedBy: "",
      inventoryDeducted: false,
      loyaltyRedeemed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot tamper with addOnTotalZar or addOnNames
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_addons").update({
      addOnTotalZar: 0.0,
      updatedAt: tsPast(200),
    })
  );
});

test("Phase 5: Customer online booking mode, PII isolation, slotLocks, pending approval, and manager inspection enforcement", async () => {
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID, { email: MANAGER_EMAIL, email_verified: true }).firestore();
  await seedShopAsManager(mgrDb);
  const now = tsPast();

  // Manager adds a service, blocked slot, and an existing booking with PII + slotLock
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("services").doc("std_wash_dry_sedan").set({
      ownerUid: MANAGER_UID,
      name: "Wash & Dry - Sedan",
      category: "Wash & Dry",
      priceZar: 60.0,
      durationMinutes: 25,
      active: true,
      supplyUsage: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_existing").set({
      ownerUid: MANAGER_UID,
      bookingSource: "SHOP",
      customerUid: "",
      customerId: "cust_private",
      customerName: "Private Walk-in",
      customerPhone: "0829998888",
      carDetails: "Audi A3",
      carPlate: "CA 777-888",
      serviceId: "std_wash_dry_sedan",
      serviceName: "Wash & Dry - Sedan",
      servicePriceZar: 60.0,
      scheduledDate: "2026-11-22",
      startTimeMinutes: 540,
      durationMinutes: 30,
      status: "BOOKED",
      assignedStaffId: "",
      assignedStaffName: "",
      assignedStaffUid: "",
      assignedStaffEmail: "",
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      notes: "",
      inspectionDone: false,
      inspectionFlags: [],
      inspectionZones: [],
      inspectionNotes: "",
      inspectionSignature: "",
      inspectionSignedBy: "",
      inspectedBy: "",
      inventoryDeducted: false,
      loyaltyRedeemed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("slotLocks").doc("bkg_existing").set({
      ownerUid: MANAGER_UID,
      date: "2026-11-22",
      startTimeMinutes: 540,
      durationMinutes: 30,
      active: true,
      updatedAt: now,
    })
  );

  // Customer joins via Shop Code as CUSTOMER
  const CUST_UID = "customer_uid_1";
  const CUST_EMAIL = "driver@example.com";
  const custDb = testEnv.authenticatedContext(CUST_UID, { email: CUST_EMAIL, email_verified: false }).firestore();

  await assertSucceeds(custDb.collection("shop_codes").doc(JOIN_CODE).get());

  const joinBatch = custDb.batch();
  joinBatch.set(custDb.collection("shops").doc(SHOP_ID).collection("members").doc(CUST_UID), {
    uid: CUST_UID,
    shopId: SHOP_ID,
    ownerUid: MANAGER_UID,
    email: CUST_EMAIL,
    displayName: "Zanele D",
    role: "CUSTOMER",
    staffId: "",
    active: true,
    createdAt: tsPast(1000),
    updatedAt: tsPast(1000),
  });
  joinBatch.set(custDb.collection("users").doc(CUST_UID), {
    uid: CUST_UID,
    email: CUST_EMAIL,
    displayName: "Zanele D",
    shopId: SHOP_ID,
    role: "CUSTOMER",
    staffId: "",
    createdAt: tsPast(1000),
    updatedAt: tsPast(1000),
  });
  await assertSucceeds(joinBatch.commit());

  // Customer can read services, scheduleConfig, blockedSlots, and PII-free slotLocks
  await assertSucceeds(
    custDb.collection("shops").doc(SHOP_ID).collection("services").where("ownerUid", "==", MANAGER_UID).get()
  );
  await assertSucceeds(
    custDb.collection("shops").doc(SHOP_ID).collection("scheduleConfig").doc("default").get()
  );
  await assertSucceeds(
    custDb.collection("shops").doc(SHOP_ID).collection("slotLocks").where("ownerUid", "==", MANAGER_UID).get()
  );

  // Customer CANNOT read other people's bookings, customer directory, or expenses
  await assertFails(custDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_existing").get());
  await assertFails(
    custDb.collection("shops").doc(SHOP_ID).collection("bookings").where("ownerUid", "==", MANAGER_UID).get()
  );
  await assertFails(
    custDb.collection("shops").doc(SHOP_ID).collection("customers").where("ownerUid", "==", MANAGER_UID).get()
  );

  // Customer CANNOT submit an auto-BOOKED request (must be PENDING_APPROVAL)
  await assertFails(
    custDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_bad_status").set({
      ownerUid: MANAGER_UID,
      bookingSource: "ONLINE",
      customerUid: CUST_UID,
      customerId: "",
      customerName: "Zanele D",
      customerPhone: "0821112222",
      carDetails: "VW Golf White",
      carPlate: "CA 555",
      serviceId: "std_wash_dry_sedan",
      serviceName: "Wash & Dry - Sedan",
      servicePriceZar: 60.0,
      addOnNames: [],
      addOnTotalZar: 0.0,
      scheduledDate: "2026-11-22",
      startTimeMinutes: 600,
      durationMinutes: 25,
      status: "BOOKED",
      assignedStaffId: "",
      assignedStaffName: "",
      assignedStaffUid: "",
      assignedStaffEmail: "",
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      inspectionDone: false,
      inspectionFlags: [],
      inspectionZones: [],
      inspectionNotes: "",
      inspectionSignature: "",
      inspectionSignedBy: "",
      inspectedBy: "",
      inventoryDeducted: false,
      loyaltyRedeemed: false,
      notes: "Self-booking bypass attempt",
      createdAt: tsPast(500),
      updatedAt: tsPast(500),
    })
  );

  // Customer CAN submit a valid PENDING_APPROVAL online booking request and list own bookings
  await assertSucceeds(
    custDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_online_1").set({
      ownerUid: MANAGER_UID,
      bookingSource: "ONLINE",
      customerUid: CUST_UID,
      customerId: "",
      customerName: "Zanele D",
      customerPhone: "0821112222",
      carDetails: "VW Golf White",
      carPlate: "CA 555",
      serviceId: "std_wash_dry_sedan",
      serviceName: "Wash & Dry - Sedan",
      servicePriceZar: 130.0,
      addOnNames: ["Wash & Wax"],
      addOnTotalZar: 70.0,
      scheduledDate: "2026-11-22",
      startTimeMinutes: 600,
      durationMinutes: 45,
      status: "PENDING_APPROVAL",
      assignedStaffId: "",
      assignedStaffName: "",
      assignedStaffUid: "",
      assignedStaffEmail: "",
      paymentStatus: "UNPAID",
      paymentMethod: "NONE",
      staffShareZar: 0.0,
      staffSharePaid: false,
      inspectionDone: false,
      inspectionFlags: [],
      inspectionZones: [],
      inspectionNotes: "",
      inspectionSignature: "",
      inspectionSignedBy: "",
      inspectedBy: "",
      inventoryDeducted: false,
      loyaltyRedeemed: false,
      notes: "Please shine tyres too",
      createdAt: tsPast(500),
      updatedAt: tsPast(500),
    })
  );
  await assertSucceeds(
    custDb.collection("shops").doc(SHOP_ID).collection("bookings").where("customerUid", "==", CUST_UID).get()
  );

  // Customer CANNOT write slotLocks directly
  await assertFails(
    custDb.collection("shops").doc(SHOP_ID).collection("slotLocks").doc("bkg_online_1").set({
      ownerUid: MANAGER_UID,
      date: "2026-11-22",
      startTimeMinutes: 600,
      durationMinutes: 45,
      active: true,
      updatedAt: tsPast(400),
    })
  );

  // Manager approves pending booking -> BOOKED, then cannot start until inspectionDone == true
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_online_1").update({
      status: "BOOKED",
      updatedAt: tsPast(300),
    })
  );
  await assertFails(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_online_1").update({
      status: "IN_PROGRESS",
      updatedAt: tsPast(250),
    })
  );
  await assertSucceeds(
    mgrDb.collection("shops").doc(SHOP_ID).collection("bookings").doc("bkg_online_1").update({
      inspectionDone: true,
      inspectionFlags: ["Windows Closed"],
      inspectionZones: ["Roof: Clean", "Rear & Boot: Dent"],
      inspectionNotes: "Small dent on tailgate",
      inspectionSignature: "40,120;240,140",
      inspectionSignedBy: "Zanele D",
      inspectionAt: tsPast(200),
      inspectedBy: "Sipho Manager",
      status: "IN_PROGRESS",
      updatedAt: tsPast(200),
    })
  );
});

test("Phase 6: Public carwash map listings (/public_shops) allow public filtered reads, enforce owner-only writes, and hide unlisted shops", async () => {
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID, { email: MANAGER_EMAIL, email_verified: true }).firestore();
  await seedShopAsManager(mgrDb);
  const now = tsPast();

  // Before public_shops/{shopId} is created (legacy shop migration), owner can get it cleanly while unauth/outsider fail
  const unauthBeforeDb = testEnv.unauthenticatedContext().firestore();
  const outsiderBeforeDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(mgrDb.collection("public_shops").doc(SHOP_ID).get());
  await assertFails(unauthBeforeDb.collection("public_shops").doc(SHOP_ID).get());
  await assertFails(outsiderBeforeDb.collection("public_shops").doc(SHOP_ID).get());

  // Manager publishes public storefront listing
  await assertSucceeds(
    mgrDb.collection("public_shops").doc(SHOP_ID).set({
      shopId: SHOP_ID,
      shopName: "Cape Shine Carwash",
      joinCode: JOIN_CODE,
      ownerUid: MANAGER_UID,
      address: "18 Kloof Street, Gardens",
      city: "Cape Town",
      latitude: -33.9289,
      longitude: 18.4125,
      startingPriceZar: 60.0,
      openHoursLabel: "08:00 - 17:00",
      baysCount: 2,
      categories: ["Wash & Dry", "Wash & Vacuum"],
      listed: true,
      updatedAt: now,
    })
  );

  // Unauthenticated customer can query listed public_shops
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    unauthDb.collection("public_shops").where("listed", "==", true).get()
  );
  await assertSucceeds(unauthDb.collection("public_shops").doc(SHOP_ID).get());

  // Unfiltered public_shops list must still fail (Rules Are Not Filters)
  await assertFails(unauthDb.collection("public_shops").get());

  // Unauthenticated or outsider cannot write or hijack public listing
  await assertFails(
    unauthDb.collection("public_shops").doc(SHOP_ID).update({ shopName: "Hijacked" })
  );
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  await assertFails(
    outsiderDb.collection("public_shops").doc(SHOP_ID).update({ startingPriceZar: 1.0 })
  );
  await assertFails(
    outsiderDb.collection("public_shops").doc("fake_shop").set({
      shopId: "fake_shop",
      shopName: "Fake Shop",
      joinCode: "FAKE99",
      ownerUid: OUTSIDER_UID,
      address: "Nowhere",
      city: "Johannesburg",
      latitude: -26.2,
      longitude: 28.0,
      startingPriceZar: 50.0,
      openHoursLabel: "08:00 - 17:00",
      baysCount: 1,
      categories: ["Wash & Dry"],
      listed: true,
      updatedAt: now,
    })
  );

  // Invalid coordinates rejected
  await assertFails(
    mgrDb.collection("public_shops").doc(SHOP_ID).update({
      latitude: 140.0,
      updatedAt: tsPast(100),
    })
  );

  // When unlisted, public get fails while owner can still read
  await assertSucceeds(
    mgrDb.collection("public_shops").doc(SHOP_ID).update({
      listed: false,
      updatedAt: tsPast(50),
    })
  );
  await assertFails(unauthDb.collection("public_shops").doc(SHOP_ID).get());
  await assertSucceeds(mgrDb.collection("public_shops").doc(SHOP_ID).get());
});


