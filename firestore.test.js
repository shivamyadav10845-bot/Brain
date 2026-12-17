const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_01";
const BOB_UID = "bob_attacker_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function nowPast() {
  return new Date(Date.now() - 1000);
}

test("Unauthenticated user cannot read or write any Shivam AI collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("video_projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("automation_settings").doc("default").set({
      userId: ALICE_UID,
      autopilotEnabled: true,
      dailyPublishLimit: 3,
      preferredLanguage: "EN",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, create, or update Alice's documents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("connected_accounts").doc("yt_main").set({
      userId: ALICE_UID,
      platform: "YOUTUBE",
      accountHandle: "@shivamtech",
      displayName: "Shivam Tech",
      status: "CONNECTED",
      followerCount: 1200,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("connected_accounts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("connected_accounts").doc("yt_main").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("connected_accounts").doc("yt_main").update({
      status: "DISCONNECTED",
      updatedAt: nowPast(),
    })
  );
});

test("Owner profile rejects privilege escalation and ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Shivam",
      role: "SUPERADMIN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Shivam",
      role: "OWNER",
      isVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Shivam",
      email: "shivam@example.com",
      role: "OWNER",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("VideoProject create, partial update, @DocumentId rejection, and future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  // Reject if @DocumentId 'id' is injected into document body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("proj_bad").set({
      id: "proj_bad",
      userId: ALICE_UID,
      title: "AI Automation Tips",
      platform: "YOUTUBE",
      format: "SHORTS",
      language: "HINGLISH",
      scriptBody: "Stop wasting hours editing...",
      status: "SCRIPT_READY",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("proj_future").set({
      userId: ALICE_UID,
      title: "AI Automation Tips",
      platform: "YOUTUBE",
      format: "SHORTS",
      language: "HINGLISH",
      scriptBody: "Stop wasting hours editing...",
      status: "SCRIPT_READY",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "AI Automation Tips",
      platform: "YOUTUBE",
      format: "SHORTS",
      language: "HINGLISH",
      hashtags: ["#ai", "#shorts"],
      scriptBody: "Stop wasting hours editing...",
      aspectRatio: "9:16",
      status: "SCRIPT_READY",
      syntheticDisclosed: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("proj_1").update({
      status: "POLICY_APPROVED",
      policyScore: 95,
      updatedAt: nowPast(),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("proj_1").update({
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("PublishingJob terminal PUBLISHED lock and ActivityLog immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("publishing_queue").doc("job_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      platform: "YOUTUBE",
      title: "Daily AI Brief",
      scheduledTimeMillis: Date.now(),
      status: "QUEUED",
      retryCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("publishing_queue").doc("job_1").update({
      status: "PUBLISHED",
      remoteMediaId: "yt_vid_999",
      updatedAt: nowPast(),
    })
  );

  // Terminal state lock: once PUBLISHED, cannot update again
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("publishing_queue").doc("job_1").update({
      status: "CANCELLED",
      updatedAt: nowPast(),
    })
  );

  // ActivityLog: can create and mark read, cannot mutate message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").set({
      userId: ALICE_UID,
      category: "PUBLISH",
      severity: "SUCCESS",
      title: "Uploaded to YouTube",
      message: "Published video yt_vid_999",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").update({
      read: true,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").update({
      message: "Tampered log",
      updatedAt: nowPast(),
    })
  );
});

test("PolicyCheck is immutable once written; AiMemory, Comments, Analytics, Monetization, ApiConfig succeed for owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("policy_checks").doc("chk_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      platform: "YOUTUBE",
      passed: true,
      overallVerdict: "APPROVED",
      syntheticDisclosurePassed: true,
      checkedDateIso: "2026-12-16",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("policy_checks").doc("chk_1").update({
      passed: false,
      updatedAt: nowPast(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_memory").doc("mem_1").set({
      userId: ALICE_UID,
      memoryType: "TOPIC_OUTCOME",
      topic: "AI Productivity",
      platform: "YOUTUBE",
      outcomeScore: 88,
      summary: "Short 45s Hinglish explainer retained 74%",
      lessonLearned: "Keep hook under 3 seconds",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("comments").doc("cmt_1").set({
      userId: ALICE_UID,
      platform: "INSTAGRAM",
      authorName: "rahul_dev",
      commentText: "Bhai konsa tool use kiya?",
      languageDetected: "Hinglish",
      category: "QUESTION",
      riskLevel: "LOW",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("api_configs").doc("YOUTUBE_API").set({
      userId: ALICE_UID,
      provider: "YOUTUBE_API",
      configured: false,
      connected: false,
      permissionStatus: "Not configured",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("monetization_status").doc("YOUTUBE").set({
      userId: ALICE_UID,
      platform: "YOUTUBE",
      statusLabel: "NOT CONFIGURED",
      subscribersOrFollowers: 0,
      requiredFollowers: 1000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("analytics_snapshots").doc("snap_1").set({
      userId: ALICE_UID,
      platform: "YOUTUBE",
      periodLabel: "Last 28 Days",
      views: 0,
      source: "LOCAL_TRACKED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("EarningStream allows owner CRUD, supports ordered query, and blocks cross-user or invalid writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("earning_streams").doc("earn_1").set({
      userId: ALICE_UID,
      title: "Amazon AI Mic Affiliate",
      streamType: "AFFILIATE",
      platform: "YOUTUBE",
      actionUrl: "https://amazon.in/dp/example",
      ctaText: "Best budget creator mic link pinned below",
      loggedRevenueUsd: 25.5,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("earning_streams").orderBy("createdAt", "desc").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("earning_streams").doc("earn_1").update({
      status: "EARNING",
      loggedRevenueUsd: 65.0,
      updatedAt: nowPast(),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("earning_streams").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("earning_streams").doc("earn_bad").set({
      userId: ALICE_UID,
      title: "Invalid Stream",
      streamType: "LOTTERY",
      platform: "YOUTUBE",
      ctaText: "Try now",
      loggedRevenueUsd: -10,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("earning_streams").doc("earn_1").delete()
  );
});
