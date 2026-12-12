const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_parent_123";
const BOB_UID = "bob_other_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    childName: "Aarav",
    parentName: "Parent Admin",
    email: "parent@example.com",
    roleMode: "PARENT",
    pinHash: "",
    wallpaperPreset: "SUNRISE_PEAK",
    motivationalQuote: "Breathe deeply. Great focus builds great futures.",
    scrollLockEnabled: true,
    adultFilterEnabled: true,
    schoolModeEnabled: false,
    schoolStartMinutes: 480,
    schoolEndMinutes: 900,
    remoteLockActive: false,
    mirroringActive: false,
    autoMirrorOnSensitive: true,
    autoRemoteLockOnSensitive: true,
    discreetModeEnabled: false,
    backgroundGuardEnabled: true,
    uninstallGuardEnabled: true,
    createdAt: ts,
    updatedAt: ts,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any FocusWall collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("app_rules").get());
});

test("Owner can create and partially update profile; ghost fields and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      remoteLockActive: true,
      wallpaperPreset: "ZEN_GARDEN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      schoolModeEnabled: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access is denied across profile and all subcollections", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, created));
    await adminDb.collection("users").doc(BOB_UID).collection("app_rules").doc("rule_1").set({
      userId: BOB_UID,
      packageName: "com.google.android.youtube",
      appName: "YouTube",
      ruleType: "DAILY_LIMIT",
      dailyLimitMinutes: 30,
      usedMinutesToday: 12,
      scheduleStartMinutes: 480,
      scheduleEndMinutes: 1080,
      daysMask: 127,
      enabled: true,
      schoolBlocked: true,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("app_rules").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("app_rules").doc("rule_1").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can CRUD app_rules, blocked_sites, blocked_keywords, timetables, activity_logs, and backups", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_rules").doc("rule_yt").set({
      userId: ALICE_UID,
      packageName: "com.google.android.youtube",
      appName: "YouTube",
      ruleType: "DAILY_LIMIT",
      dailyLimitMinutes: 45,
      usedMinutesToday: 10,
      scheduleStartMinutes: 540,
      scheduleEndMinutes: 1020,
      daysMask: 31,
      enabled: true,
      schoolBlocked: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject payload with @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_rules").doc("rule_bad").set({
      id: "rule_bad",
      userId: ALICE_UID,
      packageName: "com.instagram.android",
      appName: "Instagram",
      ruleType: "ALWAYS",
      dailyLimitMinutes: 0,
      usedMinutesToday: 0,
      scheduleStartMinutes: 0,
      scheduleEndMinutes: 0,
      daysMask: 127,
      enabled: true,
      schoolBlocked: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked_sites").doc("site_1").set({
      userId: ALICE_UID,
      domain: "shorts.youtube.com",
      category: "SHORTS",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked_keywords").doc("kw_1").set({
      userId: ALICE_UID,
      keyword: "gambling",
      severity: "MIRROR_AND_LOCK",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("timetables").doc("tt_school").set({
      userId: ALICE_UID,
      title: "School Hours",
      modeTag: "SCHOOL",
      startMinutes: 480,
      endMinutes: 900,
      daysMask: 31,
      blockAllSocial: true,
      blockBrowsers: false,
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").set({
      userId: ALICE_UID,
      dateKey: "2026-12-11",
      entryType: "SENSITIVE_ALERT",
      targetName: "gambling",
      packageName: "com.android.chrome",
      durationMinutes: 0,
      countValue: 1,
      detailNote: "Keyword detected in browser; remote lock triggered",
      triggeredMirroring: true,
      triggeredRemoteLock: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("bk_1").set({
      userId: ALICE_UID,
      label: "Evening Snapshot",
      payloadJson: "{\"rules\":1}",
      ruleCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_rules").get()
  );
});
