const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_bot_builder";
const BOB_UID = "bob_other_user";
const CAROL_UID = "carol_outsider";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validBotPayload(uid, now) {
  return {
    userId: uid,
    name: "Bakery Order Bot",
    description: "Takes cake orders and answers delivery questions.",
    avatarEmoji: "🎂",
    colorHex: "#00A884",
    greetingMessage: "Hi! Welcome to Sweet Crumb Bakery. How can I help?",
    fallbackMessage: "Sorry, I didn't catch that. Try menu, hours, or order.",
    systemPrompt: "You are a warm bakery assistant helping customers order cakes.",
    mode: "HYBRID",
    tone: "FRIENDLY",
    active: true,
    rules: [
      {
        id: "rule_menu",
        name: "Show Menu",
        keywords: ["menu", "cake", "price"],
        matchType: "CONTAINS",
        replyText: "Our favorites: Chocolate Truffle ($35).",
        quickReplies: ["Order Cake"],
        enabled: true,
        priority: 10,
      },
    ],
    samplePrompts: ["Show me the menu"],
    lastMessageText: "Hi! Welcome to Sweet Crumb Bakery. How can I help?",
    lastMessageAt: now,
    messageCount: 1,
    createdAt: now,
    updatedAt: now,
  };
}

function validPublicProfile(uid, name, handle, now) {
  return {
    userId: uid,
    displayName: name,
    handle,
    statusMessage: "Available on BotCraft",
    colorHex: "#00A884",
    online: true,
    lastSeenAt: now,
    updatedAt: now,
  };
}

function validDirectChat(uidA, uidB, now) {
  const sorted = [uidA, uidB].sort();
  return {
    participantIds: sorted,
    participantNames: { [sorted[0]]: "Alice", [sorted[1]]: "Bob" },
    participantHandles: { [sorted[0]]: "@alice_12", [sorted[1]]: "@bob_34" },
    participantColors: { [sorted[0]]: "#00A884", [sorted[1]]: "#2563EB" },
    lastMessageText: "Hey Bob!",
    lastMessageSenderId: uidA,
    unreadFor: [uidB],
    lastMessageAt: now,
    createdAt: now,
    updatedAt: now,
  };
}

function validDirectMessage(chatId, senderId, participantIds, now, overrides = {}) {
  return {
    chatId,
    senderId,
    senderName: "Alice",
    participantIds,
    text: "Hey, check out my bakery bot!",
    messageKind: "TEXT",
    createdAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot access profiles, bots, direct chats, or AI support", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("publicProfiles").get());
  await assertFails(db.collection("directChats").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("bots").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("aiSupportMessages").get());
});

test("Owner can manage bots and simulator messages cleanly", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const botRef = db.collection("users").doc(ALICE_UID).collection("bots").doc("bot_1");
  await assertSucceeds(botRef.set(validBotPayload(ALICE_UID, now)));
  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("bots").orderBy("updatedAt", "desc").get());
  await assertSucceeds(botRef.update({ active: false, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(botRef.delete());
});

test("Public profiles: owner writes, signed-in users discover, cross-user writes blocked", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, "Alice", "@alice_12", now))
  );
  // Reject email PII leak / ghost field
  await assertFails(
    bobDb.collection("publicProfiles").doc(BOB_UID).set({
      ...validPublicProfile(BOB_UID, "Bob", "@bob_34", now),
      email: "bob@example.com",
    })
  );
  await assertSucceeds(
    bobDb.collection("publicProfiles").doc(BOB_UID).set(validPublicProfile(BOB_UID, "Bob", "@bob_34", now))
  );
  // Discovery works
  await assertSucceeds(aliceDb.collection("publicProfiles").get());
  // Cross-user update fails
  await assertFails(
    aliceDb.collection("publicProfiles").doc(BOB_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Direct chats: participants can chat & mark read; outsider is blocked", async () => {
  const now = new Date(Date.now() - 5000);
  const chatId = [ALICE_UID, BOB_UID].sort().join("_");
  const sorted = [ALICE_UID, BOB_UID].sort();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, "Alice", "@alice_12", now))
  );
  await assertSucceeds(
    bobDb.collection("publicProfiles").doc(BOB_UID).set(validPublicProfile(BOB_UID, "Bob", "@bob_34", now))
  );

  // Alice creates canonical DM + initial message atomically
  const chatRef = aliceDb.collection("directChats").doc(chatId);
  const msgRef = chatRef.collection("messages").doc("msg_1");
  const batch = aliceDb.batch();
  batch.set(chatRef, validDirectChat(ALICE_UID, BOB_UID, now));
  batch.set(msgRef, validDirectMessage(chatId, ALICE_UID, sorted, now));
  await assertSucceeds(batch.commit());

  // Participant filtered queries succeed; unfiltered fails
  await assertSucceeds(
    bobDb.collection("directChats").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("directChats").get());
  await assertSucceeds(
    bobDb.collection("directChats").doc(chatId).collection("messages")
      .where("participantIds", "array-contains", BOB_UID).get()
  );

  // Bob replies with AI-assisted message
  await assertSucceeds(
    bobDb.collection("directChats").doc(chatId).collection("messages").doc("msg_2").set(
      validDirectMessage(chatId, BOB_UID, sorted, new Date(Date.now() - 1000), {
        senderName: "Bob",
        text: "Sounds great, thanks!",
        messageKind: "AI_ASSISTED",
      })
    )
  );

  // Bob cannot spoof senderId as Alice
  await assertFails(
    bobDb.collection("directChats").doc(chatId).collection("messages").doc("msg_spoof").set(
      validDirectMessage(chatId, ALICE_UID, sorted, new Date(Date.now() - 500))
    )
  );

  // Carol (outsider) cannot read chat, direct message doc, or unfiltered messages
  await assertFails(carolDb.collection("directChats").doc(chatId).get());
  await assertFails(
    carolDb.collection("directChats").doc(chatId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    carolDb.collection("directChats").doc(chatId).collection("messages").get()
  );
  const carolSelfFilter = await assertSucceeds(
    carolDb.collection("directChats").doc(chatId).collection("messages")
      .where("participantIds", "array-contains", CAROL_UID).get()
  );
  if (!carolSelfFilter.empty) throw new Error("Carol should see zero messages");

  // Mark read succeeds
  await assertSucceeds(
    bobDb.collection("directChats").doc(chatId).update({
      unreadFor: [],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Sender can delete own message, non-sender cannot
  await assertFails(bobDb.collection("directChats").doc(chatId).collection("messages").doc("msg_1").delete());
  await assertSucceeds(aliceDb.collection("directChats").doc(chatId).collection("messages").doc("msg_1").delete());
});

test("Private Google AI Support messages are strictly owner-scoped and immutable", async () => {
  const now = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const msgRef = aliceDb.collection("users").doc(ALICE_UID).collection("aiSupportMessages").doc("ai_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      sender: "AI",
      text: "Hi! How can I help with your chats or bots?",
      quickReplies: ["Draft a reply", "Build a bot"],
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiSupportMessages").orderBy("createdAt", "asc").get()
  );
  await assertFails(msgRef.update({ text: "Tampered" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("aiSupportMessages").get());
  await assertSucceeds(msgRef.delete());
});
