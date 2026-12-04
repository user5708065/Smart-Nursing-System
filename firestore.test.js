const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const CLIENT_UID = "client_001";
const NURSE1_UID = "nurse_001";
const NURSE2_UID = "nurse_002";
const SPOOF_UID = "spoof_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function futureDate(msOffset = 86400000) {
  return new Date(Date.now() + msOffset);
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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "newlibya79@gmail.com",
    email_verified: true,
  });
}

function spoofAdminContext() {
  return testEnv.authenticatedContext(SPOOF_UID, {
    email: "newlibya79@gmail.com",
    email_verified: false,
  });
}

function clientContext() {
  return testEnv.authenticatedContext(CLIENT_UID, {
    email: "client@example.com",
    email_verified: true,
  });
}

function nurseContext(uid = NURSE1_UID, email = "nurse1@example.com") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(CLIENT_UID).get());
  await assertFails(unauthDb.collection("service_requests").where("status", "==", "OPEN").get());
  await assertFails(unauthDb.collection("nurse_presence").where("online", "==", true).get());
  await assertFails(unauthDb.collection("subscription_payments").where("nurseId", "==", NURSE1_UID).get());
});

test("Email Spoofing & Self-Admin Escalation are rejected", async () => {
  const spoofDb = spoofAdminContext().firestore();
  const ts = pastDate();

  // Unverified matching admin email cannot read users list or claim ADMIN role
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("users").doc(SPOOF_UID).set({
      userId: SPOOF_UID,
      role: "ADMIN",
      email: "newlibya79@gmail.com",
      emailVerified: false,
      fullName: "Spoof User",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user cannot self-assign ADMIN role
  const clientDb = clientContext().firestore();
  await assertFails(
    clientDb.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      role: "ADMIN",
      email: "client@example.com",
      emailVerified: true,
      fullName: "Fake Admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Client registration requires fullName, exactAddress, primaryPhone, whatsappNumber and isolates PII", async () => {
  const clientDb = clientContext().firestore();
  const ts = pastDate();

  // Missing whatsappNumber -> fails
  await assertFails(
    clientDb.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      role: "CLIENT",
      email: "client@example.com",
      emailVerified: true,
      fullName: "أحمد محمد",
      exactAddress: "حي الأندلس، شارع 4، منزل 12",
      primaryPhone: "0912345678",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid client registration -> succeeds
  await assertSucceeds(
    clientDb.collection("users").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      role: "CLIENT",
      email: "client@example.com",
      emailVerified: true,
      fullName: "أحمد محمد علي",
      exactAddress: "حي الأندلس، شارع 4، منزل 12",
      primaryPhone: "0912345678",
      whatsappNumber: "0912345678",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost field shadow update -> fails
  await assertFails(
    clientDb.collection("users").doc(CLIENT_UID).update({
      fullName: "أحمد المعدل",
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Another user (nurse) cannot read client's /users/{clientId} PII document
  const nurseDb = nurseContext().firestore();
  await assertFails(nurseDb.collection("users").doc(CLIENT_UID).get());
});

test("Nurse registration enforces PENDING_PAYMENT, blocks self-activation and offline/expired online toggle, and allows Admin manual activation", async () => {
  const nurseDb = nurseContext().firestore();
  const adminDb = adminContext().firestore();
  const ts = pastDate();

  // Nurse cannot self-activate subscription on registration
  await assertFails(
    nurseDb.collection("users").doc(NURSE1_UID).set({
      userId: NURSE1_UID,
      role: "NURSE",
      email: "nurse1@example.com",
      emailVerified: true,
      fullName: "سارة التمريض",
      qualifications: "بكالوريوس تمريض عالي",
      experienceYears: 5,
      experienceSummary: "خبرة في العناية المركزة والتمريض المنزلي",
      serviceArea: "وسط المدينة والأندلس",
      subscriptionStatus: "ACTIVE",
      subscriptionPeriodDays: 30,
      online: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid initial nurse registration (PENDING_PAYMENT, online = false)
  await assertSucceeds(
    nurseDb.collection("users").doc(NURSE1_UID).set({
      userId: NURSE1_UID,
      role: "NURSE",
      email: "nurse1@example.com",
      emailVerified: true,
      fullName: "سارة التمريض",
      qualifications: "بكالوريوس تمريض عالي",
      experienceYears: 5,
      experienceSummary: "خبرة في العناية المركزة والتمريض المنزلي",
      serviceArea: "وسط المدينة والأندلس",
      subscriptionStatus: "PENDING_PAYMENT",
      subscriptionPeriodDays: 0,
      online: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Nurse cannot go online while PENDING_PAYMENT
  await assertFails(
    nurseDb.collection("users").doc(NURSE1_UID).update({
      online: true,
      updatedAt: pastDate(1000),
    })
  );

  // Nurse cannot modify their own subscriptionStatus
  await assertFails(
    nurseDb.collection("users").doc(NURSE1_UID).update({
      subscriptionStatus: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );

  // Nurse submits payment claim
  await assertSucceeds(
    nurseDb.collection("subscription_payments").doc("pay_001").set({
      nurseId: NURSE1_UID,
      nurseName: "سارة التمريض",
      nurseEmail: "nurse1@example.com",
      planLabel: "اشتراك شهري",
      requestedDays: 30,
      amountLabel: "150 د.ل",
      paymentMethod: "تحويل مصرفي",
      referenceNumber: "TXN-88412",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin manually verifies payment and activates subscription for 30 days
  await assertSucceeds(
    adminDb.collection("users").doc(NURSE1_UID).update({
      subscriptionStatus: "ACTIVE",
      subscriptionPeriodDays: 30,
      subscriptionEndsAt: futureDate(30 * 86400000),
      lastPaymentNote: "تم التحقق من إيصال TXN-88412",
      activatedByAdminId: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    adminDb.collection("subscription_payments").doc("pay_001").update({
      status: "CONFIRMED",
      adminNote: "تم التفعيل 30 يوماً",
      reviewedByAdminId: ADMIN_UID,
      reviewedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Now nurse CAN toggle online = true and publish presence
  await assertSucceeds(
    nurseDb.collection("users").doc(NURSE1_UID).update({
      online: true,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    nurseDb.collection("nurse_presence").doc(NURSE1_UID).set({
      nurseId: NURSE1_UID,
      displayName: "سارة التمريض",
      serviceArea: "وسط المدينة والأندلس",
      experienceYears: 5,
      online: true,
      subscriptionActive: true,
      subscriptionEndsAt: futureDate(30 * 86400000),
      updatedAt: pastDate(500),
    })
  );
});

test("Service request dispatch, race acceptance, and post-acceptance PII reveal work securely", async () => {
  const ts = pastDate(10000);
  // Seed: Client, Active Online Nurse 1, Offline/Expired Nurse 2
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(NURSE1_UID).set({
      userId: NURSE1_UID,
      role: "NURSE",
      email: "nurse1@example.com",
      emailVerified: true,
      fullName: "ممرض نشط",
      qualifications: "بكالوريوس تمريض",
      experienceYears: 4,
      experienceSummary: "رعاية منزلية",
      serviceArea: "حي الأندلس",
      subscriptionStatus: "ACTIVE",
      subscriptionPeriodDays: 30,
      subscriptionEndsAt: futureDate(86400000),
      online: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(NURSE2_UID).set({
      userId: NURSE2_UID,
      role: "NURSE",
      email: "nurse2@example.com",
      emailVerified: true,
      fullName: "ممرض منتهي",
      qualifications: "دبلوم تمريض",
      experienceYears: 2,
      experienceSummary: "تمريض عام",
      serviceArea: "حي الأندلس",
      subscriptionStatus: "EXPIRED",
      subscriptionPeriodDays: 30,
      subscriptionEndsAt: pastDate(5000),
      online: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const clientDb = clientContext().firestore();
  const nurse1Db = nurseContext(NURSE1_UID, "nurse1@example.com").firestore();
  const nurse2Db = nurseContext(NURSE2_UID, "nurse2@example.com").firestore();

  // Client creates request + private contact_details atomically via batch
  const reqRef = clientDb.collection("service_requests").doc("req_001");
  const contactRef = reqRef.collection("contact_details").doc("private");
  const batch = clientDb.batch();
  batch.set(reqRef, {
    clientId: CLIENT_UID,
    clientFirstName: "أحمد",
    serviceType: "تضميد جروح",
    areaDistrict: "حي الأندلس",
    urgency: "URGENT",
    notes: "تغيير ضماد ما بعد العملية",
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(contactRef, {
    clientId: CLIENT_UID,
    fullName: "أحمد محمد علي",
    exactAddress: "حي الأندلس، شارع 4، منزل 12",
    primaryPhone: "0912345678",
    whatsappNumber: "0912345678",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Before acceptance, NO nurse can read contact_details/private
  await assertFails(nurse1Db.collection("service_requests").doc("req_001").collection("contact_details").doc("private").get());
  await assertFails(nurse2Db.collection("service_requests").doc("req_001").collection("contact_details").doc("private").get());

  // Offline/expired Nurse 2 CANNOT accept the request
  await assertFails(
    nurse2Db.collection("service_requests").doc("req_001").update({
      status: "ACCEPTED",
      assignedNurseId: NURSE2_UID,
      assignedNurseName: "ممرض منتهي",
      assignedNurseArea: "حي الأندلس",
      acceptedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Active online Nurse 1 wins the race and accepts
  await assertSucceeds(
    nurse1Db.collection("service_requests").doc("req_001").update({
      status: "ACCEPTED",
      assignedNurseId: NURSE1_UID,
      assignedNurseName: "ممرض نشط",
      assignedNurseArea: "حي الأندلس",
      acceptedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Now Nurse 1 CAN read the client's exact address, primary phone, and WhatsApp!
  await assertSucceeds(
    nurse1Db.collection("service_requests").doc("req_001").collection("contact_details").doc("private").get()
  );

  // Nurse 2 STILL cannot read contact_details/private or overwrite assignedNurseId
  await assertFails(
    nurse2Db.collection("service_requests").doc("req_001").collection("contact_details").doc("private").get()
  );
  await assertFails(
    nurse2Db.collection("service_requests").doc("req_001").update({
      status: "ACCEPTED",
      assignedNurseId: NURSE2_UID,
      assignedNurseName: "ممرض منتهي",
      assignedNurseArea: "حي الأندلس",
      acceptedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Assigned Nurse 1 completes the visit, and terminal lock blocks further client/nurse mutations
  await assertSucceeds(
    nurse1Db.collection("service_requests").doc("req_001").update({
      status: "COMPLETED",
      completedAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    clientDb.collection("service_requests").doc("req_001").update({
      status: "CANCELLED",
      updatedAt: pastDate(100),
    })
  );
});

test("Client query alignment: scoped queries succeed while unfiltered list queries fail", async () => {
  const clientDb = clientContext().firestore();
  const nurseDb = nurseContext().firestore();

  await assertSucceeds(clientDb.collection("service_requests").where("clientId", "==", CLIENT_UID).get());
  await assertSucceeds(nurseDb.collection("service_requests").where("status", "==", "OPEN").get());
  await assertSucceeds(nurseDb.collection("service_requests").where("assignedNurseId", "==", NURSE1_UID).get());
  await assertSucceeds(
    clientDb.collection("nurse_presence").where("online", "==", true).where("subscriptionActive", "==", true).get()
  );
  await assertSucceeds(nurseDb.collection("subscription_payments").where("nurseId", "==", NURSE1_UID).get());

  // Unfiltered list queries by non-admins must fail
  await assertFails(clientDb.collection("service_requests").get());
  await assertFails(nurseDb.collection("users").get());
  await assertFails(nurseDb.collection("nurse_presence").get());
  await assertFails(nurseDb.collection("subscription_payments").get());
});
