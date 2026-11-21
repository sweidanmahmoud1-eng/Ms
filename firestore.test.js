const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "sweidanmahmoud1@gmail.com";
const MERCHANT_UID = "merchant_uid_002";
const MERCHANT_EMAIL = "merchant@msdelivery.jo";
const DRIVER_UID = "driver_uid_003";
const DRIVER_EMAIL = "driver@msdelivery.jo";
const OUTSIDER_UID = "outsider_uid_999";
const OUTSIDER_EMAIL = "outsider@example.com";
const WS_ID = "ms_delivery_hq";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function memberDocId(email) {
  return email.trim().toLowerCase();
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

function buildWorkspacePayload(overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    workspaceId: WS_ID,
    companyName: "MS Delivery",
    ownerUid: ADMIN_UID,
    ownerEmail: ADMIN_EMAIL,
    authorizedEmails: [ADMIN_EMAIL],
    commissionMode: "FIXED",
    defaultDeliveryFee: 3.5,
    defaultPickupCommission: 1.0,
    defaultDriverCommission: 2.0,
    pickupRatePercent: 25.0,
    deliveryRatePercent: 45.0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildOrderPayload(creatorUid, authorizedEmails, overrides = {}) {
  const now = new Date(Date.now() - 4000);
  return {
    workspaceId: WS_ID,
    ownerUid: ADMIN_UID,
    authorizedEmails,
    createdByUid: creatorUid,
    trackingCode: "MSD-1042",
    qrCode: "MSD-1042",
    qrVerified: false,
    importSource: "EXCEL_SHEET",
    importBatchId: "batch_01",
    merchantName: "متجر عمّان",
    merchantPhone: "0791234567",
    customerName: "يزيد الطراونة",
    customerPhone: "0789876543",
    governorate: "العاصمة عمّان",
    region: "خلدا / دابوق",
    address: "شارع الملك عبدالله الثاني",
    parcelDetails: "شحنة إكسسوارات",
    weightKg: 1.8,
    codAmount: 42.0,
    deliveryFee: 3.5,
    pickupCommission: 0.9,
    driverCommission: 1.8,
    status: "CREATED",
    pickupLat: 31.9634,
    pickupLng: 35.9080,
    dropoffLat: 31.9950,
    dropoffLng: 35.8380,
    currentLat: 31.9634,
    currentLng: 35.9080,
    codCollected: false,
    merchantSettled: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated and outsider users are strictly blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("workspaces").doc(WS_ID).set(buildWorkspacePayload());
    await db.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_1")
      .set(buildOrderPayload(ADMIN_UID, [ADMIN_EMAIL]));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("workspaces").doc(WS_ID).get());
  await assertFails(unauthDb.collection("workspaces").doc(WS_ID).collection("orders").get());

  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, {
    email: OUTSIDER_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(outsiderDb.collection("workspaces").doc(WS_ID).get());
  await assertFails(outsiderDb.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_1").get());
  await assertFails(outsiderDb.collection("workspaces").doc(WS_ID).collection("orders").get());
  const outsiderScopedSnap = await assertSucceeds(
    outsiderDb.collection("workspaces").doc(WS_ID).collection("orders")
      .where("authorizedEmails", "array-contains", OUTSIDER_EMAIL)
      .get()
  );
  if (!outsiderScopedSnap.empty) {
    throw new Error("Expected outsider scoped query to return 0 documents");
  }

  // Spoofed admin email with email_verified: false must fail
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofAdminDb.collection("workspaces").doc(WS_ID).get());
});

test("Admin grants permissions to Merchant & Driver; non-admin cannot escalate privileges", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin creates shared workspace
  await assertSucceeds(adminDb.collection("workspaces").doc(WS_ID).set(buildWorkspacePayload()));

  const now = new Date(Date.now() - 2000);
  // Admin grants MERCHANT permissions (no MANAGE_PERMISSIONS)
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).collection("members").doc(memberDocId(MERCHANT_EMAIL)).set({
      workspaceId: WS_ID,
      ownerUid: ADMIN_UID,
      authorizedEmails: [ADMIN_EMAIL, MERCHANT_EMAIL],
      memberEmail: MERCHANT_EMAIL,
      displayName: "سارة التاجرة",
      phone: "0790001112",
      role: "MERCHANT",
      permissions: ["CREATE_ORDERS", "IMPORT_EXCEL", "SCAN_QR"],
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin updates workspace authorizedEmails + custom pricing
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).update({
      authorizedEmails: [ADMIN_EMAIL, MERCHANT_EMAIL],
      defaultPickupCommission: 1.25,
      defaultDriverCommission: 2.25,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Merchant signs in and reads workspace + own membership
  const merchantDb = testEnv.authenticatedContext(MERCHANT_UID, {
    email: MERCHANT_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    merchantDb.collection("workspaces")
      .where("authorizedEmails", "array-contains", MERCHANT_EMAIL)
      .get()
  );

  // Merchant binds own UID on member record
  await assertSucceeds(
    merchantDb.collection("workspaces").doc(WS_ID).collection("members").doc(memberDocId(MERCHANT_EMAIL)).update({
      memberUid: MERCHANT_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Merchant CANNOT escalate own role or permissions!
  await assertFails(
    merchantDb.collection("workspaces").doc(WS_ID).collection("members").doc(memberDocId(MERCHANT_EMAIL)).update({
      role: "ADMIN",
      permissions: ["MANAGE_PERMISSIONS"],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Merchant CANNOT create new members
  await assertFails(
    merchantDb.collection("workspaces").doc(WS_ID).collection("members").doc(memberDocId(DRIVER_EMAIL)).set({
      workspaceId: WS_ID,
      ownerUid: ADMIN_UID,
      authorizedEmails: [ADMIN_EMAIL, DRIVER_EMAIL],
      memberEmail: DRIVER_EMAIL,
      displayName: "driver",
      phone: "0791111111",
      role: "DRIVER",
      permissions: ["DELIVER_ORDERS"],
      active: true,
      createdAt: new Date(Date.now() - 300),
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Excel order import + QR scan verification + two-stage delivery + custom accounting ledger", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const merchantDb = testEnv.authenticatedContext(MERCHANT_UID, {
    email: MERCHANT_EMAIL,
    email_verified: true,
  }).firestore();

  const authEmails = [ADMIN_EMAIL, MERCHANT_EMAIL];
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).set(buildWorkspacePayload({ authorizedEmails: authEmails }))
  );

  // Merchant imports Excel order with qrVerified = false
  const orderRef = merchantDb.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_excel_1");
  await assertSucceeds(orderRef.set(buildOrderPayload(MERCHANT_UID, authEmails)));

  // Reject ghost field on order
  await assertFails(
    merchantDb.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_bad")
      .set(buildOrderPayload(MERCHANT_UID, authEmails, { ghostFlag: true }))
  );

  // Merchant scans QR code -> sets qrVerified = true
  await assertSucceeds(
    orderRef.update({
      qrVerified: true,
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Admin edits custom commissions directly on order
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_excel_1").update({
      codAmount: 45.0,
      deliveryFee: 4.0,
      pickupCommission: 1.1,
      driverCommission: 2.1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Deliver order to terminal state DELIVERED
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_excel_1").update({
      status: "DELIVERED",
      codCollected: true,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Non-admin/merchant cannot revert DELIVERED status
  await assertFails(
    merchantDb.collection("workspaces").doc(WS_ID).collection("orders").doc("ord_excel_1").update({
      status: "CREATED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Custom accounting entry written by user
  const txNow = new Date(Date.now() - 1000);
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).collection("transactions").doc("tx_custom_1").set({
      workspaceId: WS_ID,
      ownerUid: ADMIN_UID,
      authorizedEmails: authEmails,
      type: "CUSTOM_ENTRY",
      customCategory: "بدل صيانة مركبات عمّان",
      amount: 35.5,
      direction: "OUTFLOW",
      partyName: "كراج البيادر",
      description: "تغيير زيت وفلاتر فان التوصيل",
      status: "SETTLED",
      createdByEmail: ADMIN_EMAIL,
      createdAt: txNow,
      updatedAt: txNow,
    })
  );

  // Authorized merchant can list orders filtered by authorizedEmails
  await assertSucceeds(
    merchantDb.collection("workspaces").doc(WS_ID).collection("orders")
      .where("authorizedEmails", "array-contains", MERCHANT_EMAIL)
      .get()
  );
});

test("Join request flow: outsider submits PENDING request, Admin approves", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("workspaces").doc(WS_ID).set(buildWorkspacePayload());
  });

  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, {
    email: OUTSIDER_EMAIL,
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    outsiderDb.collection("workspaces").doc(WS_ID).collection("joinRequests").doc(OUTSIDER_UID).set({
      workspaceId: WS_ID,
      requesterUid: OUTSIDER_UID,
      requesterEmail: OUTSIDER_EMAIL,
      displayName: "طارق المندوب",
      requestedRole: "DRIVER",
      note: "سائق منطقة إربد",
      status: "PENDING",
      authorizedEmails: [ADMIN_EMAIL, OUTSIDER_EMAIL],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot self-approve their own request
  await assertFails(
    outsiderDb.collection("workspaces").doc(WS_ID).collection("joinRequests").doc(OUTSIDER_UID).update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin approves request
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WS_ID).collection("joinRequests").doc(OUTSIDER_UID).update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("New non-admin user resolves session cleanly before HQ exists and can create own workspace", async () => {
  const userUid = "new_user_uid_555";
  const userEmailToken = "MahmoudAlSamyah@gmail.com";
  const userEmailLower = userEmailToken.toLowerCase();
  const userDb = testEnv.authenticatedContext(userUid, {
    email: userEmailToken,
    email_verified: true,
  }).firestore();

  // 1. Read own users doc (non-existent yet)
  await assertSucceeds(userDb.collection("users").doc(userUid).get());

  // 2. Query authorized workspaces via lowercase email
  const wsMatches = await assertSucceeds(
    userDb.collection("workspaces").where("authorizedEmails", "array-contains", userEmailLower).get()
  );
  if (!wsMatches.empty) throw new Error("Expected 0 matching workspaces");

  // 3. Create users profile doc
  const now = new Date(Date.now() - 3000);
  await assertSucceeds(
    userDb.collection("users").doc(userUid).set({
      userId: userUid,
      displayName: "Mahmoud",
      email: userEmailLower,
      activeWorkspaceId: WS_ID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Read own joinRequests doc when neither HQ nor joinRequest exists yet!
  await assertSucceeds(
    userDb.collection("workspaces").doc(WS_ID).collection("joinRequests").doc(userUid).get()
  );

  // 5. User submits join request
  await assertSucceeds(
    userDb.collection("workspaces").doc(WS_ID).collection("joinRequests").doc(userUid).set({
      workspaceId: WS_ID,
      requesterUid: userUid,
      requesterEmail: userEmailLower,
      displayName: "Mahmoud",
      requestedRole: "MERCHANT",
      note: "تاجر عمان",
      status: "PENDING",
      authorizedEmails: [ADMIN_EMAIL, userEmailLower],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 6. Or user creates own independent workspace ws_{uid}
  const ownWsId = `ws_${userUid}`;
  await assertSucceeds(userDb.collection("workspaces").doc(ownWsId).get());
  await assertSucceeds(
    userDb.collection("workspaces").doc(ownWsId).set(
      buildWorkspacePayload({
        workspaceId: ownWsId,
        ownerUid: userUid,
        ownerEmail: userEmailLower,
        authorizedEmails: [userEmailLower],
      })
    )
  );
  await assertSucceeds(
    userDb.collection("workspaces").doc(ownWsId).collection("members").doc(userEmailLower).get()
  );
  await assertSucceeds(
    userDb.collection("workspaces").doc(ownWsId).collection("members").doc(userEmailLower).set({
      workspaceId: ownWsId,
      ownerUid: userUid,
      authorizedEmails: [userEmailLower],
      memberEmail: userEmailLower,
      memberUid: userUid,
      displayName: "Mahmoud",
      phone: "0790000000",
      role: "ADMIN",
      permissions: ["VIEW_DASHBOARD", "MANAGE_PERMISSIONS"],
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
