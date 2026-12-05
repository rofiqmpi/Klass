const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-klass-8e28a555-75a6-4902-af9c-0b216450601b";
const ADMIN_EMAIL = "mdrofiqmpi@gmail.com";
const SECOND_ADMIN_EMAIL = "principal@mpi.edu.bd";
const TEACHER_EMAIL = "teacher1@mpi.edu.bd";
const STUDENT_EMAIL = "student@mpi.edu.bd";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function getDb(context) {
  return context.firestore(DATABASE_ID);
}

async function seedApprovedAdmin(email = ADMIN_EMAIL, enabled = true, status = "APPROVED") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DATABASE_ID);
    await db.collection("users").doc(email.toLowerCase()).set({
      email: email.toLowerCase(),
      name: "MPI Admin",
      category: "ADMIN",
      role: "ADMIN",
      status,
      enabled,
      updated_at: 1794500000000,
    });
  });
}

async function seedTeacher(email = TEACHER_EMAIL) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DATABASE_ID);
    await db.collection("users").doc(email.toLowerCase()).set({
      email: email.toLowerCase(),
      name: "Teacher One",
      category: "TEACHER",
      role: "TEACHER",
      provider: "teacher_account",
      registered_at: 1794500000000,
      updated_at: 1794500000000,
    });
  });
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

test("Public catalogs allow read while unauthenticated full users dump and legacy collections are blocked", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  await assertSucceeds(unauthDb.collection("books").get());
  await assertSucceeds(unauthDb.collection("classrooms").get());
  await assertSucceeds(unauthDb.collection("notifications").get());
  await assertSucceeds(unauthDb.collection("routines").doc("master_6m_published").get());
  await assertSucceeds(unauthDb.collection("config").doc("signin_control").get());
  await assertSucceeds(unauthDb.collection("users").where("category", "==", "TEACHER").get());

  // Unfiltered users dump, legacy collections, teacher_credentials list, and draft routines must fail
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("teacher_credentials").get());
  await assertFails(unauthDb.collection("students").get());
  await assertFails(unauthDb.collection("teachers").get());
  await assertFails(unauthDb.collection("admins").get());
  await assertFails(unauthDb.collection("zed_knowledge").get());
  await assertFails(unauthDb.collection("routines").doc("master_6m_draft").get());
});

test("Strict DB-backed Admin gate: hardcoded email without APPROVED /users record cannot act as Admin", async () => {
  const hardcodedUnseededAdminDb = getDb(
    testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true })
  );

  // Without an APPROVED /users/{email} record, even ADMIN_EMAIL must fail admin writes
  await assertFails(
    hardcodedUnseededAdminDb.collection("routines").doc("master_6m_published").set({ status: "PUBLISHED" })
  );
  await assertFails(
    hardcodedUnseededAdminDb.collection("config").doc("signin_control").set({ teacherSignInEnabled: false })
  );

  // Even a PENDING or disabled admin record must still be rejected
  await seedApprovedAdmin(ADMIN_EMAIL, true, "PENDING");
  await assertFails(
    hardcodedUnseededAdminDb.collection("routines").doc("master_6m_published").set({ status: "PUBLISHED" })
  );

  // Unverified email claim spoofing must be rejected
  await seedApprovedAdmin(SECOND_ADMIN_EMAIL, true, "APPROVED");
  const unverifiedDb = getDb(
    testEnv.authenticatedContext("spoof_uid", { email: SECOND_ADMIN_EMAIL, email_verified: false })
  );
  await assertFails(
    unverifiedDb.collection("routines").doc("master_6m_published").set({ status: "PUBLISHED" })
  );

  // Once ADMIN record has category=ADMIN, status=APPROVED, enabled=true, and email_verified=true, Admin writes succeed
  await seedApprovedAdmin(ADMIN_EMAIL, true, "APPROVED");
  await assertSucceeds(
    hardcodedUnseededAdminDb.collection("routines").doc("master_6m_published").set({ status: "PUBLISHED" })
  );
  await assertSucceeds(
    hardcodedUnseededAdminDb.collection("config").doc("signin_control").set({ teacherSignInEnabled: false })
  );
  await assertSucceeds(
    hardcodedUnseededAdminDb.collection("books").doc("bteb_28511").set({ title: "Computer App" })
  );
});

test("No client self-signup or self-promotion to ADMIN or STUDENT is allowed on /users", async () => {
  const strangerDb = getDb(
    testEnv.authenticatedContext("stranger_uid", { email: STUDENT_EMAIL, email_verified: true })
  );
  const unauthDb = getDb(testEnv.unauthenticatedContext());

  // Unauthenticated or authenticated non-admin cannot create an ADMIN document
  await assertFails(
    strangerDb.collection("users").doc(STUDENT_EMAIL).set({
      email: STUDENT_EMAIL,
      category: "ADMIN",
      role: "ADMIN",
      status: "APPROVED",
    })
  );
  await assertFails(
    unauthDb.collection("users").doc("evil@mpi.edu.bd").set({
      email: "evil@mpi.edu.bd",
      category: "ADMIN",
      role: "ADMIN",
      status: "APPROVED",
    })
  );
  // Students have no auth and cannot create STUDENT docs in /users
  await assertFails(
    strangerDb.collection("users").doc(STUDENT_EMAIL).set({
      email: STUDENT_EMAIL,
      category: "STUDENT",
      role: "STUDENT",
    })
  );
  // Cannot create a Teacher doc with spoofed status/enabled flags
  await assertFails(
    unauthDb.collection("users").doc(TEACHER_EMAIL).set({
      email: TEACHER_EMAIL,
      category: "TEACHER",
      role: "TEACHER",
      status: "APPROVED",
    })
  );
});

