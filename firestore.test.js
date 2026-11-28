const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_op_1";
const BOB_UID = "bob_op_2";
const ADMIN_UID = "admin_op_0";
const ADMIN_EMAIL = "imamrahmayadi1650@gmail.com";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("progress").doc(ALICE_UID).get());
  await assertFails(unauth.collection("scores").where("isAdmin", "==", false).get());
  await assertFails(
    unauth.collection("scores").doc("score_unauth").set({
      userId: ALICE_UID,
      callsign: "Guest",
      missionId: "m01",
      rank: "A",
      score: 1200,
      elapsedSec: 95,
      roeMode: "DYNAMIC",
      isAdmin: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Standard user can create/read/update own profile but cannot self-escalate to isAdmin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Attempt self-escalation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      callsign: "Reyes",
      isAdmin: true,
      mustChangePassword: false,
      adminFullArsenal: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Valid non-admin profile succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      callsign: "Reyes",
      isAdmin: false,
      mustChangePassword: false,
      adminFullArsenal: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Partial update of callsign succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      callsign: "Whitfield",
      updatedAt: pastDate(1000),
    })
  );

  // Escalation on update fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Listing all users fails for non-admin
  await assertFails(aliceDb.collection("users").get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(
    spoofDb.collection("users").doc("spoof_1").set({
      userId: "spoof_1",
      email: ADMIN_EMAIL,
      displayName: "Spoof",
      callsign: "Spoof",
      isAdmin: true,
      mustChangePassword: true,
      adminFullArsenal: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(spoofDb.collection("users").get());
});

test("Cross-user isolation on users and progress", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("progress").doc(BOB_UID).set({
      userId: BOB_UID,
      careerDay: 3,
      credits: 900,
      unlockedItems: ["vantor_ks9"],
      unlockedMissions: ["m01", "m02"],
      missionRanks: { m01: "A" },
      operatorLevels: { reyes: 2 },
      operatorXp: { reyes: 260 },
      selectedSquadIds: ["reyes", "okafor", "whitfield"],
      loadout: { primaryId: "vantor_ks9" },
      appearance: { customName: "Bob" },
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("progress").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("progress").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("progress").get());

  // Scoped query for Alice succeeds
  await assertSucceeds(aliceDb.collection("progress").where("userId", "==", ALICE_UID).get());
});

test("Leaderboard public query excludes admin scores while unfiltered fails for non-admin", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("scores").doc("s_pub").set({
      userId: BOB_UID,
      callsign: "Okafor",
      missionId: "m01",
      rank: "S",
      score: 1850,
      elapsedSec: 110,
      roeMode: "NON_LETHAL",
      isAdmin: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
    await db.collection("scores").doc("s_adm").set({
      userId: ADMIN_UID,
      callsign: "Command",
      missionId: "m01",
      rank: "S",
      score: 9999,
      elapsedSec: 40,
      roeMode: "DYNAMIC",
      isAdmin: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("scores").where("isAdmin", "==", false).get());
  await assertFails(aliceDb.collection("scores").get());
  await assertFails(aliceDb.collection("scores").doc("s_pub").delete());
});

test("Verified bootstrapped admin can list users, reset user progress, toggle adminFullArsenal, and delete scores", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      callsign: "Reyes",
      isAdmin: false,
      mustChangePassword: false,
      adminFullArsenal: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
    await db.collection("progress").doc(ALICE_UID).set({
      userId: ALICE_UID,
      careerDay: 5,
      credits: 2000,
      unlockedItems: ["vantor_ks9"],
      unlockedMissions: ["m01", "m02"],
      missionRanks: { m01: "S" },
      operatorLevels: { reyes: 3 },
      operatorXp: { reyes: 500 },
      selectedSquadIds: ["reyes", "okafor", "whitfield"],
      loadout: { primaryId: "vantor_ks9" },
      appearance: { customName: "Alice" },
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
    await db.collection("scores").doc("s_bad").set({
      userId: BOB_UID,
      callsign: "Cheater",
      missionId: "m01",
      rank: "S",
      score: 499000,
      elapsedSec: 1,
      roeMode: "LETHAL",
      isAdmin: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Command Admin",
      callsign: "Caldwell",
      isAdmin: true,
      mustChangePassword: true,
      adminFullArsenal: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).update({
      adminFullArsenal: true,
      mustChangePassword: false,
      adminPassHash: "sha256_salt_hash_example",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(adminDb.collection("progress").doc(ALICE_UID).delete());
  await assertSucceeds(adminDb.collection("scores").doc("s_bad").delete());
});
