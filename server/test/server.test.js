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

test("chat server text rooms, 25-member cap, DMs, gifts, and moderation", async (t) => {
  const { httpServer, io, store } = await createAppServer({ port: 0, dataFile: "", authMode: "dev" });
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

  // 2. Text chat room creation & joining
  const created = await emitAck(owner.socket, "room:create", {
    title: "غرفة دردشة",
    category: "general",
    description: "اختبار حي",
  });
  assert.equal(created.ok, true);
  assert.equal(created.room.maxMembers, 25);
  assert.equal(created.room.isFull, false);
  const roomId = created.room.id;

  assert.equal((await emitAck(owner.socket, "room:join", { roomId })).ok, true);
  assert.equal((await emitAck(mod.socket, "room:join", { roomId })).ok, true);
  assert.equal((await emitAck(guest.socket, "room:join", { roomId })).ok, true);

  // 3. Text chat messaging
  const msgPromise = new Promise((resolve) => guest.socket.once("room:message", resolve));
  const sentMsg = await emitAck(owner.socket, "room:message", { roomId, text: "أهلاً بكم!" });
  assert.equal(sentMsg.ok, true);
  const receivedMsg = await msgPromise;
  assert.equal(receivedMsg.text, "أهلاً بكم!");

  // 4. Direct messages (1-on-1)
  const dmOpen = await emitAck(owner.socket, "dm:open", { peerUid: "u_guest" });
  assert.equal(dmOpen.ok, true);
  const dmReceived = new Promise((resolve) => guest.socket.once("dm:message", resolve));
  const dmSend = await emitAck(owner.socket, "dm:send", { threadId: dmOpen.thread.id, text: "رسالة خاصة" });
  assert.equal(dmSend.ok, true);
  const dmEvt = await dmReceived;
  assert.equal(dmEvt.message.text, "رسالة خاصة");

  // 5. Virtual gifts & atomic wallet balance
  const giftRes = await emitAck(owner.socket, "gift:send", {
    roomId,
    receiverId: "u_guest",
    giftId: "heart", // 50 coins
  });
  assert.equal(giftRes.ok, true);
  assert.equal(giftRes.senderCoins, 450);
  assert.equal(giftRes.receiverCoins, 550);

  // 6. Daily bonus & duplicate claim guard
  const bonus1 = await emitAck(owner.socket, "wallet:claim_bonus", {});
  assert.equal(bonus1.ok, true);
  assert.equal(bonus1.coins, 550);
  const bonus2 = await emitAck(owner.socket, "wallet:claim_bonus", {});
  assert.equal(bonus2.ok, false);

  // 7. Moderation: promote mod, mute guest, prevent guest from muting owner, ban guest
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

  // 8. Enforce strict 25-member maximum capacity
  const capRoom = await emitAck(owner.socket, "room:create", {
    title: "غرفة بسعة 25",
    category: "social",
  });
  assert.equal(capRoom.ok, true);
  for (let i = 1; i <= 25; i++) {
    store.ensureUser({ uid: `cap_u_${i}`, displayName: `عضو ${i}` });
    const detail = store.joinRoom(capRoom.room.id, `cap_u_${i}`);
    assert.equal(detail.activeCount, i);
  }
  const summary = store.listRooms().find((r) => r.id === capRoom.room.id);
  assert.equal(summary.isFull, true);
  assert.equal(summary.activeCount, 25);

  // 26th unique member must be rejected
  store.ensureUser({ uid: "cap_u_26", displayName: "عضو 26" });
  assert.throws(() => store.joinRoom(capRoom.room.id, "cap_u_26"), /Room is full/);

  // An already joined member can re-enter idempotently
  assert.equal(store.joinRoom(capRoom.room.id, "cap_u_1").activeCount, 25);
});
