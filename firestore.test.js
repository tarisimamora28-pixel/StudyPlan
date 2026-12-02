const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("forum_posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("forum_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      visibility: "PUBLIC",
      courseTag: "Algoritma",
      title: "Anon",
      body: "Test",
      upvotes: 0,
      replyCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserProfile: owner create/update with Hallo greeting succeeds; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      greetingText: "Hallo, Alice! Semangat kuliah hari ini",
      xpPoints: 100,
      streakDays: 3,
      unlockedBadges: ["first_task"],
      dailyReminderEnabled: true,
      dailyReminderHour: 19,
      dailyReminderMinute: 30,
      darkModeEnabled: false,
      offlineModeEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      greetingText: "Hallo, Pejuang Skripsi!",
      darkModeEnabled: true,
      connectedLink: "https://classroom.google.com/u/0/h",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      connectedLink: "javascript:alert(1)",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      greetingText: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tasks, Courses, Notes, Attendance, StudyLogs, CalendarEvents: owner CRUD & isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Course
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("courses").doc("course_1").set({
      userId: ALICE_UID,
      code: "IF301",
      name: "Struktur Data",
      lecturer: "Dr. Budi",
      room: "Lab R.302",
      building: "Gedung Teknik",
      dayOfWeek: 1,
      startTimeMinutes: 480,
      endTimeMinutes: 600,
      latitude: -6.2,
      longitude: 106.8,
      colorHex: "#2B6E68",
      credits: 3,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Task create + checkbox partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Laporan Praktikum 4",
      description: "Implementasi AVL Tree",
      courseId: "course_1",
      courseName: "Struktur Data",
      taskType: "TUGAS",
      dueAtMillis: Date.now() + 86400000,
      reminderOffsetHours: 24,
      loudAlarmEnabled: true,
      completed: false,
      submissionLink: "https://classroom.google.com/c/123",
      syncedToCalendar: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      completedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId "id" injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_bad").set({
      id: "task_bad",
      userId: ALICE_UID,
      title: "Bad",
      description: "",
      courseId: "",
      courseName: "Umum",
      taskType: "TUGAS",
      dueAtMillis: Date.now() + 3600000,
      reminderOffsetHours: 3,
      loudAlarmEnabled: false,
      completed: false,
      submissionLink: "",
      syncedToCalendar: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Note
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Ringkasan Tree",
      courseName: "Struktur Data",
      content: "Balanced binary search tree...",
      offlineCached: true,
      materialUrl: "https://example.edu/tree.pdf",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attendance
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("att_1").set({
      userId: ALICE_UID,
      courseId: "course_1",
      courseName: "Struktur Data",
      qrPayload: "KULIAHKU:IF301:SESI4",
      roomLabel: "Lab R.302",
      locationVerified: true,
      distanceMeters: 25,
      scannedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // StudyLog
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_logs").doc("log_1").set({
      userId: ALICE_UID,
      courseName: "Struktur Data",
      topic: "Latihan Red-Black Tree",
      durationMinutes: 45,
      focusScore: 5,
      dateKey: "2026-12-01",
      createdAt: now,
      updatedAt: now,
    })
  );

  // CalendarEvent
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calendar_events").doc("ev_1").set({
      userId: ALICE_UID,
      title: "UTS Struktur Data",
      category: "UJIAN",
      startMillis: Date.now() + 172800000,
      endMillis: Date.now() + 176400000,
      location: "Aula Utama",
      notes: "Bawa KTM",
      syncedProvider: "GOOGLE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());

  // SavedLink: valid https succeeds, javascript: scheme fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("links").doc("link_1").set({
      userId: ALICE_UID,
      title: "Google Classroom Algoritma",
      url: "https://classroom.google.com/c/12345",
      category: "LMS",
      courseName: "Struktur Data",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("links").doc("link_bad").set({
      userId: ALICE_UID,
      title: "XSS",
      url: "javascript:alert(1)",
      category: "PORTAL",
      courseName: "Umum",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("links").get());
});

test("Forum posts & replies: aligned public queries succeed; unfiltered & hijacked writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      visibility: "PUBLIC",
      courseTag: "Struktur Data",
      title: "Tips memahami rekursi?",
      body: "Ada yang punya referensi visualisasi rekursi?",
      upvotes: 0,
      replyCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned query succeeds
  await assertSucceeds(
    bobDb.collection("forum_posts").where("visibility", "==", "PUBLIC").get()
  );

  // Unfiltered list query fails
  await assertFails(bobDb.collection("forum_posts").get());

  // Upvote +1 succeeds, arbitrary upvote +99 fails
  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").update({
      upvotes: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("forum_posts").doc("post_1").update({
      upvotes: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reply create + query
  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").collection("replies").doc("rep_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      body: "Coba cek visualgo.net, sangat membantu!",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_1").collection("replies").where("postId", "==", "post_1").get()
  );

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("forum_posts").doc("post_1").delete());
});
