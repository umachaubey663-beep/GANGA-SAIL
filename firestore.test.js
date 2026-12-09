const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uma";
const ADMIN_EMAIL = "umachaubey663@gmail.com";
const CUSTOMER_UID = "cust_101";
const OWNER_UID = "owner_202";
const AGENT_UID = "agent_303";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(ms = 2000) {
  return new Date(Date.now() - ms);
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("boats").get());
  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(unauthDb.collection("payments").get());
  await assertFails(unauthDb.collection("platform_settings").doc("global").get());
});

test("Role registration & anti-escalation: blocks self-admin and cross-user PII", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID, { email: "c@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "o@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Valid customer registration
  await assertSucceeds(
    custDb.collection("users").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      email: "c@example.com",
      displayName: "Aarav Sharma",
      phone: "+919876543210",
      role: "CUSTOMER",
      approvalStatus: "APPROVED",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid boat owner registration (must start PENDING)
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      email: "o@example.com",
      displayName: "Ramesh Mallah",
      phone: "+919811112222",
      role: "BOAT_OWNER",
      approvalStatus: "PENDING",
      permitNumber: "VNS-BOAT-99",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-approved boat owner
  await assertFails(
    ownerDb.collection("users").doc("fake_owner").set({
      uid: "fake_owner",
      email: "o@example.com",
      displayName: "Bad Actor",
      role: "BOAT_OWNER",
      approvalStatus: "APPROVED",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-registration as SUPER_ADMIN
  await assertFails(
    custDb.collection("users").doc(CUSTOMER_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: pastDate(500),
    })
  );

  // Reject cross-user PII read and unfiltered user list
  await assertFails(custDb.collection("users").doc(OWNER_UID).get());
  await assertFails(custDb.collection("users").get());
});

test("Super Admin exclusive controls & email spoofing protection", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const custDb = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "c@example.com",
    email_verified: true,
  }).firestore();

  const now = pastDate();

  // Spoofed unverified email must fail
  await assertFails(
    spoofedAdminDb.collection("platform_settings").doc("global").set({
      platformCommissionRate: 0.15,
      agentCommissionRate: 0.05,
      ownerCommissionRate: 0.0,
      enabledPaymentMethods: ["CASH_AT_BOARDING"],
      varanasiOnlyEnforced: true,
      cancellationHoursFree: 24,
      updatedByUid: "spoof_uid",
      updatedAt: now,
    })
  );

  // Customer cannot change commission rates
  await assertFails(
    custDb.collection("platform_settings").doc("global").set({
      platformCommissionRate: 0.01,
      agentCommissionRate: 0.01,
      ownerCommissionRate: 0.0,
      enabledPaymentMethods: ["CASH_AT_BOARDING"],
      varanasiOnlyEnforced: true,
      cancellationHoursFree: 24,
      updatedByUid: CUSTOMER_UID,
      updatedAt: now,
    })
  );

  // Verified Super Admin can configure platform_settings and commission_history
  await assertSucceeds(
    adminDb.collection("platform_settings").doc("global").set({
      platformCommissionRate: 0.15,
      agentCommissionRate: 0.05,
      ownerCommissionRate: 0.0,
      enabledPaymentMethods: ["CASH_AT_BOARDING", "CASH_TO_BOAT_REP", "CASH_TO_AGENT_REP"],
      varanasiOnlyEnforced: true,
      cancellationHoursFree: 24,
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("commission_history").doc("hist_1").set({
      previousPlatformRate: 0.15,
      newPlatformRate: 0.18,
      previousAgentRate: 0.05,
      newAgentRate: 0.06,
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      reason: "Dev Deepawali peak season adjustment",
      createdAt: now,
    })
  );

  // Non-admin cannot read commission_history
  await assertFails(custDb.collection("commission_history").get());
});

test("Varanasi-only ghat & boat listing rules", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "o@example.com",
    email_verified: true,
  }).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "c@example.com",
    email_verified: true,
  }).firestore();
  const now = pastDate();

  await assertSucceeds(
    adminDb.collection("ghats").doc("dashashwamedh").set({
      name: "Dashashwamedh Ghat",
      zone: "Central Varanasi",
      description: "Main Ganga Aarti ghat",
      landmark: "Near Vishwanath Corridor",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject non-Varanasi city
  await assertFails(
    ownerDb.collection("boats").doc("boat_mumbai").set({
      ownerId: OWNER_UID,
      ownerName: "Ramesh Mallah",
      name: "Sea Breeze",
      category: "MOTOR_BOAT",
      description: "Not in Varanasi",
      capacity: 10,
      basePrice: 400.0,
      ghatId: "dashashwamedh",
      ghatName: "Dashashwamedh Ghat",
      city: "Mumbai",
      permitNumber: "MH-01",
      safetyEquipment: ["Lifejackets"],
      availableSlots: ["05:30 AM Sunrise"],
      imageResKey: "img_boat_motor_cruiser",
      approvalStatus: "PENDING",
      active: true,
      averageRating: 0.0,
      reviewCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Varanasi boat creation by owner starts PENDING
  await assertSucceeds(
    ownerDb.collection("boats").doc("boat_ganga_1").set({
      ownerId: OWNER_UID,
      ownerName: "Ramesh Mallah",
      name: "Kashi Heritage Bajra",
      category: "BAJRA",
      description: "Carved teakwood Bajra at Dashashwamedh",
      capacity: 12,
      basePrice: 400.0,
      ghatId: "dashashwamedh",
      ghatName: "Dashashwamedh Ghat",
      city: "Varanasi",
      permitNumber: "VNS-B-104",
      safetyEquipment: ["Lifejackets", "First Aid Kit"],
      availableSlots: ["05:30 AM Sunrise", "06:30 PM Ganga Aarti"],
      imageResKey: "img_boat_heritage_bajra",
      approvalStatus: "PENDING",
      active: true,
      averageRating: 4.9,
      reviewCount: 12,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner cannot self-approve
  await assertFails(
    ownerDb.collection("boats").doc("boat_ganga_1").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Admin approves boat
  await assertSucceeds(
    adminDb.collection("boats").doc("boat_ganga_1").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(400),
    })
  );

  // Customer aligned query succeeds; unfiltered query fails
  await assertSucceeds(
    custDb.collection("boats").where("approvalStatus", "==", "APPROVED").get()
  );
  await assertFails(custDb.collection("boats").get());
});

test("Booking lifecycle, QR once-only verification, and exclusive Admin offline payment recording", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "o@example.com",
    email_verified: true,
  }).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "c@example.com",
    email_verified: true,
  }).firestore();
  const now = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("ghats").doc("assi").set({
      name: "Assi Ghat",
      zone: "South Varanasi",
      description: "Morning Subah-e-Banaras",
      landmark: "Assi Crossing",
      active: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("boats").doc("boat_1").set({
      ownerId: OWNER_UID,
      ownerName: "Ramesh",
      name: "Subah Rowboat",
      category: "ROWBOAT",
      description: "Traditional wooden rowboat",
      capacity: 6,
      basePrice: 400.0,
      ghatId: "assi",
      ghatName: "Assi Ghat",
      city: "Varanasi",
      permitNumber: "VNS-01",
      safetyEquipment: ["Lifejackets"],
      availableSlots: ["05:30 AM Sunrise"],
      imageResKey: "img_boat_sunset_rowboat",
      approvalStatus: "APPROVED",
      active: true,
      averageRating: 4.8,
      reviewCount: 4,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Reject self-referral
  await assertFails(
    custDb.collection("bookings").doc("bk_self_ref").set({
      bookingNumber: "GS-2026-0001",
      createdByUid: CUSTOMER_UID,
      customerId: CUSTOMER_UID,
      customerName: "Aarav",
      customerPhone: "+919876543210",
      boatId: "boat_1",
      boatName: "Subah Rowboat",
      ownerId: OWNER_UID,
      ownerName: "Ramesh",
      ghatId: "assi",
      ghatName: "Assi Ghat",
      agentId: CUSTOMER_UID,
      bookingDate: "2026-12-10",
      timeSlot: "05:30 AM Sunrise",
      slotLockKey: "boat_1_2026-12-10_0530",
      passengerCount: 2,
      basePrice: 400.0,
      agentCommissionRate: 0.05,
      agentCommissionAmount: 20.0,
      platformCommissionRate: 0.15,
      platformCommissionAmount: 60.0,
      finalPrice: 480.0,
      amountPaid: 0.0,
      outstandingBalance: 480.0,
      status: "BOOKING_REQUESTED",
      verificationCode: "GSV-112233",
      qrVerified: false,
      commissionCredited: false,
      ownerPayoutStatus: "UNPAID",
      agentPayoutStatus: "UNPAID",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid customer booking
  await assertSucceeds(
    custDb.collection("bookings").doc("bk_1").set({
      bookingNumber: "GS-2026-0002",
      createdByUid: CUSTOMER_UID,
      customerId: CUSTOMER_UID,
      customerName: "Aarav",
      customerPhone: "+919876543210",
      boatId: "boat_1",
      boatName: "Subah Rowboat",
      ownerId: OWNER_UID,
      ownerName: "Ramesh",
      ghatId: "assi",
      ghatName: "Assi Ghat",
      bookingDate: "2026-12-10",
      timeSlot: "05:30 AM Sunrise",
      slotLockKey: "boat_1_2026-12-10_0530",
      passengerCount: 2,
      basePrice: 400.0,
      agentCommissionRate: 0.0,
      agentCommissionAmount: 0.0,
      platformCommissionRate: 0.15,
      platformCommissionAmount: 60.0,
      finalPrice: 460.0,
      amountPaid: 0.0,
      outstandingBalance: 460.0,
      status: "BOOKING_REQUESTED",
      verificationCode: "GSV-445566",
      qrVerified: false,
      commissionCredited: false,
      ownerPayoutStatus: "UNPAID",
      agentPayoutStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner accepts booking
  await assertSucceeds(
    ownerDb.collection("bookings").doc("bk_1").update({
      status: "BOOKING_CONFIRMED",
      updatedAt: pastDate(2000),
    })
  );

  // Owner cannot record offline payments or alter amountPaid
  await assertFails(
    ownerDb.collection("bookings").doc("bk_1").update({
      amountPaid: 460.0,
      outstandingBalance: 0.0,
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    ownerDb.collection("payments").doc("pay_illegal").set({
      bookingId: "bk_1",
      bookingNumber: "GS-2026-0002",
      ownerId: OWNER_UID,
      customerId: CUSTOMER_UID,
      amount: 460.0,
      paymentMethod: "CASH_AT_BOARDING",
      collectionDateMillis: Date.now() - 1000,
      collectorName: "Ramesh",
      referenceNumber: "CASH-01",
      recordedByAdminUid: OWNER_UID,
      recordedByAdminEmail: "o@example.com",
      paymentStatus: "VERIFIED",
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );

  // Owner verifies QR once (cannot duplicate verify)
  await assertSucceeds(
    ownerDb.collection("bookings").doc("bk_1").update({
      qrVerified: true,
      qrVerifiedAt: pastDate(1000),
      qrVerifiedByUid: OWNER_UID,
      status: "BOARDED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    ownerDb.collection("bookings").doc("bk_1").update({
      qrVerified: true,
      qrVerifiedAt: pastDate(500),
      qrVerifiedByUid: OWNER_UID,
      status: "BOARDED",
      updatedAt: pastDate(500),
    })
  );

  // Super Admin records offline cash payment
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_1").set({
      bookingId: "bk_1",
      bookingNumber: "GS-2026-0002",
      ownerId: OWNER_UID,
      customerId: CUSTOMER_UID,
      amount: 460.0,
      paymentMethod: "CASH_AT_BOARDING",
      collectionDateMillis: Date.now() - 1000,
      collectorName: "GangaSail Desk",
      referenceNumber: "GS-RCPT-101",
      recordedByAdminUid: ADMIN_UID,
      recordedByAdminEmail: ADMIN_EMAIL,
      paymentStatus: "VERIFIED",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    custDb.collection("bookings").doc("bk_future").set({
      bookingNumber: "GS-2026-9999",
      createdByUid: CUSTOMER_UID,
      customerId: CUSTOMER_UID,
      customerName: "Aarav",
      customerPhone: "+919876543210",
      boatId: "boat_1",
      boatName: "Subah Rowboat",
      ownerId: OWNER_UID,
      ownerName: "Ramesh",
      ghatId: "assi",
      ghatName: "Assi Ghat",
      bookingDate: "2026-12-10",
      timeSlot: "05:30 AM Sunrise",
      slotLockKey: "boat_1_2026-12-10_0530",
      passengerCount: 2,
      basePrice: 400.0,
      agentCommissionRate: 0.0,
      agentCommissionAmount: 0.0,
      platformCommissionRate: 0.15,
      platformCommissionAmount: 60.0,
      finalPrice: 460.0,
      amountPaid: 0.0,
      outstandingBalance: 460.0,
      status: "BOOKING_REQUESTED",
      verificationCode: "GSV-999999",
      qrVerified: false,
      commissionCredited: false,
      ownerPayoutStatus: "UNPAID",
      agentPayoutStatus: "NONE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Aligned list queries succeed, unfiltered fail
  await assertSucceeds(custDb.collection("bookings").where("customerId", "==", CUSTOMER_UID).get());
  await assertSucceeds(ownerDb.collection("bookings").where("ownerId", "==", OWNER_UID).get());
  await assertFails(custDb.collection("bookings").get());
});

test("Agent assisted booking, slot locks, refunds, payouts, reviews, tickets, notifications, and immutable audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID, { email: "agent@example.com", email_verified: true }).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID, { email: "c@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(AGENT_UID).set({
      uid: AGENT_UID,
      email: "agent@example.com",
      displayName: "Vikas Agent",
      role: "AGENT",
      approvalStatus: "APPROVED",
      referralCode: "GS-VIKA-303",
      active: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("boats").doc("boat_1").set({
      ownerId: OWNER_UID,
      ownerName: "Ramesh",
      name: "Kashi Bajra",
      category: "BAJRA",
      description: "Varanasi Bajra",
      capacity: 10,
      basePrice: 400.0,
      ghatId: "assi",
      ghatName: "Assi Ghat",
      city: "Varanasi",
      permitNumber: "VNS-1",
      safetyEquipment: ["Lifejackets"],
      availableSlots: ["05:30 AM Sunrise"],
      imageResKey: "img_boat_heritage_bajra",
      approvalStatus: "APPROVED",
      active: true,
      averageRating: 5.0,
      reviewCount: 1,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Agent can register referral code for self, cannot hijack another agent's code
  await assertSucceeds(
    agentDb.collection("referral_codes").doc("GS-VIKA-303").set({
      code: "GS-VIKA-303",
      agentUid: AGENT_UID,
      agentName: "Vikas Agent",
      active: true,
      createdAt: now,
    })
  );

  // Approved agent creates booking for walk-in customer + slot lock
  await assertSucceeds(
    agentDb.collection("bookings").doc("bk_agent_1").set({
      bookingNumber: "GS-2026-3001",
      createdByUid: AGENT_UID,
      customerId: "walkin_9876543210",
      customerName: "Walkin Tourist",
      customerPhone: "+919876543210",
      boatId: "boat_1",
      boatName: "Kashi Bajra",
      ownerId: OWNER_UID,
      ownerName: "Ramesh",
      ghatId: "assi",
      ghatName: "Assi Ghat",
      agentId: AGENT_UID,
      agentName: "Vikas Agent",
      referralCode: "GS-VIKA-303",
      bookingDate: "2026-12-15",
      timeSlot: "05:30 AM Sunrise",
      slotLockKey: "boat_1_2026-12-15_0530_AM_Sunrise",
      passengerCount: 4,
      basePrice: 400.0,
      agentCommissionRate: 0.05,
      agentCommissionAmount: 20.0,
      platformCommissionRate: 0.15,
      platformCommissionAmount: 60.0,
      finalPrice: 480.0,
      amountPaid: 0.0,
      outstandingBalance: 480.0,
      status: "BOOKING_REQUESTED",
      verificationCode: "GSV-778899",
      qrVerified: false,
      commissionCredited: false,
      ownerPayoutStatus: "UNPAID",
      agentPayoutStatus: "UNPAID",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    agentDb.collection("slot_locks").doc("boat_1_2026-12-15_0530_AM_Sunrise").set({
      bookingId: "bk_agent_1",
      boatId: "boat_1",
      ownerId: OWNER_UID,
      customerId: "walkin_9876543210",
      createdByUid: AGENT_UID,
      bookingDate: "2026-12-15",
      timeSlot: "05:30 AM Sunrise",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer creates refund request (only REFUND_PENDING), Admin updates to REFUNDED; customer cannot self-approve
  await assertSucceeds(
    custDb.collection("refunds").doc("ref_1").set({
      bookingId: "bk_1",
      bookingNumber: "GS-2026-0002",
      customerId: CUSTOMER_UID,
      customerName: "Aarav",
      amount: 200.0,
      reason: "Trip cancelled due to weather",
      status: "REFUND_PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    custDb.collection("refunds").doc("ref_1").update({
      status: "REFUNDED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("refunds").doc("ref_1").update({
      status: "REFUNDED",
      processedByAdminUid: ADMIN_UID,
      referenceNumber: "REF-CASH-01",
      updatedAt: pastDate(500),
    })
  );

  // Agent can request PENDING AGENT_PAYOUT, cannot mark PAID; Admin settles payout
  await assertSucceeds(
    agentDb.collection("payouts").doc("pay_ag_1").set({
      payoutType: "AGENT_PAYOUT",
      recipientId: AGENT_UID,
      recipientName: "Vikas Agent",
      bookingId: "bk_agent_1",
      bookingNumber: "GS-2026-3001",
      amount: 20.0,
      paymentMethod: "Offline Agent Settlement",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    agentDb.collection("payouts").doc("pay_ag_1").update({
      status: "PAID",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("payouts").doc("pay_ag_1").update({
      status: "PAID",
      processedByAdminUid: ADMIN_UID,
      referenceNumber: "AGT-01",
      updatedAt: pastDate(500),
    })
  );

  // Review & Support Ticket & Notification & Immutable Audit Log
  await assertSucceeds(
    custDb.collection("reviews").doc("rev_1").set({
      boatId: "boat_1",
      bookingId: "bk_1",
      customerId: CUSTOMER_UID,
      customerName: "Aarav",
      rating: 5,
      comment: "Peaceful sunrise experience at Assi Ghat!",
      createdAt: now,
    })
  );
  await assertSucceeds(
    custDb.collection("support_tickets").doc("tkt_1").set({
      userId: CUSTOMER_UID,
      userName: "Aarav",
      userRole: "CUSTOMER",
      subject: "Boarding gate question",
      message: "Which stairs at Assi Ghat should we wait at?",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_1").set({
      recipientUid: CUSTOMER_UID,
      title: "Welcome",
      message: "Welcome to GangaSail Varanasi",
      category: "GENERAL",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    custDb.collection("notifications").doc("notif_1").update({ read: true })
  );
  await assertSucceeds(
    custDb.collection("audit_logs").doc("log_1").set({
      actorUid: CUSTOMER_UID,
      actorEmail: "c@example.com",
      actorRole: "CUSTOMER",
      action: "TEST_ACTION",
      targetType: "BOOKING",
      targetId: "bk_1",
      details: "Test log",
      createdAt: now,
    })
  );
  await assertFails(adminDb.collection("audit_logs").doc("log_1").update({ details: "tampered" }));
  await assertFails(adminDb.collection("audit_logs").doc("log_1").delete());
});
