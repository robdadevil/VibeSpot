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
const HUB_ID = "hub_sky_lounge";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    displayName: "NovaVibe",
    bio: "Exploring rooftops",
    level: 1,
    xp: 0,
    coins: 250,
    kudos: 0,
    spotsVisited: 0,
    skinTone: "#F1C27D",
    hairStyle: "waves",
    hairColor: "#22E4D6",
    eyeColor: "#1C2144",
    outfitId: "outfit_hoodie_cyan",
    accessoryId: "acc_none",
    auraId: "aura_pulse",
    unlockedItems: ["outfit_hoodie_cyan", "outfit_tee_coral", "acc_none", "aura_none", "aura_pulse"],
    createdAt: now,
    updatedAt: now,
  };
}

function validHub(creatorId, now) {
  return {
    creatorId,
    visibility: "PUBLIC",
    name: "Skyline Rooftop",
    description: "Twilight lounge above the city.",
    category: "ROOFTOP",
    latitude: 37.7749,
    longitude: -122.4194,
    cityLabel: "Downtown",
    vibeTag: "Chill Beats",
    featured: true,
    visitCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validOccupant(uid, hubId, now) {
  return {
    userId: uid,
    hubId,
    displayName: "NovaVibe",
    skinTone: "#F1C27D",
    hairStyle: "waves",
    hairColor: "#22E4D6",
    eyeColor: "#1C2144",
    outfitId: "outfit_hoodie_cyan",
    accessoryId: "acc_none",
    auraId: "aura_pulse",
    posX: 0.5,
    posY: 0.65,
    emote: "wave",
    lastBubble: "Hey everyone!",
    kudosCount: 0,
    active: true,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("hubs").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(unauth.collection("hubs").doc(HUB_ID).set(validHub(ALICE_UID, now)));
});

test("Owner can create, read, and partially update their own UserProfile; cross-user blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      outfitId: "outfit_tee_coral",
      coins: 200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId injection
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      bio: "Future time",
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      coins: 99999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User check-ins and friends subcollections are strictly owner-isolated", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("checkins").doc("chk_1").set({
      hubId: HUB_ID,
      hubName: "Skyline Rooftop",
      category: "ROOFTOP",
      rewardCoins: 50,
      rewardXp: 40,
      createdAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("checkins").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("checkins").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      friendUid: BOB_UID,
      displayName: "KaiWave",
      skinTone: "#D08B5B",
      hairStyle: "spiky",
      hairColor: "#FF5C8A",
      outfitId: "outfit_hoodie_cyan",
      accessoryId: "acc_shades",
      lastHubName: "Skyline Rooftop",
      createdAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("friends").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("friends").get());
});

test("Public hubs allow filtered list query, block unfiltered list, allow +1 visitCount", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("hubs").doc(HUB_ID).set(validHub(ALICE_UID, now)));
  await assertSucceeds(bob.collection("hubs").where("visibility", "==", "PUBLIC").get());
  await assertFails(bob.collection("hubs").get());

  // Bob can increment visitCount by exactly +1
  await assertSucceeds(
    bob.collection("hubs").doc(HUB_ID).update({
      visitCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Bob cannot jump visitCount by +100 or rename hub
  await assertFails(
    bob.collection("hubs").doc(HUB_ID).update({
      visitCount: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bob.collection("hubs").doc(HUB_ID).update({
      name: "Hacked Hub",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("3D room occupants allow owner movement/emote and peer +1 kudos only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("hubs").doc(HUB_ID).collection("occupants").doc(ALICE_UID).set(validOccupant(ALICE_UID, HUB_ID, now))
  );
  await assertSucceeds(
    bob.collection("hubs").doc(HUB_ID).collection("occupants").where("hubId", "==", HUB_ID).get()
  );
  await assertFails(
    bob.collection("hubs").doc(HUB_ID).collection("occupants").get()
  );
  // Alice moves & emotes
  await assertSucceeds(
    alice.collection("hubs").doc(HUB_ID).collection("occupants").doc(ALICE_UID).update({
      posX: 0.72,
      posY: 0.58,
      emote: "dance",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Bob cannot spoof Alice's document or move Alice
  await assertFails(
    bob.collection("hubs").doc(HUB_ID).collection("occupants").doc(ALICE_UID).update({
      posX: 0.2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Bob CAN give Alice +1 kudos
  await assertSucceeds(
    bob.collection("hubs").doc(HUB_ID).collection("occupants").doc(ALICE_UID).update({
      kudosCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Live room messages allow filtered list, immutable create, block spoofing/update", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("hubs").doc(HUB_ID).collection("messages").doc("msg_1").set({
      hubId: HUB_ID,
      senderId: ALICE_UID,
      senderName: "NovaVibe",
      senderAccent: "#22E4D6",
      text: "Meet by the DJ booth!",
      messageType: "CHAT",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("hubs").doc(HUB_ID).collection("messages").where("hubId", "==", HUB_ID).get()
  );
  // Bob cannot spoof senderId
  await assertFails(
    bob.collection("hubs").doc(HUB_ID).collection("messages").doc("msg_2").set({
      hubId: HUB_ID,
      senderId: ALICE_UID,
      senderName: "Spoof",
      senderAccent: "#FF5C8A",
      text: "Impersonating!",
      messageType: "CHAT",
      createdAt: now,
    })
  );
  // Messages are immutable
  await assertFails(
    alice.collection("hubs").doc(HUB_ID).collection("messages").doc("msg_1").update({
      text: "Edited",
    })
  );
});
