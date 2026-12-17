const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";
const ALICE_ZYNK_ID = "80508762";
const BOB_ZYNK_ID = "41920384";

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

test("Unauthenticated users cannot read or write any Zynk collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("zynkIds").doc(ALICE_ZYNK_ID).get());
  await assertFails(unauth.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("stories").where("visibleToUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("calls").where("memberUids", "array-contains", ALICE_UID).get());
});

test("User profile & 8-digit Zynk ID uniqueness + cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Alice creates her profile and reserves 8-digit ID
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      zynkId: ALICE_ZYNK_ID,
      username: "Yasser",
      bio: "Encrypted by Zynk",
      passwordHash: "salt$pbkdf2hash1234567890",
      online: true,
      lastSeenPrivacy: "EVERYONE",
      avatarPrivacy: "EVERYONE",
      readReceiptsEnabled: true,
      callsPrivacy: "EVERYONE",
      autoReplyEnabled: false,
      dataSaverEnabled: false,
      blockedUids: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("zynkIds").doc(ALICE_ZYNK_ID).set({
      uid: ALICE_UID,
      zynkId: ALICE_ZYNK_ID,
      username: "Yasser",
      bio: "Encrypted by Zynk",
      online: true,
      lastSeenPrivacy: "EVERYONE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob can look up Alice's public 8-digit ID entry, but CANNOT read Alice's private /users doc
  await assertSucceeds(bob.collection("zynkIds").doc(ALICE_ZYNK_ID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Bob cannot hijack Alice's 8-digit ID or mutate Alice's profile
  await assertFails(
    bob.collection("zynkIds").doc(ALICE_ZYNK_ID).set({
      uid: BOB_UID,
      zynkId: ALICE_ZYNK_ID,
      username: "Spoofer",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      zynkId: "99999999", // immutable zynkId must be blocked
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update on Alice's profile succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      bio: "Updated bio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      bio: "Future tamper",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("User sessions, contacts, and reports are strictly owner-scoped", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      deviceName: "Pixel 9 Pro",
      platform: "Android 16",
      current: true,
      loginAlertAck: true,
      lastActiveAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("sessions").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      contactUid: BOB_UID,
      zynkId: BOB_ZYNK_ID,
      username: "Bob",
      verified: true,
      safetyNumber: "12345 67890",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("contacts").get());
});

test("Conversations & messages enforce membership, denormalized list queries, and sender-only edit", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  const chatRef = alice.collection("conversations").doc("chat_1");
  // Checking existence before creating a new DM/Secret chat must succeed when resource == null
  await assertSucceeds(chatRef.get());
  await assertSucceeds(
    chatRef.set({
      type: "SECRET",
      title: "Secret Chat",
      creatorUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      pinnedByUids: [],
      archivedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      disappearingSeconds: 60,
      publicChannel: false,
      lastMessagePreview: "Encrypted session started",
      lastMessageSenderUid: ALICE_UID,
      lastMessageAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Scoped member queries succeed; unfiltered queries fail
  await assertSucceeds(
    bob.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bob.collection("conversations").get());
  await assertFails(charlie.collection("conversations").doc("chat_1").get());

  // Alice sends a message with denormalized memberUids
  const msgRef = chatRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      chatId: "chat_1",
      senderUid: ALICE_UID,
      senderZynkId: ALICE_ZYNK_ID,
      senderName: "Yasser",
      memberUids: [ALICE_UID, BOB_UID],
      publicChannel: false,
      type: "ENCRYPTED",
      body: "",
      ciphertext: "ZmFrZUNpcGhlcnRleHQ=",
      iv: "ZmFrZUlWMTIz",
      reactions: {},
      status: "SENT",
      edited: false,
      deletedForAll: false,
      expiresAtMillis: 0,
      scheduledForMillis: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob reads via memberUids query and marks message READ
  await assertSucceeds(
    bob.collection("conversations").doc("chat_1").collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bob.collection("conversations").doc("chat_1").collection("messages").doc("msg_1").update({
      status: "READ",
      reactions: { [BOB_UID]: "🔥" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob CANNOT edit Alice's message text; Charlie cannot read it
  await assertFails(
    bob.collection("conversations").doc("chat_1").collection("messages").doc("msg_1").update({
      ciphertext: "hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    charlie.collection("conversations").doc("chat_1").collection("messages").doc("msg_1").get()
  );
});

test("Stories & Calls enforce visibleToUids, memberUids, and call terminal state locking", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("stories").doc("story_1").set({
      authorUid: ALICE_UID,
      authorName: "Yasser",
      authorZynkId: ALICE_ZYNK_ID,
      caption: "Hello Zynk!",
      bgGradientId: "aurora",
      visibleToUids: [ALICE_UID, BOB_UID],
      viewerUids: [],
      expiresAtMillis: Date.now() + 86400000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bob.collection("stories").where("visibleToUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlie.collection("stories").doc("story_1").get());

  // Call lifecycle + terminal lock
  const callRef = alice.collection("calls").doc("call_1");
  await assertSucceeds(
    callRef.set({
      callerUid: ALICE_UID,
      callerName: "Yasser",
      callerZynkId: ALICE_ZYNK_ID,
      memberUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      offerSdp: "v=0...",
      durationSeconds: 0,
      qualityScore: 5,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bob.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSeconds: 42,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Once ENDED, further updates must be rejected
  await assertFails(
    alice.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
