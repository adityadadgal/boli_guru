const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CHILD_A_UID = "child_aarav_01";
const CHILD_B_UID = "child_meera_02";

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

function validProfilePayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    childName: "Aarav",
    classLevel: 3,
    preferredLanguageCode: "mr",
    parentLanguageCode: "mr",
    parentPinHash: "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4",
    guardianConsentGiven: true,
    totalSessions: 0,
    totalStars: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validSessionPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    mode: "WHAT_I_LEARNED",
    subject: "Science",
    topic: "Plants",
    languageCode: "mr",
    summary: "Learned how plants make food using sunlight and water.",
    scorePercent: 85,
    conceptsUnderstood: ["Sunlight", "Water"],
    conceptsToRevise: ["Chlorophyll"],
    messageCount: 6,
    createdAt: now,
    updatedAt: now,
  };
}

function validQuizPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    subject: "Mathematics",
    topic: "Multiplication",
    difficulty: "EASY",
    languageCode: "hi",
    totalQuestions: 5,
    correctCount: 4,
    partialCount: 1,
    incorrectCount: 0,
    scorePercent: 90,
    conceptsUnderstood: ["Repeated addition"],
    conceptsToRevise: ["Table of 7"],
    createdAt: now,
  };
}

function validSavedLessonPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    title: "The Journey of Little Water Drop",
    subject: "Science",
    topic: "Water Cycle",
    classLevel: 4,
    languageCode: "hi",
    explanation: "The sun heats lake water into vapor which forms clouds and falls as rain.",
    storyText: "Once upon a time, Boond the water droplet lived in a village pond...",
    exampleText: "Steam rising from a hot vessel of water in the kitchen.",
    createdAt: now,
  };
}

test("Unauthenticated users cannot read or write any Boli-Guru collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(CHILD_A_UID).get());
  await assertFails(unauthDb.collection("users").doc(CHILD_A_UID).set(validProfilePayload(CHILD_A_UID)));
  await assertFails(unauthDb.collection("users").doc(CHILD_A_UID).collection("learning_sessions").get());
  await assertFails(unauthDb.collection("users").doc(CHILD_A_UID).collection("quiz_attempts").get());
  await assertFails(unauthDb.collection("users").doc(CHILD_A_UID).collection("saved_lessons").get());
});

test("StudentProfile: owner create, partial updates, and security guards", async () => {
  const db = testEnv.authenticatedContext(CHILD_A_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create valid profile
  await assertSucceeds(db.collection("users").doc(CHILD_A_UID).set(validProfilePayload(CHILD_A_UID, created)));
  await assertSucceeds(db.collection("users").doc(CHILD_A_UID).get());

  // Listing /users is strictly forbidden (child privacy!)
  await assertFails(db.collection("users").get());

  // Partial update: language preference
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).update({
      preferredLanguageCode: "en",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: progress counters
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).update({
      totalSessions: 2,
      totalStars: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    db.collection("users").doc(CHILD_A_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation must fail
  await assertFails(
    db.collection("users").doc(CHILD_A_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Out-of-range classLevel must fail
  await assertFails(
    db.collection("users").doc(CHILD_A_UID).update({
      classLevel: 9,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp must fail
  await assertFails(
    db.collection("users").doc(CHILD_A_UID).update({
      childName: "FutureChild",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Owner can delete child data (privacy deletion requirement)
  await assertSucceeds(db.collection("users").doc(CHILD_A_UID).delete());
});

test("Cross-user isolation: child B cannot read or modify child A data", async () => {
  const dbA = testEnv.authenticatedContext(CHILD_A_UID).firestore();
  await assertSucceeds(dbA.collection("users").doc(CHILD_A_UID).set(validProfilePayload(CHILD_A_UID)));
  await assertSucceeds(
    dbA.collection("users").doc(CHILD_A_UID).collection("learning_sessions").doc("sess_1").set(validSessionPayload(CHILD_A_UID))
  );
  await assertSucceeds(
    dbA.collection("users").doc(CHILD_A_UID).collection("quiz_attempts").doc("quiz_1").set(validQuizPayload(CHILD_A_UID))
  );
  await assertSucceeds(
    dbA.collection("users").doc(CHILD_A_UID).collection("saved_lessons").doc("lesson_1").set(validSavedLessonPayload(CHILD_A_UID))
  );

  const dbB = testEnv.authenticatedContext(CHILD_B_UID).firestore();
  await assertFails(dbB.collection("users").doc(CHILD_A_UID).get());
  await assertFails(dbB.collection("users").doc(CHILD_A_UID).collection("learning_sessions").get());
  await assertFails(dbB.collection("users").doc(CHILD_A_UID).collection("quiz_attempts").get());
  await assertFails(dbB.collection("users").doc(CHILD_A_UID).collection("saved_lessons").get());
  await assertFails(
    dbB.collection("users").doc(CHILD_A_UID).collection("learning_sessions").doc("sess_1").update({
      scorePercent: 10,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Subcollections: learning_sessions, quiz_attempts, saved_lessons CRUD & validation", async () => {
  const db = testEnv.authenticatedContext(CHILD_A_UID).firestore();

  // Learning session create, list, update
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("learning_sessions").doc("sess_1").set(validSessionPayload(CHILD_A_UID))
  );
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("learning_sessions").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("learning_sessions").doc("sess_1").update({
      summary: "Updated revision summary",
      scorePercent: 95,
      messageCount: 8,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject @DocumentId 'id' inside write body
  await assertFails(
    db.collection("users").doc(CHILD_A_UID).collection("learning_sessions").doc("sess_2").set({
      id: "sess_2",
      ...validSessionPayload(CHILD_A_UID),
    })
  );

  // Quiz attempts create, list, reject update
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("quiz_attempts").doc("quiz_1").set(validQuizPayload(CHILD_A_UID))
  );
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("quiz_attempts").orderBy("createdAt", "desc").get()
  );
  await assertFails(
    db.collection("users").doc(CHILD_A_UID).collection("quiz_attempts").doc("quiz_1").update({ scorePercent: 100 })
  );

  // Saved lessons create, list, delete
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("saved_lessons").doc("lesson_1").set(validSavedLessonPayload(CHILD_A_UID))
  );
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("saved_lessons").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(
    db.collection("users").doc(CHILD_A_UID).collection("saved_lessons").doc("lesson_1").delete()
  );
});
