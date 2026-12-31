const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

// --- 1. UNAUTHENTICATED DENIAL ---

test("Unauthenticated user cannot read or write any Jarvis user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("plans").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("approvals").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      title: "Language",
      content: "Prefers Bengali",
      category: "PREFERENCE",
      source: "USER",
      pinned: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

// --- 2. USER PROFILE ---

test("Owner can create and update user profile; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "en",
      ttsAutoSpeak: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "bn",
      ttsAutoSpeak: false,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/update must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Shadow/ghost field injection must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt change must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
});

// --- 3. CHAT MESSAGES ---

test("Owner can create, list, and delete messages; invalid roles or @DocumentId 'id' key fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      role: "USER",
      content: "আমার কাজের পরিকল্পনা তৈরি করো",
      language: "bn",
      inputSource: "VOICE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").orderBy("createdAt", "asc").get()
  );

  // Cross-user list must fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("messages").get()
  );

  // Reject embedded 'id' field (would conflict with @DocumentId)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      id: "msg_2",
      role: "ASSISTANT",
      content: "Invalid payload",
      language: "en",
      inputSource: "AGENT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_3").set({
      role: "USER",
      content: "Future",
      language: "en",
      inputSource: "TEXT",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// --- 4. PERSONAL MEMORIES ---

test("Owner can CRUD personal memories; source immutability and bounds enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      title: "Morning routine",
      content: "Starts study at 7:00 AM daily",
      category: "ROUTINE",
      source: "USER",
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").update({
      pinned: false,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot mutate source
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").update({
      source: "AGENT_APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user delete must fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete()
  );
});

// --- 5. AUTONOMOUS TASK PLANS & TERMINAL STATE LOCKING ---

test("Task plans enforce step bounds, progress tracking, and terminal COMPLETED locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  const validStep = {
    stepId: "step_1",
    orderIndex: 0,
    title: "Save study preference",
    description: "Store user schedule in personal memory",
    toolName: "save_memory",
    riskLevel: "LOW",
    requiresApproval: false,
    status: "PENDING",
    retryCount: 0,
    maxRetries: 2,
    verificationNote: "",
    outcomeReport: "",
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").set({
      goal: "Organize weekly study schedule",
      summary: "Break down weekly study goals and save to personal memory.",
      language: "en",
      status: "DRAFT",
      completedSteps: 0,
      totalSteps: 1,
      steps: [validStep],
      outcomeSummary: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Advance to COMPLETED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").update({
      status: "COMPLETED",
      completedSteps: 1,
      steps: [{ ...validStep, status: "VERIFIED_SUCCESS", outcomeReport: "Saved memory." }],
      outcomeSummary: "1 of 1 steps verified.",
      updatedAt: pastDate(2000),
    })
  );

  // Terminal state locking: COMPLETED plan cannot be updated further
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(500),
    })
  );
});

// --- 6. EXPLICIT APPROVAL REQUESTS & SAFETY GATES ---

test("Approval requests start PENDING, allow explicit APPROVED/DENIED, and lock DENIED terminal state", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Creating an already-APPROVED request directly must FAIL (cannot bypass user approval!)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_bypass").set({
      actionTitle: "Send payment",
      actionDescription: "Pay electricity bill",
      toolName: "process_payment",
      category: "PAYMENT",
      riskLevel: "CRITICAL",
      parametersSummary: "Amount: $50",
      rationale: "User asked to pay bill",
      toolAvailable: false,
      status: "APPROVED",
      decisionNote: "",
      executionResult: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid PENDING request creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_1").set({
      actionTitle: "Send message to Team",
      actionDescription: "Send status update message to project team",
      toolName: "send_message",
      category: "MESSAGING",
      riskLevel: "HIGH",
      parametersSummary: "Recipient: Project Team",
      rationale: "Requested in task plan",
      toolAvailable: false,
      status: "PENDING",
      decisionNote: "",
      executionResult: "",
      linkedPlanId: "plan_1",
      linkedStepId: "step_2",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Explicit approval succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_1").update({
      status: "APPROVED",
      decisionNote: "Approved by user",
      executionResult: "Connector not connected in v1; message was not sent.",
      updatedAt: pastDate(2000),
    })
  );

  // Updating honest executionResult on APPROVED request succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_1").update({
      executionResult: "Verified: Messaging connector unavailable in v1. Action not executed.",
      updatedAt: pastDate(1000),
    })
  );

  // Create second request and DENY it -> terminal state locked
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_2").set({
      actionTitle: "Delete local archive",
      actionDescription: "Delete old backup files",
      toolName: "delete_file",
      category: "FILE_SYSTEM",
      riskLevel: "CRITICAL",
      parametersSummary: "Target: backups/",
      rationale: "Cleanup request",
      toolAvailable: false,
      status: "PENDING",
      decisionNote: "",
      executionResult: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_2").update({
      status: "DENIED",
      decisionNote: "Keep backups",
      executionResult: "Denied by user. Action cancelled.",
      updatedAt: pastDate(1500),
    })
  );

  // DENIED request cannot be flipped to APPROVED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("appr_2").update({
      status: "APPROVED",
      decisionNote: "Override",
      executionResult: "",
      updatedAt: pastDate(500),
    })
  );
});

