const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

// Batch 4 rules tests. Run against the Firestore emulator, e.g.:
//   firebase emulators:exec --only firestore "node --test firestore.test.js"
// (requires @firebase/rules-unit-testing; there is no package.json in
// this repo yet, so install it locally before running.)

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-klass-8e28a555-75a6-4902-af9c-0b216450601b";
const ADMIN_EMAIL = "mdrofiqmpi@gmail.com";
const SECOND_ADMIN_EMAIL = "principal@mpi.edu.bd";
const TEACHER_EMAIL = "teacher1@mpi.edu.bd";
const OTHER_TEACHER_EMAIL = "teacher2@mpi.edu.bd";
const STUDENT_EMAIL = "student@mpi.edu.bd";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function getDb(context) {
  return context.firestore(DATABASE_ID);
}

function verifiedDb(uid, email) {
  return getDb(testEnv.authenticatedContext(uid, { email, email_verified: true }));
}

async function seedDoc(collection, id, data) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore(DATABASE_ID).collection(collection).doc(id).set(data);
  });
}

async function seedApprovedAdmin(email = ADMIN_EMAIL, enabled = true, status = "APPROVED") {
  await seedDoc("users", email.toLowerCase(), {
    email: email.toLowerCase(),
    name: "MPI Admin",
    category: "ADMIN",
    role: "ADMIN",
    status,
    enabled,
    updated_at: 1794500000000,
  });
}

async function seedTeacher(email = TEACHER_EMAIL, uid = "teacher_uid") {
  await seedDoc("users", email.toLowerCase(), {
    email: email.toLowerCase(),
    name: "Teacher One",
    category: "TEACHER",
    role: "TEACHER",
    provider: "teacher_account",
    uid,
    registered_at: 1794500000000,
    updated_at: 1794500000000,
  });
}

async function seedRegistrationControl(teacherEnabled, adminEnabled = false) {
  await seedDoc("config", "signin_control", {
    teacherRegistrationEnabled: teacherEnabled,
    adminRegistrationEnabled: adminEnabled,
    updatedAt: 1794500000000,
  });
}

function teacherCreatePayload(email = TEACHER_EMAIL, uid = "teacher_uid") {
  return {
    email,
    name: "Teacher One",
    provider: "teacher_account",
    category: "TEACHER",
    role: "TEACHER",
    uid,
    registered_at: 1794500000000,
    updated_at: 1794500000000,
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

test("Public catalogs are readable; unauthenticated users/legacy/credential access is denied", async () => {
  await seedTeacher();
  await seedApprovedAdmin();
  const unauthDb = getDb(testEnv.unauthenticatedContext());

  await assertSucceeds(unauthDb.collection("books").get());
  await assertSucceeds(unauthDb.collection("classrooms").get());
  await assertSucceeds(unauthDb.collection("notifications").get());
  await assertSucceeds(unauthDb.collection("routines").doc("master_6m_published").get());
  await assertSucceeds(unauthDb.collection("config").doc("signin_control").get());

  // Teacher/admin records are no longer public.
  await assertFails(unauthDb.collection("users").doc(TEACHER_EMAIL).get());
  await assertFails(unauthDb.collection("users").doc(ADMIN_EMAIL).get());
  await assertFails(unauthDb.collection("users").where("category", "==", "TEACHER").get());
  await assertFails(unauthDb.collection("users").get());

  // Legacy collections and draft routines stay blocked.
  await assertFails(unauthDb.collection("students").get());
  await assertFails(unauthDb.collection("teachers").get());
  await assertFails(unauthDb.collection("admins").get());
  await assertFails(unauthDb.collection("routines").doc("master_6m_draft").get());
});

test("Legacy teacher_credentials are denied to everyone (get/list/create/update/delete)", async () => {
  await seedTeacher();
  await seedApprovedAdmin();
  await seedDoc("teacher_credentials", TEACHER_EMAIL, {
    email: TEACHER_EMAIL,
    password_salt: "0123456789abcdef0123456789abcdef",
    password_hash: "a".repeat(64),
    password_algo: "PBKDF2-HMAC-SHA256-10000",
    updated_at: 1794500000000,
  });

  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const teacherDb = verifiedDb("teacher_uid", TEACHER_EMAIL);
  const adminDb = verifiedDb("admin_uid", ADMIN_EMAIL);

  for (const db of [unauthDb, teacherDb, adminDb]) {
    await assertFails(db.collection("teacher_credentials").doc(TEACHER_EMAIL).get());
    await assertFails(db.collection("teacher_credentials").get());
    await assertFails(
      db.collection("teacher_credentials").doc(TEACHER_EMAIL).set(
        { password_hash: "b".repeat(64) },
        { merge: true }
      )
    );
    await assertFails(db.collection("teacher_credentials").doc(TEACHER_EMAIL).delete());
  }
});

test("Unauthenticated teacher tamper/delete and unverified owner writes are denied", async () => {
  await seedTeacher();
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const unverifiedDb = getDb(
    testEnv.authenticatedContext("teacher_uid", { email: TEACHER_EMAIL, email_verified: false })
  );

  for (const db of [unauthDb, unverifiedDb]) {
    await assertFails(
      db.collection("users").doc(TEACHER_EMAIL).set({ name: "Hijacked" }, { merge: true })
    );
    await assertFails(db.collection("users").doc(TEACHER_EMAIL).update({ department: "CST" }));
    await assertFails(db.collection("users").doc(TEACHER_EMAIL).delete());
  }
});

test("Teacher registration create: allowed only when toggle on, verified, own uid", async () => {
  const teacherDb = verifiedDb("teacher_uid", TEACHER_EMAIL);

  // No config document at all: fail closed.
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set(teacherCreatePayload())
  );

  // Toggle off: denied even for a verified owner.
  await seedRegistrationControl(false);
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set(teacherCreatePayload())
  );

  // Toggle on: verified owner with matching uid succeeds.
  await seedRegistrationControl(true);
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set(teacherCreatePayload())
  );
});

