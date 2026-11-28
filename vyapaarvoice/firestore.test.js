const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_123";
const BOB_UID = "bob_shop_456";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "SALE",
      partyOrProduct: "Milk Packets",
      quantity: 10,
      amount: 300,
      description: "Sold 10 milk packets",
      languageCode: "en-IN",
      sampleData: false,
      timestampMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, read, list, update, and delete transactions with Kotlin-aligned payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const txRef = aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_milk_1");

  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      type: "SALE",
      partyOrProduct: "Nandini Milk Packets",
      quantity: 10,
      unit: "packets",
      amount: 300.0,
      description: "Today I sold 10 milk packets for 300 rupees.",
      languageCode: "en-IN",
      sampleData: false,
      timestampMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  await assertSucceeds(
    txRef.update({
      amount: 320.0,
      description: "Updated amount",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    txRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & @DocumentId 'id' inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad_id").set({
      id: "tx_bad_id",
      userId: ALICE_UID,
      type: "SALE",
      partyOrProduct: "Sugar",
      quantity: 2,
      amount: 90,
      description: "Sugar",
      languageCode: "en-IN",
      sampleData: false,
      timestampMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative/zero amount or invalid type
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_zero").set({
      userId: ALICE_UID,
      type: "SALE",
      partyOrProduct: "Sugar",
      quantity: 2,
      amount: 0,
      description: "Zero",
      languageCode: "en-IN",
      sampleData: false,
      timestampMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_future").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      partyOrProduct: "Transport",
      quantity: 0,
      amount: 200,
      description: "Auto",
      languageCode: "hi-IN",
      sampleData: false,
      timestampMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(txRef.delete());
});

test("Owner can manage products, customers, and settings; cross-user access is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      shopName: "Lakshmi Kirana Store",
      preferredLanguage: "kn-IN",
      ttsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Toor Dal",
      quantity: 12,
      minStockLevel: 5,
      sellingPrice: 145.0,
      unit: "kg",
      sampleData: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Ramesh",
      phone: "9876543210",
      pendingBalance: 500.0,
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or write Alice's data
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      pendingBalance: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").delete()
  );
});