// --- 7. TODAY'S EVENTS & REMINDERS ---

test("Owner can CRUD events and reminders; cross-user access and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").set({
      title: "Team meeting",
      timeLabel: "2:00 PM",
      dateKey: "2026-12-09",
      notes: "Sync roadmap",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("events").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      title: "Review architecture notes",
      timeLabel: "6:00 PM",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      completed: true,
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").delete()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("evt_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").delete()
  );
});

// --- 8. RC AUTONOMOUS ECOSYSTEM COLLECTIONS ---

test("Owner can CRUD execution_logs, video_projects, research_reports, code_projects, and custom_tools; cross-user and insecure URLs fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Extended memory category (WORKFLOW)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_wf").set({
      title: "Weekly YouTube Pipeline",
      content: "Research -> Script -> Storyboard -> Render",
      category: "WORKFLOW",
      source: "USER",
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Execution Log (immutable update)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("execution_logs").doc("log_1").set({
      missionId: "plan_1",
      agentId: "research_agent",
      agentName: "Research Agent",
      toolName: "google_search_research",
      level: "SUCCESS",
      message: "Verified 4 sources via Google Search grounding.",
      verified: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("execution_logs").doc("log_1").update({
      message: "Tampered",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("execution_logs").get());

  // Video Project create & stage progress update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("vid_1").set({
      topic: "Quantum Computing Explained",
      format: "YOUTUBE_LONG",
      aspectRatio: "16:9",
      durationSeconds: 60,
      language: "en",
      stageIndex: 1,
      status: "RUNNING",
      nicheResearch: "",
      trendingAngles: "",
      competitorNotes: "",
      selectedTopicReason: "",
      title: "",
      thumbnailPrompt: "",
      script: "",
      scenes: [],
      qaReport: "",
      localVideoPath: "",
      localThumbnailPath: "",
      errorNote: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("video_projects").doc("vid_1").update({
      stageIndex: 14,
      status: "COMPLETED",
      title: "Quantum Computing in 60 Seconds",
      qaReport: "All 14 stages verified.",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("video_projects").get());

  // Research Report
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("research_reports").doc("res_1").set({
      query: "Latest Android AI trends",
      mode: "TRENDS",
      language: "en",
      summary: "Grounded overview of Android AI.",
      keyFindings: "1. On-device AI adoption grows.",
      competitorAnalysis: "Key apps focus on multimodal workflows.",
      searchQueries: ["Android AI trends 2026"],
      sources: [{ title: "Android Developers", url: "https://developer.android.com" }],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("research_reports").get());

  // Code Project
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("code_projects").doc("code_1").set({
      name: "RC Portfolio Site",
      platform: "WEB",
      prompt: "Build a dark blue landing page",
      summary: "Responsive HTML/CSS/JS site",
      files: [{ path: "index.html", language: "html", content: "<h1>RC</h1>" }],
      testPlan: "Check layout and mobile breakpoints.",
      debugNotes: "",
      status: "READY",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("code_projects").get());

  // Custom Tool (HTTPS enforced!)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_tools").doc("tool_http").set({
      name: "insecure_hook",
      displayName: "Insecure Hook",
      description: "Must reject plain HTTP",
      endpointUrl: "http://example.com/hook",
      httpMethod: "POST",
      inputSchemaJson: "{}",
      outputSchemaJson: "{}",
      permissionNote: "Approval required",
      requiresApproval: true,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_tools").doc("tool_https").set({
      name: "notion_sync",
      displayName: "Notion Webhook",
      description: "Sync notes to HTTPS endpoint",
      endpointUrl: "https://api.example.com/webhook",
      httpMethod: "POST",
      inputSchemaJson: "{\"title\":\"string\"}",
      outputSchemaJson: "{\"ok\":\"boolean\"}",
      permissionNote: "Requires explicit approval",
      requiresApproval: true,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("custom_tools").get());
});