test("Teacher registration create rejects unverified, wrong uid, other email, password/status fields", async () => {
  await seedRegistrationControl(true);
  const unverifiedDb = getDb(
    testEnv.authenticatedContext("teacher_uid", { email: TEACHER_EMAIL, email_verified: false })
  );
  const teacherDb = verifiedDb("teacher_uid", TEACHER_EMAIL);
  const unauthDb = getDb(testEnv.unauthenticatedContext());

  await assertFails(
    unverifiedDb.collection("users").doc(TEACHER_EMAIL).set(teacherCreatePayload())
  );
  await assertFails(
    unauthDb.collection("users").doc(TEACHER_EMAIL).set(teacherCreatePayload())
  );
  // uid in the document must be the caller's uid.
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set(teacherCreatePayload(TEACHER_EMAIL, "someone_else"))
  );
  // Cannot create another person's document.
  await assertFails(
    teacherDb.collection("users").doc(OTHER_TEACHER_EMAIL).set(
      teacherCreatePayload(OTHER_TEACHER_EMAIL, "teacher_uid")
    )
  );
  // No password material and no self-approval flags on /users.
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set({
      ...teacherCreatePayload(),
      password_hash: "a".repeat(64),
    })
  );
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set({
      ...teacherCreatePayload(),
      status: "APPROVED",
    })
  );
});

test("Self-admin is always denied, even with admin registration toggle on or as approved admin", async () => {
  await seedRegistrationControl(true, true);
  await seedApprovedAdmin();
  const strangerDb = verifiedDb("stranger_uid", STUDENT_EMAIL);
  const adminDb = verifiedDb("admin_uid", ADMIN_EMAIL);
  const unauthDb = getDb(testEnv.unauthenticatedContext());

  const adminPayload = (email) => ({
    email,
    name: "Fake Admin",
    category: "ADMIN",
    role: "ADMIN",
    status: "APPROVED",
    enabled: true,
    uid: "stranger_uid",
  });

  await assertFails(strangerDb.collection("users").doc(STUDENT_EMAIL).set(adminPayload(STUDENT_EMAIL)));
  await assertFails(unauthDb.collection("users").doc("evil@mpi.edu.bd").set(adminPayload("evil@mpi.edu.bd")));
  // Even an approved admin cannot create another admin from a client;
  // admins are added manually in the database only.
  await assertFails(
    adminDb.collection("users").doc(SECOND_ADMIN_EMAIL).set({
      ...adminPayload(SECOND_ADMIN_EMAIL),
      uid: "second_admin_uid",
    })
  );
  // Students have no account document either.
  await assertFails(
    strangerDb.collection("users").doc(STUDENT_EMAIL).set({
      email: STUDENT_EMAIL,
      category: "STUDENT",
      role: "STUDENT",
      uid: "stranger_uid",
    })
  );
});

