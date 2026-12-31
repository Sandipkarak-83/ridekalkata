const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_kolkata_1";
const BOB_UID = "bob_kolkata_2";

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

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    role: "RIDER",
    fullName: "Arjun Sen",
    phone: "9830012345",
    email: "arjun.sen@example.com",
    preferredArea: "Park Street",
    createdAt: now,
    updatedAt: now,
  };
}

function validKycPayload(uid, now) {
  return {
    userId: uid,
    fullName: "Subham Roy",
    phone: "9830054321",
    email: "subham.roy@example.com",
    panNumber: "ABCDE1234F",
    bankAccountHolder: "Subham Roy",
    bankAccountNumber: "123456789012",
    bankIfsc: "SBIN0001234",
    drivingLicenseNumber: "WB0420220012345",
    vehicleType: "BIKE",
    vehicleNumber: "WB 04 J 8291",
    licenseDocName: "dl_front.jpg",
    licenseBackDocName: "dl_back.jpg",
    panDocName: "pan_card.jpg",
    bikePhotoName: "pulsar_bike.jpg",
    kycStatus: "SUBMITTED",
    onlineAvailable: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validRidePayload(uid, now) {
  return {
    userId: uid,
    pickup: "Howrah Junction",
    drop: "Salt Lake Sector V",
    vehicleType: "CNG",
    fareInr: 225,
    distanceKm: 11.4,
    etaMinutes: 28,
    routeShortcut: "Vidyasagar Setu -> AJC Bose Flyover -> EM Bypass",
    captainName: "Rakesh Das",
    vehicleNumber: "WB 04 H 3190",
    otpCode: "4829",
    status: "BOOKED",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rides").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("captainKyc").doc("main").set(validKycPayload(ALICE_UID, now))
  );
});

test("User profile: owner create, partial update, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").set(validProfilePayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").update({
      role: "CAPTAIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read & write
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").update({
      fullName: "Spoof",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").update({
      preferredArea: "Ballygunge",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Captain KYC: enforces valid PAN/IFSC, blocks self-VERIFIED and cross-user PII reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("captainKyc").doc("main").set(validKycPayload(ALICE_UID, created))
  );

  // Toggle online availability
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("captainKyc").doc("main").update({
      onlineAvailable: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject self-promotion to VERIFIED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("captainKyc").doc("main").update({
      kycStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid PAN
  const badPan = { ...validKycPayload(BOB_UID, created), panNumber: "BADPAN12" };
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("captainKyc").doc("main").set(badPan)
  );

  // Reject missing required PAN card photo metadata
  const missingPanDoc = { ...validKycPayload(BOB_UID, created) };
  delete missingPanDoc.panDocName;
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("captainKyc").doc("main").set(missingPanDoc)
  );

  // Reject cross-user read of sensitive KYC PII
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("captainKyc").doc("main").get()
  );
});

test("Rides: create, status update, terminal lock, ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_1").set(validRidePayload(ALICE_UID, created))
  );

  // List own rides (empty or populated)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").get()
  );

  // Ghost @DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_2").set({
      ...validRidePayload(ALICE_UID, created),
      id: "ride_2",
    })
  );

  // Mark completed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents modifying completed ride
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("AI chat messages: create and list succeed; update rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiChats").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "USER",
      text: "Fastest ride from Park Street to Howrah right now?",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiChats").get()
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiChats").doc("msg_1").update({
      text: "Tampered message",
    })
  );
});

test("Payments ledger: create PENDING, settle once, reject amount tamper and cross-user reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      rideId: "ride_1",
      amountInr: 225,
      method: "UPI",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user read
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").get()
  );

  // Reject amount tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").update({
      amountInr: 10,
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Settle cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").update({
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents re-opening settled payment
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").update({
      status: "REFUNDED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

