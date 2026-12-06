const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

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

// --- 1. Private User Accounts (/users/{userId}) ---

test("Users: owner can create/read/update private account; unauthenticated & cross-user fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "en",
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredLanguage: "bn",
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner read & partial update
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "en",
      blockedUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write rejected (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked" }));

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "FutureAlice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// --- 2. Public Discoverable Profiles (/profiles/{profileId}) ---

test("Profiles: discoverable query succeeds; hidden profiles and cross-user writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ananya",
      bio: "Free music & video hangouts",
      category: "Music",
      country: "Bangladesh",
      avatarKey: "south_asian",
      discoverable: true,
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private non-discoverable profile for Charlie
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("profiles").doc(CHARLIE_UID).set({
      userId: CHARLIE_UID,
      displayName: "Charlie",
      category: "Chat",
      discoverable: false,
      online: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Filtered query matches Kotlin: collection("profiles").whereEqualTo("discoverable", true)
  await assertSucceeds(bobDb.collection("profiles").where("discoverable", "==", true).get());
  // Unfiltered query must fail
  await assertFails(bobDb.collection("profiles").get());
  // Cannot read non-discoverable profile
  await assertFails(bobDb.collection("profiles").doc(CHARLIE_UID).get());
  // Cannot overwrite another user's profile
  await assertFails(bobDb.collection("profiles").doc(ALICE_UID).update({ displayName: "Fake" }));
});

// --- 3. Live Rooms & Live Chat Messages (/rooms/{roomId} & /messages/{messageId}) ---

test("Rooms & Chat: host lifecycle, viewer reaction, chat, terminal state lock, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 4000);

  // Host creates live room (no "id" field since Kotlin uses @DocumentId)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").set({
      hostId: ALICE_UID,
      hostName: "Ananya",
      title: "Evening Acoustic & Free Chat",
      category: "Music",
      coverKey: "south_asian",
      roomCode: "LUM101",
      status: "live",
      viewerCount: 1,
      likeCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject extra @DocumentId "id" field
  await assertFails(
    aliceDb.collection("rooms").doc("room_extra").set({
      id: "room_extra",
      hostId: ALICE_UID,
      hostName: "Ananya",
      title: "Bad Room",
      category: "Chat",
      coverKey: "south_asian",
      roomCode: "LUM102",
      status: "live",
      viewerCount: 1,
      likeCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned query: status == "live"
  await assertSucceeds(bobDb.collection("rooms").where("status", "==", "live").get());
  // Unfiltered rooms list fails
  await assertFails(bobDb.collection("rooms").get());

  // Viewer sends free reaction (likeCount) & chat message
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Viewer cannot hijack room title
  await assertFails(
    bobDb.collection("rooms").doc("room_1").update({
      title: "Hijacked Title",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("messages").doc("msg_1").set({
      roomId: "room_1",
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Hello everyone!",
      messageType: "chat",
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // Chat list aligned query: where("roomId", "==", "room_1")
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("messages").where("roomId", "==", "room_1").get()
  );

  // Host ends room -> terminal state locked
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").update({
      status: "ended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot update or chat after room ended
  await assertFails(
    aliceDb.collection("rooms").doc("room_1").update({
      status: "live",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("room_1").collection("messages").doc("msg_2").set({
      roomId: "room_1",
      senderId: BOB_UID,
      senderName: "Bob",
      text: "After end",
      messageType: "chat",
      createdAt: new Date(Date.now() - 500),
    })
  );
});

// --- 4. 1-on-1 Video Calls & ICE Candidates (/calls/{callId}) ---

test("VideoCalls: caller initiates, callee joins by code or answers, ICE candidates scoped to participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Ananya",
      calleeId: "",
      calleeName: "",
      callCode: "FREE99",
      participantUids: [ALICE_UID],
      status: "waiting",
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob looks up waiting call by code
  await assertSucceeds(
    bobDb.collection("calls").where("callCode", "==", "FREE99").where("status", "==", "waiting").get()
  );

  // Bob joins waiting call
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      status: "active",
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Both participants exchange ICE candidates
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").set({
      callId: "call_1",
      senderId: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.2 50000 typ host",
      createdAt: new Date(Date.now() - 1500),
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("candidates")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Non-participant Charlie cannot read call, cand_1 doc, unfiltered list, or Alice's candidates
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertFails(charlieDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").get());
  await assertFails(charlieDb.collection("calls").doc("call_1").collection("candidates").get());
  await assertFails(
    charlieDb.collection("calls").doc("call_1").collection("candidates")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );

  // End call -> terminal state locked
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "active",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- 5. Safety Reports (/reports/{reportId}) ---

test("Reports: user can submit report and read own reports; cannot read others or mutate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetId: "room_1",
      targetType: "room",
      reason: "Spam behavior",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("reports").where("reporterId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertFails(aliceDb.collection("reports").doc("rep_1").update({ reason: "Edited" }));
});
