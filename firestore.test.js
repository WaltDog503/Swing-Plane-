const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_golfer_123";
const BOB_UID = "bob_golfer_456";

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

function validSwingPayload(uid, now) {
  return {
    userId: uid,
    title: "7-Iron DTL Practice",
    sourceType: "PRACTICE_DTL",
    cameraAngle: "DOWN_THE_LINE",
    club: "IRON_7",
    durationMs: 2400,
    notes: "Maintain spine angle through P7 impact.",
    annotations: [
      {
        id: "ann_1",
        type: "LINE",
        colorArgb: 4282116226,
        strokeWidthDp: 3.0,
        dashed: false,
        showMeasurement: true,
        points: [
          { x: 0.66, y: 0.84 },
          { x: 0.22, y: 0.36 },
        ],
      },
    ],
    bookmarks: [
      {
        id: "bm_1",
        label: "P7 Impact",
        positionMs: 1580,
        colorArgb: 4294924895,
      },
    ],
    createdAt: now,
    updatedAt: now,
  };
}

function validRangePayload(uid, now) {
  return {
    userId: uid,
    name: "Pebble Bay Driving Range",
    latitude: 36.5683,
    longitude: -121.9506,
    notes: "Bay 12 has level mat and clean twilight lighting.",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: cannot read or write swings or ranges", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("swings").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_1")
      .set(validSwingPayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("ranges").get()
  );
});

test("Authenticated owner: valid Kotlin swing create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create without @DocumentId 'id' field
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_1")
      .set(validSwingPayload(ALICE_UID, created))
  );

  // Scoped subcollection list query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("swings").get()
  );

  // Partial update preserving immutable createdAt & userId
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_1")
      .update({
        title: "Driver DTL Session",
        club: "DRIVER",
        notes: "Shallowed shaft nicely on transition.",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Delete own session
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_1")
      .delete()
  );
});

test("Security bounds: reject cross-user access, ghost fields, immutable mutation, future timestamp", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("swings")
      .doc("bob_swing")
      .set(validSwingPayload(BOB_UID, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Cross-user read/list/update/delete denied
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("swings")
      .doc("bob_swing")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("swings").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("swings")
      .doc("bob_swing")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );

  // Ghost field ('id' or 'isAdmin') rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_ghost")
      .set({ ...validSwingPayload(ALICE_UID, created), id: "swing_ghost" })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_future")
      .set(validSwingPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Invalid club enum rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_bad_enum")
      .set({ ...validSwingPayload(ALICE_UID, created), club: "INVALID_CLUB" })
  );

  // Immutable createdAt mutation rejected on update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_immut")
      .set(validSwingPayload(ALICE_UID, created))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("swings")
      .doc("swing_immut")
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Practice ranges collection: owner CRUD succeeds and invalid coords / cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ranges")
      .doc("range_1")
      .set(validRangePayload(ALICE_UID, now))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ranges").get()
  );

  // Cross-user read denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ranges")
      .doc("range_1")
      .get()
  );

  // Out-of-bounds latitude rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ranges")
      .doc("range_bad")
      .set({ ...validRangePayload(ALICE_UID, now), latitude: 120.0 })
  );
});

test("Range shots collection: owner create/list/delete succeed and invalid distance / cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 4000);

  const validShot = {
    userId: ALICE_UID,
    club: "IRON_7",
    distanceYards: 162.5,
    offlineYards: -4.2,
    teeLat: 36.5683,
    teeLng: -121.9506,
    landingLat: 36.5696,
    landingLng: -121.9502,
    gpsAccuracyMeters: 4.5,
    trackingMethod: "GPS_MAP_PIN",
    shotShape: "DRAW",
    rangeName: "Pebble Bay Driving Range",
    createdAt: now,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shots").doc("shot_1").set(validShot)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shots").get()
  );

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shots").doc("shot_1").get()
  );

  // Out-of-bounds yardage rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("shots")
      .doc("shot_bad_dist")
      .set({ ...validShot, distanceYards: 900.0 })
  );

  // Delete own shot succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shots").doc("shot_1").delete()
  );
});
