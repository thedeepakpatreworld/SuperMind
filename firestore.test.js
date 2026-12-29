const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_dev_123";
const BOB = "bob_dev_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across all 8 collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const base = unauth.collection("users").doc(ALICE);
  await assertFails(base.get());
  for (const col of [
    "projects",
    "conversations",
    "messages",
    "agent_tasks",
    "skills",
    "model_settings",
    "project_versions",
  ]) {
    await assertFails(base.collection(col).get());
  }
});

test("users: owner profile & preferences CRUD works; cross-user & ghost fields rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice Dev",
      email: "alice@example.com",
      bio: "Hybrid AI engineer",
      preferredRole: "ARCHITECT",
      editorFontSizeSp: 14,
      showLineNumbers: true,
      autoAnalyzeOnSave: true,
      streamResponses: true,
      autoScrollTerminal: true,
      cloudAutoSync: true,
      compactCards: false,
      localPcHostLabel: "Studio PC",
      enabledAgentRoles: "ARCHITECT,CODER,DEBUGGER,TESTER,REVIEWER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE).update({
      editorFontSizeSp: 16,
      cloudAutoSync: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bob.collection("users").doc(ALICE).get());
  await assertFails(alice.collection("users").doc(ALICE).update({ editorFontSizeSp: 99, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(alice.collection("users").doc(ALICE).update({ isAdmin: true, updatedAt: new Date(Date.now() - 500) }));
});

test("projects & project_versions: storage metadata CRUD and immutable version history", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("projects").doc("proj_1").set({
      userId: ALICE,
      projectKey: "proj_1",
      name: "DevMind Studio",
      description: "Autonomous Android IDE",
      projectType: "ANDROID_APP",
      stack: "Kotlin + Compose",
      architectureSummary: "MVVM + Clean",
      fileCount: 8,
      versionCount: 1,
      offlineCached: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("project_versions").doc("ver_1").set({
      userId: ALICE,
      projectId: "proj_1",
      versionNumber: 1,
      summary: "Initial scaffold",
      fileCount: 8,
      changeSource: "Architect",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Versions are immutable
  await assertFails(
    alice.collection("users").doc(ALICE).collection("project_versions").doc("ver_1").update({
      summary: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE).collection("projects").get());
  await assertFails(bob.collection("users").doc(ALICE).collection("project_versions").get());
});

test("conversations & messages: owner chat history CRUD; messages are immutable", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("conversations").doc("conv_1").set({
      userId: ALICE,
      projectId: "proj_1",
      title: "Architecture Chat",
      defaultAgentRole: "ARCHITECT",
      messageCount: 1,
      lastMessagePreview: "Design clean MVVM",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("messages").doc("msg_1").set({
      userId: ALICE,
      conversationId: "conv_1",
      projectId: "proj_1",
      role: "user",
      agentRole: "ARCHITECT",
      providerUsed: "User",
      content: "Design clean MVVM",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE).collection("messages").doc("msg_1").update({
      content: "Edited history",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("agent_tasks, skills, model_settings: validation blocks secrets and bad statuses", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("agent_tasks").doc("task_1").set({
      userId: ALICE,
      projectId: "proj_1",
      agentRole: "CODER",
      title: "Generate repository",
      status: "DONE",
      detail: "6 files saved",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE).collection("agent_tasks").doc("task_bad").set({
      userId: ALICE,
      projectId: "proj_1",
      agentRole: "CODER",
      title: "Bad status",
      status: "UNKNOWN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("skills").doc("skill_1").set({
      userId: ALICE,
      name: "Compose M3",
      category: "Android",
      description: "Strict M3 patterns",
      instructions: "Always use 48dp touch targets.",
      enabled: true,
      builtIn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("model_settings").doc("gemini_primary").set({
      userId: ALICE,
      providerType: "FIREBASE_GEMINI",
      displayName: "Gemini 4 Hydrogen",
      endpointUrl: "",
      modelName: "gemini-4-hydrogen",
      active: true,
      lastStatus: "Ready",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Secret leakage in endpoint URL or ghost apiKey field is rejected
  await assertFails(
    alice.collection("users").doc(ALICE).collection("model_settings").doc("bad_secret").set({
      userId: ALICE,
      providerType: "CUSTOM_BACKEND",
      displayName: "Unsafe",
      endpointUrl: "https://example.com?api_key=leaked123",
      modelName: "remote",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE).collection("model_settings").doc("bad_field").set({
      userId: ALICE,
      providerType: "CUSTOM_BACKEND",
      displayName: "Unsafe",
      endpointUrl: "https://example.com",
      modelName: "remote",
      active: false,
      apiKey: "secret",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
