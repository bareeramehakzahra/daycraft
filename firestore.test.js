const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validTaskPayload(uid, overrides = {}) {
  const now = pastTime(5000);
  return {
    userId: uid,
    title: "Review sprint roadmap",
    notes: "Focus on Q4 milestones and blockers",
    dateKey: "2026-12-05",
    timeBlock: "MORNING",
    dueTime: "09:30",
    durationMinutes: 45,
    priority: "HIGH",
    category: "WORK",
    completed: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validProfilePayload(uid, overrides = {}) {
  const now = pastTime(5000);
  return {
    userId: uid,
    displayName: "Alice",
    dailyGoal: 5,
    dailyIntention: "Stay calm and finish deep work before noon",
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

// --- 1. UNAUTHENTICATED ACCESS DENIAL ---

test("Unauthenticated user: cannot read, list, or write profiles or tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .set(validTaskPayload(ALICE_UID))
  );
});

// --- 2. USER PROFILE RULES ---

test("Authenticated owner: valid profile create and partial preference update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Partial update of dailyGoal & dailyIntention
  await assertSucceeds(
    profileRef.update({
      dailyGoal: 8,
      dailyIntention: "Protect focus hours",
      updatedAt: pastTime(1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Reject ghost field injection
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Reject out-of-range dailyGoal
  await assertFails(
    profileRef.update({
      dailyGoal: 99,
      updatedAt: pastTime(500),
    })
  );
});

test("User profiles: listing /users and cross-user profile access fail", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );
});

// --- 3. DAILY TASK CRUD, PARTIAL UPDATES & KOTLIN PAYLOAD PARITY ---

test("Authenticated owner: create, list, toggle completion, reschedule, edit, and delete task", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksCol = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Empty subcollection list query succeeds (Kotlin observeTasks query)
  await assertSucceeds(tasksCol.get());

  // Create without optional notes/dueTime (mirrors Kotlin .filterValues { it != null })
  const minimalTask = validTaskPayload(ALICE_UID);
  delete minimalTask.notes;
  delete minimalTask.dueTime;
  await assertSucceeds(tasksCol.doc("task_minimal").set(minimalTask));

  // Create full task with optional fields
  const taskRef = tasksCol.doc("task_1");
  await assertSucceeds(taskRef.set(validTaskPayload(ALICE_UID)));

  // List populated subcollection succeeds
  await assertSucceeds(tasksCol.get());

  // Action 1: Toggle completion to true
  await assertSucceeds(
    taskRef.update({
      completed: true,
      completedAt: pastTime(2000),
      updatedAt: pastTime(2000),
    })
  );

  // Action 1: Toggle completion back to false (completedAt cleared)
  await assertSucceeds(
    taskRef.update({
      completed: false,
      completedAt: null,
      updatedAt: pastTime(1500),
    })
  );

  // Action 2: Reschedule task (Move to Today / Tomorrow)
  await assertSucceeds(
    taskRef.update({
      dateKey: "2026-12-06",
      timeBlock: "AFTERNOON",
      dueTime: "14:00",
      updatedAt: pastTime(1000),
    })
  );

  // Action 3: Edit task details
  await assertSucceeds(
    taskRef.update({
      title: "Finalize sprint roadmap",
      notes: "Updated notes",
      durationMinutes: 60,
      priority: "MEDIUM",
      category: "FOCUS",
      updatedAt: pastTime(500),
    })
  );

  // Delete task
  await assertSucceeds(taskRef.delete());
});

// --- 4. NEGATIVE SECURITY BOUNDS & RED TEAM TESTS ---

test("Task validation rejects @DocumentId 'id', ghost fields, bad enums, bad dates, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksCol = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Reject 'id' field in body (@DocumentId collision guard)
  await assertFails(
    tasksCol.doc("task_id_field").set(validTaskPayload(ALICE_UID, { id: "task_id_field" }))
  );

  // Reject ghost field
  await assertFails(
    tasksCol.doc("task_ghost").set(validTaskPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject identity spoofing (userId mismatch)
  await assertFails(
    tasksCol.doc("task_spoof").set(validTaskPayload(BOB_UID))
  );

  // Reject oversized title (> 140 chars)
  await assertFails(
    tasksCol.doc("task_long").set(validTaskPayload(ALICE_UID, { title: "A".repeat(141) }))
  );

  // Reject empty title
  await assertFails(
    tasksCol.doc("task_empty").set(validTaskPayload(ALICE_UID, { title: "" }))
  );

  // Reject invalid enum values
  await assertFails(
    tasksCol.doc("task_bad_priority").set(validTaskPayload(ALICE_UID, { priority: "URGENT" }))
  );
  await assertFails(
    tasksCol.doc("task_bad_block").set(validTaskPayload(ALICE_UID, { timeBlock: "MIDNIGHT" }))
  );
  await assertFails(
    tasksCol.doc("task_bad_cat").set(validTaskPayload(ALICE_UID, { category: "RANDOM" }))
  );

  // Reject malformed dateKey and dueTime
  await assertFails(
    tasksCol.doc("task_bad_date").set(validTaskPayload(ALICE_UID, { dateKey: "12/05/2026" }))
  );
  await assertFails(
    tasksCol.doc("task_bad_time").set(validTaskPayload(ALICE_UID, { dueTime: "25:99" }))
  );

  // Reject out-of-bounds durationMinutes
  await assertFails(
    tasksCol.doc("task_bad_dur").set(validTaskPayload(ALICE_UID, { durationMinutes: 999 }))
  );

  // Reject tampered future timestamps
  await assertFails(
    tasksCol.doc("task_future").set(validTaskPayload(ALICE_UID, { createdAt: futureTime() }))
  );

  // Reject completed=true without completedAt
  await assertFails(
    tasksCol.doc("task_no_comp_at").set(validTaskPayload(ALICE_UID, { completed: true }))
  );
});

test("Task updates reject immutable createdAt/userId mutation and cross-user access", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("alice_task")
      .set(validTaskPayload(ALICE_UID));
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("tasks")
      .doc("bob_task")
      .set(validTaskPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Owner cannot mutate createdAt or userId
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("alice_task")
      .update({
        createdAt: pastTime(500),
        updatedAt: pastTime(500),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("alice_task")
      .update({
        userId: BOB_UID,
        updatedAt: pastTime(500),
      })
  );

  // Cross-user isolation: Alice cannot get, list, create, update, or delete Bob's tasks
  const bobTasksCol = aliceDb.collection("users").doc(BOB_UID).collection("tasks");
  await assertFails(bobTasksCol.get());
  await assertFails(bobTasksCol.doc("bob_task").get());
  await assertFails(bobTasksCol.doc("injected").set(validTaskPayload(ALICE_UID)));
  await assertFails(
    bobTasksCol.doc("bob_task").update({ title: "Hijacked", updatedAt: pastTime(500) })
  );
  await assertFails(bobTasksCol.doc("bob_task").delete());
});
