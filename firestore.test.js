const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("syllabi").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("quizQuestions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("voiceNotes").get());
});

test("Owner can create and update user profile, cross-user is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Learner",
      email: "alice@example.com",
      photoUrl: "https://lh3.googleusercontent.com/a/alice-avatar",
      activeSyllabusId: "default_cloudmind",
      lastLoginAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Returning-login profile synchronization update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M. Learner",
      email: "alice.m@example.com",
      photoUrl: "https://lh3.googleusercontent.com/a/alice-avatar-v2",
      lastLoginAt: new Date(Date.now() - 800),
      updatedAt: new Date(Date.now() - 800),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeSyllabusId: "custom_syllabus_1",
      dailyGoalActions: 3,
      weeklyGoalSessions: 7,
      milestoneTargetSessions: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject empty displayName
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject insecure/non-HTTPS photoUrl
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "http://evil.example.com/pic.png",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "javascript:alert(1)",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject future lastLoginAt timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastLoginAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject out-of-bounds learning goal targets
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalActions: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      milestoneTargetSessions: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject immutable createdAt edit & shadow field (create & update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      role: "admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({
    displayName: "Hijacked",
    updatedAt: new Date(Date.now() - 100),
  }));
  await assertFails(aliceDb.collection("users").get());
});

test("Syllabus CRUD, strict schema, and future timestamp guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const validSyllabus = {
    userId: ALICE_UID,
    title: "CloudMind AWS AI Architecture",
    fileName: "cloudmind_default.pdf",
    sourceType: "DEFAULT",
    analysisSummary: "A 6-week serverless AI learning track.",
    keyPoints: ["S3 event triggers", "RAG embeddings"],
    weekCount: 6,
    sessionCount: 12,
    quizQuestionCount: 5,
    uploadedAt: now,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("syllabi").doc("syl_1").set(validSyllabus)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("syllabi").get()
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("syllabi").doc("syl_bad").set({
      id: "syl_bad",
      ...validSyllabus,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("syllabi").doc("syl_future").set({
      ...validSyllabus,
      uploadedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("syllabi").doc("syl_1").get()
  );
});

test("Sessions create, query, completion toggle, and immutable guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("s_1");
  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      syllabusId: "syl_1",
      weekNumber: 1,
      weekTheme: "Foundations",
      weekDescription: "Cloud setup.",
      orderIndex: 0,
      title: "AWS SAM Setup",
      summary: "Configure SAM CLI.",
      labTitle: "Init Lab",
      labSummary: "Run sam init.",
      keyPoints: ["IAM setup", "SAM template"],
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Mark complete with server-bounded timestamp
  await assertSucceeds(
    sessionRef.update({
      completed: true,
      completedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Filtered query matches Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").where("syllabusId", "==", "syl_1").get()
  );

  // Reject changing syllabusId on update
  await assertFails(
    sessionRef.update({
      syllabusId: "other_syl",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());
});

test("Quiz attempts allow create and AI analysis update, reject score tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const attemptRef = aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("qa_1");

  await assertSucceeds(
    attemptRef.set({
      userId: ALICE_UID,
      syllabusId: "syl_1",
      syllabusTitle: "CloudMind AWS AI Architecture",
      score: 4,
      totalQuestions: 5,
      accuracyPercent: 80,
      durationSeconds: 74,
      analysisSummary: "Strong understanding of S3 triggers.",
      keyPoints: ["Review EventBridge cron syntax"],
      takenAt: now,
      createdAt: now,
    })
  );

  // AI enrichment update succeeds
  await assertSucceeds(
    attemptRef.update({
      analysisSummary: "Updated AI diagnostic summary.",
      keyPoints: ["Mastered RAG", "Review EventBridge"],
    })
  );

  // Score tampering rejected
  await assertFails(
    attemptRef.update({
      score: 5,
    })
  );

  // Invalid score > totalQuestions rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("qa_bad").set({
      userId: ALICE_UID,
      syllabusId: "syl_1",
      syllabusTitle: "CloudMind",
      score: 6,
      totalQuestions: 5,
      accuracyPercent: 120,
      durationSeconds: 10,
      analysisSummary: "",
      keyPoints: [],
      takenAt: now,
      createdAt: now,
    })
  );
});

test("Quiz questions create and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizQuestions").doc("q_1").set({
      userId: ALICE_UID,
      syllabusId: "syl_1",
      orderIndex: 0,
      question: "What triggers Lambda on upload?",
      options: ["EventBridge", "S3 Notification", "SNS", "SQS"],
      correctAnswerIndex: 1,
      explanation: "S3 events invoke Lambda immediately.",
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizQuestions").doc("q_1").update({
      question: "Tampered",
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("quizQuestions").get()
  );
});

test("Voice notes allow owner CRUD, enforce schema, and isolate users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("voiceNotes").doc("vn_1");

  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      syllabusId: "default_cloudmind",
      syllabusTitle: "CloudMind AWS AI Architecture",
      title: "S3 to Lambda Notes",
      transcript: "S3 ObjectCreated events trigger Lambda automatically without polling servers.",
      summary: "Event-driven S3 ingestion avoids idle polling costs.",
      keyPoints: ["ObjectCreated trigger", "Zero polling servers"],
      durationSeconds: 38,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("voiceNotes").get()
  );

  // Update summary & transcript allowed
  await assertSucceeds(
    noteRef.update({
      title: "S3 Event Pipelines Recap",
      summary: "Updated crisp summary of S3 triggers.",
      keyPoints: ["S3 notifications", "Lambda target ARN"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt edit denied
  await assertFails(
    noteRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Shadow field / @DocumentId rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("voiceNotes").doc("vn_bad").set({
      id: "vn_bad",
      userId: ALICE_UID,
      syllabusId: "general",
      syllabusTitle: "General",
      title: "Test",
      transcript: "Hello world",
      summary: "",
      keyPoints: [],
      durationSeconds: 5,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("voiceNotes").doc("vn_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("voiceNotes").get());
  await assertSucceeds(noteRef.delete());
});
