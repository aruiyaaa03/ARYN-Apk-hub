const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const USER_A = "user_alice_123";
const USER_B = "user_bob_456";
const ADMIN_EMAIL = "aruiyaaa03@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 90 * 24 * 60 * 60 * 1000) {
  return new Date(Date.now() + msAhead);
}

function validAppPayload(developerId, status = "draft") {
  const now = pastDate();
  return {
    developerId,
    developerName: "Alice Dev",
    developerUsername: "alicedev",
    name: "ARYN Notes",
    slug: "aryn-notes",
    shortDescription: "Encrypted cross-platform markdown notes app.",
    fullDescription: "ARYN Notes syncs markdown documents securely across Android, Windows, macOS, and Linux.",
    category: "Productivity",
    supportedPlatforms: ["android", "windows"],
    pricingType: "paid",
    priceBdt: 1000,
    currency: "BDT",
    status,
    currentVersion: "1.0.0",
    architecture: "arm64-v8a",
    packageFormat: ".apk",
    fileClassification: "installable_app",
    fileSizeMb: 24.5,
    minOsVersion: "Android 8.0+",
    downloadCount: 0,
    ratingAvg: 0.0,
    ratingCount: 0,
    verified: false,
    featured: false,
    createdAt: now,
    updatedAt: now,
  };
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("applications").where("status", "==", "published").get());
  await assertFails(db.collection("users").doc(USER_A).get());
  await assertFails(db.collection("platform_settings").doc("marketplace").get());
});