test("Own profile update/delete allowed; promotion, other teacher, and admin record are protected", async () => {
  await seedRegistrationControl(true);
  await seedTeacher();
  await seedTeacher(OTHER_TEACHER_EMAIL, "teacher2_uid");
  await seedApprovedAdmin();
  const teacherDb = verifiedDb("teacher_uid", TEACHER_EMAIL);

  // Own profile fields + scheduling preferences.
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set(
      { department: "CST", shift: "1st", phone: "01000000000", updated_at: 1794500000002 },
      { merge: true }
    )
  );
  // Verified signed-in users may read the teacher directory.
  await assertSucceeds(teacherDb.collection("users").where("category", "==", "TEACHER").get());
  await assertSucceeds(teacherDb.collection("users").doc(OTHER_TEACHER_EMAIL).get());

  // No self-promotion / self-approval.
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).update({ category: "ADMIN", status: "APPROVED" })
  );
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set({ status: "APPROVED" }, { merge: true })
  );
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_EMAIL).set({ enabled: false }, { merge: true })
  );
  // Cannot tamper with another teacher or with the admin record.
  await assertFails(
    teacherDb.collection("users").doc(OTHER_TEACHER_EMAIL).set({ name: "Hijacked" }, { merge: true })
  );
  await assertFails(
    teacherDb.collection("users").doc(OTHER_TEACHER_EMAIL).delete()
  );
  await assertFails(
    teacherDb.collection("users").doc(ADMIN_EMAIL).set({ name: "Hijacked" }, { merge: true })
  );
  await assertFails(teacherDb.collection("users").doc(ADMIN_EMAIL).delete());

  // Own delete succeeds.
  await assertSucceeds(teacherDb.collection("users").doc(TEACHER_EMAIL).delete());
});

test("Admin gate needs manual APPROVED record + verified email; config/classroom/routine/notification writes are admin-only", async () => {
  const adminDb = verifiedDb("admin_uid", ADMIN_EMAIL);
  const teacherDb = verifiedDb("teacher_uid", TEACHER_EMAIL);
  await seedTeacher();

  // No manual admin record yet: admin writes fail.
  await assertFails(adminDb.collection("classrooms").doc("room_101").set({ room_number: "101" }));
  await assertFails(
    adminDb.collection("config").doc("signin_control").set({ teacherRegistrationEnabled: false })
  );

  // PENDING / disabled / unverified admin records still fail.
  await seedApprovedAdmin(ADMIN_EMAIL, true, "PENDING");
  await assertFails(adminDb.collection("classrooms").doc("room_101").set({ room_number: "101" }));
  await seedApprovedAdmin(SECOND_ADMIN_EMAIL, true, "APPROVED");
  const unverifiedAdminDb = getDb(
    testEnv.authenticatedContext("spoof_uid", { email: SECOND_ADMIN_EMAIL, email_verified: false })
  );
  await assertFails(
    unverifiedAdminDb.collection("classrooms").doc("room_101").set({ room_number: "101" })
  );

  // Approved manual admin: writes succeed.
  await seedApprovedAdmin(ADMIN_EMAIL, true, "APPROVED");
  await assertSucceeds(adminDb.collection("classrooms").doc("room_101").set({ room_number: "101" }));
  await assertSucceeds(
    adminDb.collection("config").doc("signin_control").set(
      { teacherRegistrationEnabled: false, adminRegistrationEnabled: false },
      { merge: true }
    )
  );
  await assertSucceeds(
    adminDb.collection("routines").doc("master_6m_published").set({ status: "PUBLISHED" })
  );
  await assertSucceeds(
    adminDb.collection("notifications").doc("notice_1").set({ title: "Notice" })
  );
  // Admin may update/delete teacher records, but not promote them.
  await assertSucceeds(
    adminDb.collection("users").doc(TEACHER_EMAIL).set({ department: "CST" }, { merge: true })
  );
  await assertFails(
    adminDb.collection("users").doc(TEACHER_EMAIL).update({ category: "ADMIN", status: "APPROVED" })
  );

  // Non-admin (teacher) writes to admin-only collections fail.
  await assertFails(teacherDb.collection("classrooms").doc("room_102").set({ room_number: "102" }));
  await assertFails(teacherDb.collection("classrooms").doc("room_101").delete());
  await assertFails(
    teacherDb.collection("config").doc("signin_control").set({ teacherRegistrationEnabled: true })
  );
  await assertFails(
    teacherDb.collection("routines").doc("master_6m_published").set({ status: "PUBLISHED" })
  );
  await assertFails(
    teacherDb.collection("notifications").doc("notice_2").set({ title: "Fake" })
  );
});

