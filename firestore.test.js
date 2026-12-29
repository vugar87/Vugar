const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_vugar_1";
const OTHER_UID = "other_user_2";
const SHARE_ID = "idob-share-9f8e7d6c5b4a";
const MONTH_KEY = "2026-12";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function makeBoardPayload(ownerUid, shareEnabled = true, created = pastDate(10000), updated = pastDate(2000)) {
  return {
    ownerUid,
    title: "IDOB Sayılar",
    shareEnabled,
    members: [
      { id: 1, name: "Aslı", displayOrder: 1 },
      { id: 2, name: "Ezgi", displayOrder: 2 },
    ],
    monthKeys: [MONTH_KEY],
    memberTotals: { "1": 5, "2": 3 },
    memberActiveDays: { "1": 3, "2": 2 },
    memberSingleDays: { "1": 1, "2": 1 },
    memberDoubleDays: { "1": 2, "2": 1 },
    allTimeGrandTotal: 8,
    allTimeActiveDays: 3,
    allTimeFirstDate: "2026-12-01",
    allTimeLastDate: "2026-12-10",
    createdAt: created,
    updatedAt: updated,
  };
}

function makeMonthPayload(ownerUid, created = pastDate(10000), updated = pastDate(2000)) {
  return {
    ownerUid,
    year: 2026,
    month: 12,
    daysInMonth: 31,
    grandTotal: 8,
    counts: { "1_1": 2, "1_5": 1, "1_10": 2, "2_1": 1, "2_10": 2 },
    createdAt: created,
    updatedAt: updated,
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

test("users/{userId}: strictly private to owner", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      shareId: SHARE_ID,
      shareEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).get());
  await assertFails(otherDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(ownerDb.collection("users").get());

  // Partial update preserves createdAt
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).update({
      shareEnabled: false,
      updatedAt: pastDate(1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("sharedBoards: owner writes, unlisted read-only get allowed when enabled, no anonymous list", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).set(makeBoardPayload(OWNER_UID, true, created, created))
  );
  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY)
      .set(makeMonthPayload(OWNER_UID, created, created))
  );

  // Unauthenticated Safari web viewer can GET specific board and month when shareEnabled == true
  await assertSucceeds(unauthDb.collection("sharedBoards").doc(SHARE_ID).get());
  await assertSucceeds(
    unauthDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY).get()
  );

  // Unauthenticated viewer CANNOT list boards, list months, create, update, or delete
  await assertFails(unauthDb.collection("sharedBoards").get());
  await assertFails(
    unauthDb.collection("sharedBoards").doc(SHARE_ID).collection("months").get()
  );
  await assertFails(
    unauthDb.collection("sharedBoards").doc(SHARE_ID).update({ title: "Hacked", updatedAt: pastDate(1000) })
  );
  await assertFails(
    unauthDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY)
      .update({ grandTotal: 999, updatedAt: pastDate(1000) })
  );
  await assertFails(unauthDb.collection("sharedBoards").doc(SHARE_ID).delete());

  // Other signed-in user CANNOT modify or delete owner's board
  await assertFails(
    otherDb.collection("sharedBoards").doc(SHARE_ID).update({ title: "Hijacked", updatedAt: pastDate(1000) })
  );
  await assertFails(
    otherDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY).delete()
  );
  await assertFails(otherDb.collection("sharedBoards").get());

  // Owner filtered query succeeds
  await assertSucceeds(
    ownerDb.collection("sharedBoards").where("ownerUid", "==", OWNER_UID).get()
  );
});

test("sharedBoards: disabling shareEnabled blocks unauthenticated viewer immediately", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).set(makeBoardPayload(OWNER_UID, true, created, created))
  );
  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY)
      .set(makeMonthPayload(OWNER_UID, created, created))
  );

  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).update({
      shareEnabled: false,
      updatedAt: pastDate(1000),
    })
  );

  // Unauthenticated reads are now blocked on both board and months
  await assertFails(unauthDb.collection("sharedBoards").doc(SHARE_ID).get());
  await assertFails(
    unauthDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY).get()
  );

  // Owner can still read and re-enable
  await assertSucceeds(ownerDb.collection("sharedBoards").doc(SHARE_ID).get());
  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc(MONTH_KEY).get()
  );
});

test("sharedBoards: rejects tampered timestamps, ownerUid spoofing, and invalid payloads", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const created = pastDate(10000);

  // Reject future timestamp
  await assertFails(
    ownerDb.collection("sharedBoards").doc(SHARE_ID)
      .set(makeBoardPayload(OWNER_UID, true, new Date(Date.now() + 60000), new Date(Date.now() + 60000)))
  );

  // Reject spoofed ownerUid
  await assertFails(
    ownerDb.collection("sharedBoards").doc(SHARE_ID)
      .set(makeBoardPayload(OTHER_UID, true, created, created))
  );

  // Reject short shareId
  await assertFails(
    ownerDb.collection("sharedBoards").doc("short")
      .set(makeBoardPayload(OWNER_UID, true, created, created))
  );

  // Reject extra ghost field on create
  await assertFails(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).set({
      ...makeBoardPayload(OWNER_UID, true, created, created),
      evilField: "nope",
    })
  );

  // Create valid board then test invalid month key & createdAt mutation
  await assertSucceeds(
    ownerDb.collection("sharedBoards").doc(SHARE_ID)
      .set(makeBoardPayload(OWNER_UID, true, created, created))
  );
  await assertFails(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).collection("months").doc("2026-13")
      .set(makeMonthPayload(OWNER_UID, created, created))
  );
  await assertFails(
    ownerDb.collection("sharedBoards").doc(SHARE_ID).update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});
