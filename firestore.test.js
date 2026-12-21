const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_deven_01";
const BOB_UID = "bob_deven_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write any DEVEN cloud collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("obsidian_notes").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("workspace_snapshots")
      .doc("snap_1")
      .set({
        userId: ALICE_UID,
        harmonyScorePercent: 100,
        alignedSubsystemsCount: 10,
        sha256DigestHex: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
        powerProfileName: "BALANCED_SMART",
        summaryFa: "همگام‌سازی کامل",
        summaryEn: "Full Omni-Sync",
        createdAt: ts,
        updatedAt: ts,
      })
  );
});

test("Owner can create, update, list, and delete workspace_snapshots with valid Kotlin-aligned payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const snapRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("workspace_snapshots")
    .doc("snap_latest");

  await assertSucceeds(
    snapRef.set({
      userId: ALICE_UID,
      harmonyScorePercent: 100,
      alignedSubsystemsCount: 10,
      sha256DigestHex: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
      powerProfileName: "TURBO_LOW_LATENCY",
      summaryFa: "همگام‌سازی ۱۰ زیرسیستم موفق",
      summaryEn: "10-subsystem Omni-Sync healthy",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workspace_snapshots").get()
  );

  await assertSucceeds(
    snapRef.update({
      harmonyScorePercent: 98,
      powerProfileName: "BATTERY_ECO_SAVER",
      updatedAt: updated,
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    snapRef.update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("workspace_snapshots")
      .doc("snap_bad")
      .set({
        id: "snap_bad",
        userId: ALICE_UID,
        harmonyScorePercent: 100,
        alignedSubsystemsCount: 10,
        sha256DigestHex: "abcdef1234567890",
        powerProfileName: "BALANCED_SMART",
        summaryFa: "ok",
        summaryEn: "ok",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    snapRef.update({
      harmonyScorePercent: 95,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(snapRef.delete());
});

test("Owner can CRUD obsidian_notes and steroids_sessions; cross-user access is blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const noteRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("obsidian_notes")
    .doc("note_omni_1");

  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      title: "Steroids Omni-Sync Digest",
      folder: "01_Unified_OmniSync",
      markdownBody: "# Unified Sync\nConnected to [[DEVEN-Core-Architecture]]",
      wikiLinks: ["[[DEVEN-Core-Architecture]]"],
      tags: ["#deven/omni-sync"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const sessionRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("steroids_sessions")
    .doc("session_active");

  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      masterGoalTitleFa: "بهینه‌سازی کامل معماری موبایل",
      masterGoalTitleEn: "Full Mobile Architecture Optimization",
      compactCapsuleDigest: "CAPSULE_V1: 10/10 aligned",
      activeAppChain: "Claude -> ChatGPT -> Gemini",
      completedStepsCount: 6,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read, list, update, or delete Alice's notes or steroids sessions
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("obsidian_notes").doc("note_omni_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("obsidian_notes").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("steroids_sessions")
      .doc("session_active")
      .update({ completedStepsCount: 99, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("obsidian_notes")
      .doc("note_omni_1")
      .delete()
  );
});

test("Owner can CRUD recorded_skills; invalid category, ghost fields, and cross-user access are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const updated = new Date(Date.now() - 1000);

  const skillRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("recorded_skills")
    .doc("skill_focus_phone_01");

  await assertSucceeds(
    skillRef.set({
      userId: ALICE_UID,
      slug: "focus-phone-control",
      titleFa: "حالت تمرکز و کنترل هوشمند گوشی",
      titleEn: "Smart Focus & Phone Control",
      descriptionFa: "تنظیم Wi-Fi، صدا و همگام‌سازی استروئید",
      descriptionEn: "Configure Wi-Fi, sound, and Steroids sync",
      category: "PHONE_CONTROL",
      voiceTriggerPhrase: "حالت تمرکز",
      skillMarkdown: "---\nname: focus-phone-control\n---\n# Smart Focus",
      stepsCount: 4,
      runsCount: 1,
      pinnedToWidget: true,
      scheduledEnabled: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recorded_skills").get()
  );

  await assertSucceeds(
    skillRef.update({
      runsCount: 2,
      scheduledEnabled: true,
      updatedAt: updated,
    })
  );

  // Reject mutating createdAt
  await assertFails(
    skillRef.update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject invalid category enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recorded_skills")
      .doc("skill_bad_cat")
      .set({
        userId: ALICE_UID,
        slug: "bad-cat",
        titleFa: "بد",
        titleEn: "Bad",
        descriptionFa: "",
        descriptionEn: "",
        category: "ROOT_HACK",
        voiceTriggerPhrase: "",
        skillMarkdown: "# Bad",
        stepsCount: 1,
        runsCount: 0,
        pinnedToWidget: false,
        scheduledEnabled: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user read/write blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("recorded_skills").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recorded_skills")
      .doc("skill_focus_phone_01")
      .delete()
  );

  await assertSucceeds(skillRef.delete());
});

test("Signed-in users can browse shared_skills, authors own publish/update/delete, and peers can only increment installsCount by +1", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const updated = new Date(Date.now() - 1000);

  // Unauthenticated read or create must fail
  await assertFails(unauthDb.collection("shared_skills").get());
  await assertFails(
    unauthDb.collection("shared_skills").doc("shared_vision_01").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      slug: "vision-inspect",
      titleFa: "بازرسی تصویر",
      titleEn: "Vision Inspect",
      descriptionFa: "تحلیل اسکرین‌شات",
      descriptionEn: "Analyze screenshot",
      category: "AI_WORKFLOW",
      voiceTriggerPhrase: "تحلیل عکس",
      skillMarkdown: "# Vision",
      stepsCount: 3,
      installsCount: 0,
      tags: ["vision"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice cannot forge Bob as authorUid or non-zero initial installsCount
  await assertFails(
    aliceDb.collection("shared_skills").doc("shared_forged").set({
      authorUid: BOB_UID,
      authorName: "Alice",
      slug: "forged",
      titleFa: "تقلبی",
      titleEn: "Forged",
      descriptionFa: "",
      descriptionEn: "",
      category: "HYBRID_OMNI",
      voiceTriggerPhrase: "",
      skillMarkdown: "# Forged",
      stepsCount: 2,
      installsCount: 0,
      tags: [],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("shared_skills").doc("shared_inflated").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      slug: "inflated",
      titleFa: "بادشده",
      titleEn: "Inflated",
      descriptionFa: "",
      descriptionEn: "",
      category: "HYBRID_OMNI",
      voiceTriggerPhrase: "",
      skillMarkdown: "# Inflated",
      stepsCount: 2,
      installsCount: 50,
      tags: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create by Alice
  const sharedRef = aliceDb.collection("shared_skills").doc("shared_vision_01");
  await assertSucceeds(
    sharedRef.set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      slug: "vision-ui-audit",
      titleFa: "بازرسی رابط کاربری با Gemini Vision",
      titleEn: "UI Audit with Gemini Vision",
      descriptionFa: "اسکرین‌شات را تحلیل و گزارش در Obsidian می‌سازد",
      descriptionEn: "Analyzes screenshot and saves Obsidian report",
      category: "AI_WORKFLOW",
      voiceTriggerPhrase: "بازرسی تصویر",
      skillMarkdown: "---\nname: vision-ui-audit\n---\n# UI Audit",
      stepsCount: 3,
      installsCount: 0,
      tags: ["vision", "obsidian"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can browse & read
  await assertSucceeds(bobDb.collection("shared_skills").get());
  await assertSucceeds(bobDb.collection("shared_skills").doc("shared_vision_01").get());

  // Bob can increment installsCount strictly by +1
  await assertSucceeds(
    bobDb.collection("shared_skills").doc("shared_vision_01").update({
      installsCount: 1,
      updatedAt: updated,
    })
  );

  // Bob cannot jump installsCount by +5 or hijack titleFa or delete Alice's skill
  await assertFails(
    bobDb.collection("shared_skills").doc("shared_vision_01").update({
      installsCount: 6,
      updatedAt: updated,
    })
  );
  await assertFails(
    bobDb.collection("shared_skills").doc("shared_vision_01").update({
      titleFa: "Hijacked",
      updatedAt: updated,
    })
  );
  await assertFails(
    bobDb.collection("shared_skills").doc("shared_vision_01").delete()
  );

  // Alice (author) can update metadata and delete
  await assertSucceeds(
    sharedRef.update({
      titleEn: "UI Audit Pro with Gemini Vision",
      updatedAt: updated,
    })
  );
  await assertSucceeds(sharedRef.delete());
});

test("Owner can CRUD chat_threads and projects; ghost fields, invalid status, and cross-user access are blocked", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const updated = new Date(Date.now() - 1000);

  // Unauthenticated access denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("chat_threads").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Valid chat_threads create, list & partial update mirroring DevenCloudSyncRepository.pushChatThread
  const threadRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("chat_threads")
    .doc("thread_main_01");

  await assertSucceeds(
    threadRef.set({
      userId: ALICE_UID,
      title: "گفتگوی معماری موج ۱۴",
      summaryPreview: "تحلیل زنده PDF و ساخت PR روی گیت‌هاب",
      recentMessages: ["U|14:01|فایل PDF را تحلیل کن", "A|14:02|خلاصه اجرایی آماده شد"],
      messageCount: 2,
      pinnedCount: 1,
      activeThread: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_threads").get()
  );
  await assertSucceeds(
    threadRef.update({
      messageCount: 3,
      summaryPreview: "به‌روزرسانی جدید گفتگو",
      updatedAt: updated,
    })
  );

  // Reject ghost field injection and immutable createdAt tampering on chat_threads
  await assertFails(
    threadRef.update({
      createdAt: updated,
      updatedAt: updated,
    })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chat_threads")
      .doc("thread_ghost")
      .set({
        id: "thread_ghost",
        userId: ALICE_UID,
        title: "Ghost",
        summaryPreview: "",
        recentMessages: [],
        messageCount: 0,
        pinnedCount: 0,
        activeThread: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid projects create, list & partial update mirroring DevenCloudSyncRepository.pushProject
  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_deven_w14");

  await assertSucceeds(
    projRef.set({
      userId: ALICE_UID,
      name: "DEVEN Wave 14 Release",
      description: "Multimodal PDF, AI Image Studio & GitHub API",
      status: "ACTIVE",
      taskSummaries: ["DONE|HIGH|PDF Multimodal", "OPEN|HIGH|Live GitHub PR"],
      completedTasksCount: 1,
      totalTasksCount: 2,
      progressPercent: 50,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertSucceeds(
    projRef.update({
      status: "COMPLETED",
      completedTasksCount: 2,
      progressPercent: 100,
      updatedAt: updated,
    })
  );

  // Reject invalid project status enum & out-of-range progressPercent
  await assertFails(
    projRef.update({
      status: "DELETED_BY_HACKER",
      updatedAt: updated,
    })
  );
  await assertFails(
    projRef.update({
      progressPercent: 150,
      updatedAt: updated,
    })
  );

  // Cross-user isolation: Bob cannot read, list, update, or delete Alice's threads or projects
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chat_threads").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chat_threads")
      .doc("thread_main_01")
      .update({ title: "Hijacked", updatedAt: updated })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_deven_w14")
      .delete()
  );

  await assertSucceeds(threadRef.delete());
  await assertSucceeds(projRef.delete());
});



