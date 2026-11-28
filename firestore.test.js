const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_1";
const BOB_UID = "bob_coop_2";
const EVE_UID = "eve_intruder_3";
const ROOM_CODE = "4821";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeRoomPayload(hostId, nowDate) {
  return {
    roomCode: ROOM_CODE,
    hostId,
    hostName: "Gustavo",
    nightNumber: 1,
    difficulty: "SURVIVOR",
    status: "waiting",
    memberUids: [hostId],
    doorClosed: false,
    lightOn: true,
    breakerFixed: true,
    tvDistracted: false,
    routerHacked: false,
    fridgeRaided: false,
    friendsFridgeRaided: false,
    microwaveUsed: false,
    fireAlarmActive: false,
    drawerLooted: false,
    energyDrinkUsed: false,
    carKeysCollected: false,
    ifoodCollected: false,
    arcadePlayed: false,
    cleibitosLeft: 4,
    resultMessage: "",
    createdAt: nowDate,
    updatedAt: nowDate,
  };
}

function makePlayerPayload(uid, name, memberUids, nowDate, downed = false) {
  return {
    userId: uid,
    displayName: name,
    memberUids,
    x: 3.8,
    y: 8.4,
    yaw: 0.0,
    room: "BEDROOM",
    hiding: false,
    alive: true,
    downed,
    battery: 100,
    hunger: 12,
    lastAction: "Pronto",
    rescuedBy: "",
    createdAt: nowDate,
    updatedAt: nowDate,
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

test("Unauthenticated users cannot read, list, or create rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, past)));
});

test("Host creates room, second player joins, and both play & sync shared house objectives", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const t1 = new Date(Date.now() - 5000);
  const t2 = new Date(Date.now() - 2000);

  // Host creates room 4821
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, t1))
  );

  // Bob queries room by direct get and joins
  await assertSucceeds(bobDb.collection("rooms").doc(ROOM_CODE).get());
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: t2,
    })
  );

  // Unfiltered list on rooms must fail; filtered memberUids query succeeds
  await assertFails(eveDb.collection("rooms").get());
  await assertSucceeds(bobDb.collection("rooms").where("memberUids", "array-contains", BOB_UID).get());

  // Host starts game
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      status: "playing",
      nightNumber: 5,
      breakerFixed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob fixes breaker in shared world
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      breakerFixed: true,
      lightOn: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-member Eve cannot hijack shared house state
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).update({
      fridgeRaided: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Co-op players sync 3D position, revive downed teammate, and send help events", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const t1 = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, t1))
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  const members = [ALICE_UID, BOB_UID];
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(ALICE_UID)
      .set(makePlayerPayload(ALICE_UID, "Gustavo", members, t1, true))
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(BOB_UID)
      .set(makePlayerPayload(BOB_UID, "Amigo", members, t1, false))
  );

  // Bob revives downed Alice!
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(ALICE_UID).update({
      downed: false,
      alive: true,
      rescuedBy: BOB_UID,
      lastAction: "Resgatado por Amigo!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Eve cannot overwrite Alice's player doc
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(ALICE_UID).update({
      alive: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob sends Battery transfer help event to Alice
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("events").doc("evt_1").set({
      senderId: BOB_UID,
      senderName: "Amigo",
      targetUserId: ALICE_UID,
      memberUids: members,
      eventType: "GIVE_BATTERY",
      amount: 20,
      message: "Enviou +20% de bateria!",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Filtered memberUids list on players & events works for Alice
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("players")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("events")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Reject shadow fields, oversized strings, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const future = new Date(Date.now() + 60000);

  // Ghost field 'id' rejected
  const badRoom = makeRoomPayload(ALICE_UID, past);
  badRoom.id = ROOM_CODE;
  await assertFails(aliceDb.collection("rooms").doc(ROOM_CODE).set(badRoom));

  // Future timestamp rejected
  await assertFails(aliceDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, future)));

  // Valid create then tamper createdAt rejected
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, past)));
  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
