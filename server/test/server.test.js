import test from "node:test";
import assert from "node:assert/strict";
import { io as createClient } from "socket.io-client";
import { createAppServer } from "../src/index.js";

function connectUser(url, uid, displayName) {
  return new Promise((resolve, reject) => {
    const socket = createClient(url, {
      auth: { uid, displayName },
      transports: ["websocket"],
    });
    socket.once("session:ready", (session) => resolve({ socket, session }));
    socket.once("connect_error", reject);
  });
}

function emitAck(socket, event, payload) {
  return new Promise((resolve) => {
    socket.emit(event, payload, (res) => resolve(res));
  });
}

test("VoicePulse real-time server end-to-end flows", async (t) => {
  const { httpServer, io } = await createAppServer({ port: 0, dataFile: "", authMode: "dev" });
  await new Promise((resolve) => httpServer.listen(0, resolve));
  const addr = httpServer.address();
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  const owner = await connectUser(baseUrl, "u_owner", "أحمد");
  const mod = await connectUser(baseUrl, "u_mod", "سارة");
  const guest = await connectUser(baseUrl, "u_guest", "خالد");

  t.after(async () => {
    owner.socket.disconnect();
    mod.socket.disconnect();
    guest.socket.disconnect();
    io.close();
    await new Promise((resolve) => httpServer.close(resolve));
  });

  // 1. Health & catalog REST endpoints
  const health = await fetch(`${baseUrl}/health`).then((r) => r.json());
  assert.equal(health.ok, true);
  const giftsRes = await fetch(`${baseUrl}/api/catalog/gifts`).then((r) => r.json());
  assert.ok(giftsRes.gifts.length >= 6);

  // 2. Room creation & joining
  const created = await emitAck(owner.socket, "room:create", {
    title: "غرفة تجربة",
    category: "voice",
    description: "اختبار حي",
  });
  assert.equal(created.ok, true);
  const roomId = created.room.id;

  assert.equal((await emitAck(owner.socket, "room:join", { roomId })).ok, true);
  assert.equal((await emitAck(mod.socket, "room:join", { roomId })).ok, true);
  assert.equal((await emitAck(guest.socket, "room:join", { roomId })).ok, true);

  // 3. Text chat
  const msgPromise = new Promise((resolve) => guest.socket.once("room:message", resolve));
  const sentMsg = await emitAck(owner.socket, "room:message", { roomId, text: "أهلاً بكم!" });
  assert.equal(sentMsg.ok, true);
  const receivedMsg = await msgPromise;
  assert.equal(receivedMsg.text, "أهلاً بكم!");

  // 4. Mic seats & seat lock permissions
  assert.equal((await emitAck(guest.socket, "seat:lock", { roomId, seatIndex: 0, locked: true })).ok, false);
  assert.equal((await emitAck(owner.socket, "seat:lock", { roomId, seatIndex: 0, locked: true })).ok, true);
  assert.equal((await emitAck(guest.socket, "seat:take", { roomId, seatIndex: 0 })).ok, false);
  assert.equal((await emitAck(guest.socket, "seat:take", { roomId, seatIndex: 1 })).ok, true);
  assert.equal((await emitAck(owner.socket, "seat:take", { roomId, seatIndex: 2 })).ok, true);

  // 5. WebRTC signaling relay between peers in same room
  const offerReceived = new Promise((resolve) => guest.socket.once("webrtc:offer", resolve));
  const offerAck = await emitAck(owner.socket, "webrtc:offer", {
    roomId,
    targetUid: "u_guest",
    data: { type: "offer", sdp: "v=0-fake-test-sdp" },
  });
  assert.equal(offerAck.ok, true);
  const relayed = await offerReceived;
  assert.equal(relayed.fromUid, "u_owner");
  assert.equal(relayed.data.sdp, "v=0-fake-test-sdp");

  // 6. Direct messages (1-on-1)
  const dmOpen = await emitAck(owner.socket, "dm:open", { peerUid: "u_guest" });
  assert.equal(dmOpen.ok, true);
  const dmReceived = new Promise((resolve) => guest.socket.once("dm:message", resolve));
  const dmSend = await emitAck(owner.socket, "dm:send", { threadId: dmOpen.thread.id, text: "رسالة خاصة" });
  assert.equal(dmSend.ok, true);
  const dmEvt = await dmReceived;
  assert.equal(dmEvt.message.text, "رسالة خاصة");

  // 7. Virtual gifts & atomic wallet balance
  const giftRes = await emitAck(owner.socket, "gift:send", {
    roomId,
    receiverId: "u_guest",
    giftId: "heart", // 50 coins
  });
  assert.equal(giftRes.ok, true);
  assert.equal(giftRes.senderCoins, 450);
  assert.equal(giftRes.receiverCoins, 550);

  // 8. Daily bonus & duplicate claim guard
  const bonus1 = await emitAck(owner.socket, "wallet:claim_bonus", {});
  assert.equal(bonus1.ok, true);
  assert.equal(bonus1.coins, 550);
  const bonus2 = await emitAck(owner.socket, "wallet:claim_bonus", {});
  assert.equal(bonus2.ok, false);

  // 9. Moderation: promote mod, mute guest, prevent guest from muting owner, ban guest
  assert.equal(
    (await emitAck(owner.socket, "mod:action", { roomId, targetId: "u_mod", action: "PROMOTE_MOD" })).ok,
    true
  );
  assert.equal(
    (await emitAck(guest.socket, "mod:action", { roomId, targetId: "u_owner", action: "MUTE" })).ok,
    false
  );
  assert.equal(
    (await emitAck(mod.socket, "mod:action", { roomId, targetId: "u_guest", action: "MUTE" })).ok,
    true
  );
  assert.equal((await emitAck(guest.socket, "room:message", { roomId, text: "محاولة كتابة" })).ok, false);
  assert.equal(
    (await emitAck(mod.socket, "mod:action", { roomId, targetId: "u_guest", action: "BAN" })).ok,
    true
  );
  assert.equal((await emitAck(guest.socket, "room:join", { roomId })).ok, false);
});
