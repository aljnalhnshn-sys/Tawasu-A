const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice123";
const BOB_UID = "bob456";
const CHARLIE_UID = "charlie789";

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

test("Unauthenticated user cannot read or write users, usernames, or chats", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").limit(10).get());
  await assertFails(unauthDb.collection("usernames").doc("alice_1").get());
  await assertFails(unauthDb.collection("chats").get());
});

test("Atomic username reservation and profile creation prevent duplicates and case collisions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice atomically reserves alice_dev and creates her profile + private PII doc
  const aliceBatch = aliceDb.batch();
  aliceBatch.set(aliceDb.collection("usernames").doc("alice_dev"), {
    uid: ALICE_UID,
    username: "Alice_Dev",
    createdAt: now,
  });
  aliceBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
    uid: ALICE_UID,
    username: "Alice_Dev",
    usernameLower: "alice_dev",
    displayName: "Alice",
    photoUrl: "preset:emerald",
    online: true,
    profileCompleted: true,
    lastSeen: now,
    createdAt: now,
    updatedAt: now,
  });
  aliceBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info"),
    {
      uid: ALICE_UID,
      email: "alice@example.com",
      updatedAt: now,
    }
  );
  await assertSucceeds(aliceBatch.commit());

  // Bob cannot hijack ALICE_DEV / alice_dev
  const bobHijack = bobDb.batch();
  bobHijack.set(bobDb.collection("usernames").doc("alice_dev"), {
    uid: BOB_UID,
    username: "ALICE_DEV",
    createdAt: now,
  });
  await assertFails(bobHijack.commit());

  // Bob cannot read Alice's private PII (email)
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Bob CAN search users with bounded limit (matches Kotlin searchUsersByUsername)
  await assertSucceeds(
    bobDb
      .collection("users")
      .orderBy("usernameLower", "asc")
      .startAt("alice")
      .endAt("alice\uf8ff")
      .limit(25)
      .get()
  );

  // Unbounded list on /users fails
  await assertFails(bobDb.collection("users").get());
});

test("Direct 1:1 chats and messages isolate participants, enforce senderId, and respect blocks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const later = new Date(Date.now() - 1000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  // Create chat between Alice and Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice sends a text message and updates chat summary
  const sendBatch = aliceDb.batch();
  sendBatch.set(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg1"),
    {
      chatId,
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      type: "TEXT",
      text: "مرحبا بوب",
      status: "SENT",
      hiddenForUids: [],
      createdAt: now,
    }
  );
  sendBatch.update(aliceDb.collection("chats").doc(chatId), {
    lastMessageText: "مرحبا بوب",
    lastMessageType: "TEXT",
    lastMessageSenderId: ALICE_UID,
    lastMessageStatus: "SENT",
    lastMessageAt: now,
    updatedAt: now,
  });
  await assertSucceeds(sendBatch.commit());

  // Charlie (non-participant) cannot read chat or list/get messages in any way
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").get()
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .orderBy("createdAt", "desc")
      .limit(30)
      .get()
  );

  // Bob (recipient) can list messages using single-field orderBy (no composite index needed)
  const bobMessages = await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .orderBy("createdAt", "desc")
      .limit(30)
      .get()
  );
  assert.equal(bobMessages.size, 1);

  // Bob marks message DELIVERED then READ and updates chat summary
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg1").update({
      status: "DELIVERED",
      deliveredAt: later,
    })
  );
  const readBatch = bobDb.batch();
  readBatch.update(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg1"),
    {
      status: "READ",
      readAt: later,
    }
  );
  readBatch.update(bobDb.collection("chats").doc(chatId), {
    lastMessageStatus: "READ",
    updatedAt: later,
  });
  await assertSucceeds(readBatch.commit());

  // Bob cannot spoof senderId as Alice
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("spoof").set({
      chatId,
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      type: "TEXT",
      text: "Spoofed!",
      status: "SENT",
      hiddenForUids: [],
      createdAt: later,
    })
  );

  // Alice blocks Bob -> Bob can no longer send messages in that chat
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocks").doc(BOB_UID).set({
      blockerUid: ALICE_UID,
      blockedUid: BOB_UID,
      blockedUsername: "bob_dev",
      createdAt: later,
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("blocked_msg").set({
      chatId,
      participantUids: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      recipientId: ALICE_UID,
      type: "TEXT",
      text: "Should be blocked",
      status: "SENT",
      hiddenForUids: [],
      createdAt: later,
    })
  );
});

test("Kotlin repository queries (conversations, ordered messages), hideMessageForSelf, and profile avatar update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const later = new Date(Date.now() - 1000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  const setupBatch = aliceDb.batch();
  setupBatch.set(aliceDb.collection("usernames").doc("alice_dev"), {
    uid: ALICE_UID,
    username: "Alice_Dev",
    createdAt: now,
  });
  setupBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
    uid: ALICE_UID,
    username: "Alice_Dev",
    usernameLower: "alice_dev",
    displayName: "Alice",
    photoUrl: "preset:emerald",
    online: true,
    profileCompleted: true,
    lastSeen: now,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(setupBatch.commit());

  // Alice updates displayName and local preset avatar
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      photoUrl: "preset:teal",
      updatedAt: later,
    })
  );

  // Alice cannot change immutable username via update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "HackedName",
      usernameLower: "hackedname",
      updatedAt: later,
    })
  );

  // Empty text message is rejected
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("empty").set({
      chatId,
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      type: "TEXT",
      text: "",
      status: "SENT",
      hiddenForUids: [],
      createdAt: now,
    })
  );

  // Valid text message succeeds
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg1").set({
      chatId,
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      type: "TEXT",
      text: "Hello from Spark!",
      status: "SENT",
      hiddenForUids: [],
      createdAt: now,
    })
  );

  // Matches FirestoreChatRepository.observeConversations
  await assertSucceeds(
    aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get()
  );

  // Matches FirestoreChatRepository.hideMessageForSelf
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg1").update({
      hiddenForUids: [ALICE_UID],
    })
  );
});