test("Books/subjects catalog has no client write, even for admin", async () => {
  await seedApprovedAdmin();
  const adminDb = verifiedDb("admin_uid", ADMIN_EMAIL);
  const unauthDb = getDb(testEnv.unauthenticatedContext());

  await assertSucceeds(unauthDb.collection("books").doc("bteb_28511").get());
  await assertFails(adminDb.collection("books").doc("bteb_28511").set({ title: "Computer App" }));
  await assertFails(unauthDb.collection("books").doc("bteb_28511").set({ title: "Fake" }));
});

test("Routine edit requests: verified teacher creates own PENDING; only admin approves/reads all", async () => {
  await seedApprovedAdmin();
  await seedTeacher();
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const teacherDb = verifiedDb("teacher_uid", TEACHER_EMAIL);
  const otherTeacherDb = verifiedDb("teacher2_uid", OTHER_TEACHER_EMAIL);
  const adminDb = verifiedDb("admin_uid", ADMIN_EMAIL);

  const requestPayload = (email, status = "PENDING") => ({
    id: "req_1",
    requested_by_email: email,
    requested_by_name: "Teacher One",
    status,
    admin_note: "",
    created_at: 1794500000000,
    resolved_at: 0,
  });

  // Unauthenticated, spoofed owner, and pre-approved requests fail.
  await assertFails(
    unauthDb.collection("routine_edit_requests").doc("req_fake").set(requestPayload(TEACHER_EMAIL))
  );
  await assertFails(
    teacherDb.collection("routine_edit_requests").doc("req_spoof").set(requestPayload(OTHER_TEACHER_EMAIL))
  );
  await assertFails(
    teacherDb.collection("routine_edit_requests").doc("req_pre").set(requestPayload(TEACHER_EMAIL, "APPROVED"))
  );
  // A verified user with no teacher record cannot create one.
  await assertFails(
    otherTeacherDb.collection("routine_edit_requests").doc("req_nope").set(requestPayload(OTHER_TEACHER_EMAIL))
  );

  await assertSucceeds(
    teacherDb.collection("routine_edit_requests").doc("req_1").set(requestPayload(TEACHER_EMAIL))
  );
  // Owner can read own request; other teachers and unauthenticated cannot.
  await assertSucceeds(teacherDb.collection("routine_edit_requests").doc("req_1").get());
  await assertSucceeds(
    teacherDb.collection("routine_edit_requests").where("requested_by_email", "==", TEACHER_EMAIL).get()
  );
  await assertFails(otherTeacherDb.collection("routine_edit_requests").doc("req_1").get());
  await assertFails(unauthDb.collection("routine_edit_requests").get());

  // Only admin resolves.
  await assertFails(
    teacherDb.collection("routine_edit_requests").doc("req_1").update({ status: "APPROVED" })
  );
  await assertSucceeds(adminDb.collection("routine_edit_requests").get());
  await assertSucceeds(
    adminDb.collection("routine_edit_requests").doc("req_1").update({
      status: "APPROVED",
      admin_note: "OK",
      resolved_at: 1794500000001,
    })
  );
});