test("User profile isolation and anti-role-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(USER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(USER_B, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Valid create as role=user
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A).set({
      userId: USER_A,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      accountStatus: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot self-assign admin role on create
  await assertFails(
    bobDb.collection("users").doc(USER_B).set({
      userId: USER_B,
      displayName: "Bob",
      email: "bob@example.com",
      role: "admin",
      accountStatus: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot read another user's private profile (PII isolation)
  await assertFails(bobDb.collection("users").doc(USER_A).get());

  // Cannot escalate own role on update
  await assertFails(
    aliceDb.collection("users").doc(USER_A).update({
      role: "developer",
      updatedAt: pastDate(1000),
    })
  );

  // Allowed partial update on displayName
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A).update({
      displayName: "Alice Updated",
      updatedAt: pastDate(1000),
    })
  );
});

test("Spoofed unverified admin email is rejected", async () => {
  const fakeAdminDb = testEnv
    .authenticatedContext("fake_admin", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    fakeAdminDb.collection("platform_settings").doc("marketplace").set({
      commissionPercent: 5.0,
      quarterlyPriceBdt: 200,
      quarterlyDurationDays: 90,
      lifetimePriceBdt: 799,
      nagadPrimary: "+8801300530335",
      nagadSecondary: "+8801408283592",
      upayNumber: "+8801300530335",
      bkashEnabled: false,
      rocketEnabled: false,
      membershipInstructions: "Send money",
      purchaseInstructions: "Send money",
      updatedAt: pastDate(),
    })
  );
});

test("Verified admin can manage settings, memberships, and apps", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = pastDate();

  await assertSucceeds(
    adminDb.collection("platform_settings").doc("marketplace").set({
      commissionPercent: 5.0,
      quarterlyPriceBdt: 200,
      quarterlyDurationDays: 90,
      lifetimePriceBdt: 799,
      nagadPrimary: "+8801300530335",
      nagadSecondary: "+8801408283592",
      upayNumber: "+8801300530335",
      rocketNumber: "",
      rocketEnabled: false,
      bkashNumber: "",
      bkashEnabled: false,
      membershipInstructions: "Nagad/Upay only",
      purchaseInstructions: "Nagad/Upay only",
      allowedFormats: [".apk", ".exe"],
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("developer_subscriptions").doc(USER_A).set({
      userId: USER_A,
      displayName: "Alice",
      planType: "quarterly",
      status: "active",
      pricePaidBdt: 200,
      lifetimeMember: false,
      startedAt: now,
      expiresAt: futureDate(),
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Pending membership payments never grant developer permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(USER_A).firestore();
  const now = pastDate();

  // Alice can submit pending membership payment
  await assertSucceeds(
    aliceDb.collection("membership_payments").doc("pay_1").set({
      userId: USER_A,
      userDisplayName: "Alice",
      userEmail: "alice@example.com",
      planType: "quarterly",
      amountBdt: 200,
      paymentMethod: "nagad",
      recipientNumber: "+8801300530335",
      senderNumber: "01711111111",
      transactionId: "TXN998877",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice CANNOT approve her own payment
  await assertFails(
    aliceDb.collection("membership_payments").doc("pay_1").update({
      status: "approved",
      updatedAt: pastDate(500),
    })
  );

  // Alice CANNOT self-activate developer subscription
  await assertFails(
    aliceDb.collection("developer_subscriptions").doc(USER_A).set({
      userId: USER_A,
      displayName: "Alice",
      planType: "lifetime",
      status: "active",
      pricePaidBdt: 799,
      lifetimeMember: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice CANNOT create app without active subscription
  await assertFails(
    aliceDb.collection("applications").doc("app_1").set(validAppPayload(USER_A, "draft"))
  );
});

test("Active member can submit draft/review app; expired member is blocked; cannot self-publish", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    const now = pastDate();
    await admin.collection("developer_subscriptions").doc(USER_A).set({
      userId: USER_A,
      displayName: "Alice",
      planType: "quarterly",
      status: "active",
      pricePaidBdt: 200,
      lifetimeMember: false,
      startedAt: now,
      expiresAt: futureDate(),
      createdAt: now,
      updatedAt: now,
    });
    await admin.collection("developer_subscriptions").doc(USER_B).set({
      userId: USER_B,
      displayName: "Bob",
      planType: "quarterly",
      status: "active",
      pricePaidBdt: 200,
      lifetimeMember: false,
      startedAt: pastDate(100 * 86400000),
      expiresAt: pastDate(10 * 86400000), // Expired 10 days ago!
      createdAt: pastDate(100 * 86400000),
      updatedAt: pastDate(100 * 86400000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(USER_A).firestore();
  const bobDb = testEnv.authenticatedContext(USER_B).firestore();

  // Active Alice can create draft
  await assertSucceeds(aliceDb.collection("applications").doc("app_alice").set(validAppPayload(USER_A, "draft")));

  // Active Alice CANNOT self-publish
  await assertFails(aliceDb.collection("applications").doc("app_alice_pub").set(validAppPayload(USER_A, "published")));

  // Expired Bob is BLOCKED from creating new app
  await assertFails(bobDb.collection("applications").doc("app_bob").set(validAppPayload(USER_B, "draft")));

  // Bob CANNOT edit Alice's app
  await assertFails(bobDb.collection("applications").doc("app_alice").update({
    name: "Hijacked",
    updatedAt: pastDate(1000),
  }));
});

test("Published apps list query aligns with rules; unfiltered fails; downloadCount +1 works", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("applications").doc("pub_app").set(validAppPayload(USER_A, "published"));
  });

  const bobDb = testEnv.authenticatedContext(USER_B).firestore();

  // Filtered query matching rule succeeds
  await assertSucceeds(bobDb.collection("applications").where("status", "==", "published").get());

  // Unfiltered query on top-level collection fails
  await assertFails(bobDb.collection("applications").get());

  // Increment downloadCount by +1 on published app succeeds
  await assertSucceeds(
    bobDb.collection("applications").doc("pub_app").update({
      downloadCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Tampering downloadCount by +100 fails
  await assertFails(
    bobDb.collection("applications").doc("pub_app").update({
      downloadCount: 101,
      updatedAt: pastDate(500),
    })
  );
});

test("Purchases enforce 5% commission snapshot immutability and admin-only verification", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("applications").doc("paid_app").set(validAppPayload(USER_A, "published"));
  });

  const bobDb = testEnv.authenticatedContext(USER_B).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate();

  await assertSucceeds(
    bobDb.collection("purchases").doc(`${USER_B}_paid_app`).set({
      userId: USER_B,
      userEmail: "bob@example.com",
      userDisplayName: "Bob",
      applicationId: "paid_app",
      applicationName: "ARYN Notes",
      developerId: USER_A,
      paymentMethod: "nagad",
      recipientNumber: "+8801300530335",
      senderNumber: "01811111111",
      transactionId: "TRX554433",
      grossAmountBdt: 1000,
      commissionRatePercent: 5.0,
      commissionAmountBdt: 50,
      developerNetBdt: 950,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot self-verify
  await assertFails(
    bobDb.collection("purchases").doc(`${USER_B}_paid_app`).update({
      status: "verified",
      updatedAt: pastDate(500),
    })
  );

  // Admin can verify (without mutating snapshotted commission values)
  await assertSucceeds(
    adminDb.collection("purchases").doc(`${USER_B}_paid_app`).update({
      status: "verified",
      verifiedAt: pastDate(500),
      adminNotes: "Matched Nagad TrxID",
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock prevents re-updating verified purchase
  await assertFails(
    adminDb.collection("purchases").doc(`${USER_B}_paid_app`).update({
      status: "rejected",
      updatedAt: pastDate(100),
    })
  );
});

test("User subcollections downloads and notifications allow owner access without cross-user leaks", async () => {
  const aliceDb = testEnv.authenticatedContext(USER_A).firestore();
  const bobDb = testEnv.authenticatedContext(USER_B).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A).collection("downloads").doc("dl_1").set({
      applicationId: "app_1",
      applicationName: "ARYN Notes",
      platform: "android",
      versionName: "1.0.0",
      packageFormat: ".apk",
      fileSizeMb: 24.5,
      downloadedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(USER_A).collection("downloads").get());
  await assertFails(bobDb.collection("users").doc(USER_A).collection("downloads").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(USER_A).collection("notifications").doc("n_1").set({
      title: "Welcome",
      body: "Account created",
      type: "system",
      readState: false,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(USER_A).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(USER_A).collection("notifications").get());
});

test("Wishlist owner isolation and app_reports moderation permissions", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("applications").doc("pub_app_2").set(validAppPayload(USER_A, "published"));
  });

  const aliceDb = testEnv.authenticatedContext(USER_A).firestore();
  const bobDb = testEnv.authenticatedContext(USER_B).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate();

  // Wishlist: owner can add/list/delete; other users blocked
  await assertSucceeds(
    bobDb.collection("users").doc(USER_B).collection("wishlist").doc("pub_app_2").set({
      applicationId: "pub_app_2",
      applicationName: "ARYN Notes",
      category: "Productivity",
      pricingType: "paid",
      priceBdt: 1000,
      savedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("users").doc(USER_B).collection("wishlist").get());
  await assertFails(aliceDb.collection("users").doc(USER_B).collection("wishlist").get());
  await assertFails(
    aliceDb.collection("users").doc(USER_B).collection("wishlist").doc("pub_app_2").delete()
  );

  // App Reports: signed-in user can submit; non-admin cannot read others' or update status
  await assertSucceeds(
    bobDb.collection("app_reports").doc("rep_1").set({
      applicationId: "pub_app_2",
      applicationName: "ARYN Notes",
      reporterUid: USER_B,
      reason: "broken_download",
      details: "Download link returned HTTP 404.",
      status: "open",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("app_reports").doc("rep_1").get());
  await assertFails(
    bobDb.collection("app_reports").doc("rep_1").update({
      status: "resolved",
      updatedAt: pastDate(500),
    })
  );

  // Verified admin can list and resolve report
  await assertSucceeds(adminDb.collection("app_reports").get());
  await assertSucceeds(
    adminDb.collection("app_reports").doc("rep_1").update({
      status: "resolved",
      adminNotes: "Removed broken build.",
      updatedAt: pastDate(500),
    })
  );
});

test("App iconKey accepts safe base64 raster logos and rejects SVG or oversized garbage", async () => {
  const adminDb = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();

  const validLogo = "data:image/webp;base64," + "A".repeat(120);
  const badSvg = "data:image/svg+xml;base64," + "A".repeat(120);
  const tooLarge = "data:image/png;base64," + "A".repeat(81000);

  await assertSucceeds(
    adminDb.collection("applications").doc("logo_ok").set({
      ...validAppPayload("admin_1", "published"),
      iconKey: validLogo,
    })
  );
  await assertFails(
    adminDb.collection("applications").doc("logo_svg").set({
      ...validAppPayload("admin_1", "published"),
      iconKey: badSvg,
    })
  );
  await assertFails(
    adminDb.collection("applications").doc("logo_huge").set({
      ...validAppPayload("admin_1", "published"),
      iconKey: tooLarge,
    })
  );
});