test("Teacher Sign Up, Sign In, profile update, and credential isolation work without Firebase Auth", async () => {
  await seedApprovedAdmin(ADMIN_EMAIL, true, "APPROVED");
  const unauthDb = getDb(testEnv.unauthenticatedContext());

  // 1. Teacher creates /users/{email} with category=TEACHER (no password fields allowed)
  await assertFails(
    unauthDb.collection("users").doc(TEACHER_EMAIL).set({
      email: TEACHER_EMAIL,
      name: "Teacher One",
      category: "TEACHER",
      role: "TEACHER",
      password_salt: "deadbeefdeadbeefdeadbeef",
    })
  );
  await assertSucceeds(
    unauthDb.collection("users").doc(TEACHER_EMAIL).set({
      email: TEACHER_EMAIL,
      name: "Teacher One",
      provider: "teacher_account",
      category: "TEACHER",
      role: "TEACHER",
      registered_at: 1794500000000,
      updated_at: 1794500000000,
    })
  );

  // 2. Teacher writes isolated PBKDF2 credential in /teacher_credentials/{email}
  const validCred = {
    email: TEACHER_EMAIL,
    name: "Teacher One",
    password_salt: "0123456789abcdef0123456789abcdef",
    password_hash: "a".repeat(64),
    password_algo: "PBKDF2-HMAC-SHA256-10000",
    updated_at: 1794500000001,
  };
  await assertSucceeds(unauthDb.collection("teacher_credentials").doc(TEACHER_EMAIL).set(validCred));

  // Extra fields or short hashes rejected
  await assertFails(
    unauthDb.collection("teacher_credentials").doc(TEACHER_EMAIL).set({
      ...validCred,
      category: "ADMIN",
    })
  );
  await assertFails(
    unauthDb.collection("teacher_credentials").doc(TEACHER_EMAIL).set({
      ...validCred,
      password_hash: "short",
    })
  );

  // Exact get works; list is always denied
  await assertSucceeds(unauthDb.collection("teacher_credentials").doc(TEACHER_EMAIL).get());
  await assertFails(unauthDb.collection("teacher_credentials").get());

  // Overwriting an Admin's credential doc or user doc is rejected
  await assertFails(
    unauthDb.collection("teacher_credentials").doc(ADMIN_EMAIL).set({
      ...validCred,
      email: ADMIN_EMAIL,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ADMIN_EMAIL).set(
      { name: "Hijacked" },
      { merge: true }
    )
  );

  // Teacher cannot escalate own /users doc to ADMIN
  await assertFails(
    unauthDb.collection("users").doc(TEACHER_EMAIL).update({
      category: "ADMIN",
      status: "APPROVED",
    })
  );

  // Teacher can update own profile fields and delete own teacher_credentials + users docs
  await assertSucceeds(
    unauthDb.collection("users").doc(TEACHER_EMAIL).set(
      { department: "CST", shift: "1st", updated_at: 1794500000002 },
      { merge: true }
    )
  );
  await assertSucceeds(unauthDb.collection("teacher_credentials").doc(TEACHER_EMAIL).delete());
  await assertSucceeds(unauthDb.collection("users").doc(TEACHER_EMAIL).delete());
});

test("Routine edit requests require an existing Teacher record and only Admin can resolve them", async () => {
  await seedApprovedAdmin(ADMIN_EMAIL, true, "APPROVED");
  await seedTeacher(TEACHER_EMAIL);

  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const adminDb = getDb(
    testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true })
  );

  // Unregistered email rejected
  await assertFails(
    unauthDb.collection("routine_edit_requests").doc("req_fake").set({
      requested_by_email: "unknown@mpi.edu.bd",
      status: "PENDING",
    })
  );
  // Pre-approved spoof rejected
  await assertFails(
    unauthDb.collection("routine_edit_requests").doc("req_spoof").set({
      requested_by_email: TEACHER_EMAIL,
      status: "APPROVED",
    })
  );
  // Valid Teacher PENDING request succeeds; only Admin can approve
  await assertSucceeds(
    unauthDb.collection("routine_edit_requests").doc("req_1").set({
      requested_by_email: TEACHER_EMAIL,
      status: "PENDING",
    })
  );
  await assertFails(
    unauthDb.collection("routine_edit_requests").doc("req_1").update({ status: "APPROVED" })
  );
  await assertSucceeds(
    adminDb.collection("routine_edit_requests").doc("req_1").update({ status: "APPROVED" })
  );
});
