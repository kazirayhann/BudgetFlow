const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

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

// --- UNAUTHENTICATED ACCESS TESTS ---

test("Unauthenticated user cannot read or write profiles, transactions, or budgets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_unauth")
      .set({
        userId: ALICE_UID,
        title: "Coffee",
        type: "EXPENSE",
        category: "DINING",
        amountCents: 450,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        createdAt: past,
        updatedAt: past,
      })
  );
});

// --- USER PROFILE TESTS ---

test("User profile: owner create, currency update, and negative security checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Valid create mirroring BudgetRepository.ensureUserProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      currencyCode: "USD",
      monthlyIncomeGoalCents: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update mirroring BudgetRepository.updateCurrency
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "EUR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can read own profile, cannot list /users
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Cross-user isolation: Bob cannot read or update Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "GBP",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "GBP",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid currency code & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "ZZZ",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "GBP",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- TRANSACTIONS SUBCOLLECTION TESTS ---

test("Transactions: Kotlin-mirrored create, query, partial update, note clear, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_groceries_1");

  // Create without optional note (mirrors .filterValues { it != null })
  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      title: "Whole Foods Market",
      type: "EXPENSE",
      category: "GROCERIES",
      amountCents: 6425,
      monthKey: "2026-12",
      transactionDateMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create income with optional note
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_salary_1")
      .set({
        userId: ALICE_UID,
        title: "December Paycheck",
        type: "INCOME",
        category: "SALARY",
        amountCents: 450000,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        note: "Direct deposit",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Query mirroring BudgetRepository.observeTransactionsForMonth
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .where("monthKey", "==", "2026-12")
      .get()
  );

  // Partial update adding note (mirrors BudgetRepository.updateTransaction)
  await assertSucceeds(
    txRef.update({
      title: "Trader Joe's",
      type: "EXPENSE",
      category: "GROCERIES",
      amountCents: 5890,
      monthKey: "2026-12",
      transactionDateMillis: Date.now(),
      note: "Weekly produce",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete succeeds for owner
  await assertSucceeds(txRef.delete());
});

test("Transactions: negative security, cross-user, schema, and Red Team checks fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Seed Bob's transaction
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx_1")
      .set({
        userId: BOB_UID,
        title: "Bob Rent",
        type: "EXPENSE",
        category: "HOUSING",
        amountCents: 150000,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      });
  });

  // Cross-user isolation
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").doc("bob_tx_1").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .where("monthKey", "==", "2026-12")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").doc("bob_tx_1").delete()
  );

  // Reject mismatched type/category (EXPENSE with SALARY)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad_cat")
      .set({
        userId: ALICE_UID,
        title: "Invalid mix",
        type: "EXPENSE",
        category: "SALARY",
        amountCents: 500,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject redundant @DocumentId `id` field in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_extra_id")
      .set({
        id: "tx_extra_id",
        userId: ALICE_UID,
        title: "Has id field",
        type: "EXPENSE",
        category: "DINING",
        amountCents: 1200,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject zero/negative amount and invalid monthKey
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_zero")
      .set({
        userId: ALICE_UID,
        title: "Zero",
        type: "EXPENSE",
        category: "DINING",
        amountCents: 0,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad_month")
      .set({
        userId: ALICE_UID,
        title: "Bad month",
        type: "EXPENSE",
        category: "DINING",
        amountCents: 1000,
        monthKey: "2026-13",
        transactionDateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject spoofed userId
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_spoof")
      .set({
        userId: BOB_UID,
        title: "Spoof",
        type: "EXPENSE",
        category: "DINING",
        amountCents: 1000,
        monthKey: "2026-12",
        transactionDateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );
});

// --- CATEGORY BUDGETS SUBCOLLECTION TESTS ---

test("Budgets: Kotlin-mirrored create, update, query, delete, and immutability checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const budgetRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("budgets")
    .doc("2026-12_GROCERIES");

  // Create mirroring BudgetRepository.upsertBudget
  await assertSucceeds(
    budgetRef.set({
      userId: ALICE_UID,
      category: "GROCERIES",
      monthKey: "2026-12",
      limitCents: 60000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Query mirroring BudgetRepository.observeBudgetsForMonth
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("budgets")
      .where("monthKey", "==", "2026-12")
      .get()
  );

  // Partial update changing limitCents only
  await assertSucceeds(
    budgetRef.update({
      limitCents: 75000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable category or monthKey
  await assertFails(
    budgetRef.update({
      category: "DINING",
      limitCents: 75000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    budgetRef.update({
      monthKey: "2027-01",
      limitCents: 75000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject income category for budget limit
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("budgets")
      .doc("2026-12_SALARY")
      .set({
        userId: ALICE_UID,
        category: "SALARY",
        monthKey: "2026-12",
        limitCents: 100000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_GROCERIES").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_GROCERIES").delete()
  );

  // Delete succeeds for owner
  await assertSucceeds(budgetRef.delete());
});
