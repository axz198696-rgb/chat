import { z } from "zod";
import { GIFT_CATALOG } from "./catalog.js";

const createRoomSchema = z.object({
  title: z.string().min(2).max(60),
  category: z.string().min(2).max(30).default("general"),
  description: z.string().max(200).optional().default(""),
});

const roomIdSchema = z.object({ roomId: z.string().min(2) });

function safeAck(ack, payload) {
  if (typeof ack === "function") ack(payload);
}

export function attachSocketHandlers(io, store) {
  const userSockets = new Map(); // uid -> Set<socket.id>

  function trackSocket(uid, socketId) {
    let set = userSockets.get(uid);
    if (!set) {
      set = new Set();
      userSockets.set(uid, set);
    }
    set.add(socketId);
  }

  function untrackSocket(uid, socketId) {
    const set = userSockets.get(uid);
    if (!set) return;
    set.delete(socketId);
    if (set.size === 0) userSockets.delete(uid);
  }

  function emitToUser(uid, event, payload) {
    const set = userSockets.get(uid);
    if (!set) return;
    for (const sid of set) {
      io.to(sid).emit(event, payload);
    }
  }

  io.on("connection", (socket) => {
    const user = store.ensureUser(socket.data.user);
    socket.data.joinedRooms = new Set();
    trackSocket(user.uid, socket.id);

    socket.emit("session:ready", {
      user: store.getPublicUser(user.uid),
      gifts: GIFT_CATALOG,
      rooms: store.listRooms(),
    });

    // --- Profile & Friends ---
    socket.on("profile:update", (payload, ack) => {
      try {
        const updated = store.updateProfile(user.uid, payload || {});
        safeAck(ack, { ok: true, user: updated });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("friends:add", ({ friendUid } = {}, ack) => {
      try {
        const updated = store.addFriend(user.uid, friendUid);
        safeAck(ack, { ok: true, user: updated });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("friends:remove", ({ friendUid } = {}, ack) => {
      try {
        const updated = store.removeFriend(user.uid, friendUid);
        safeAck(ack, { ok: true, user: updated });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    // --- Rooms ---
    socket.on("room:list", (payload = {}, ack) => {
      try {
        const rooms = store.listRooms(payload.category || null, payload.search || "");
        safeAck(ack, { ok: true, rooms });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("room:create", (payload, ack) => {
      try {
        const parsed = createRoomSchema.parse(payload);
        const room = store.createRoom({ ownerId: user.uid, ...parsed });
        io.emit("room:created", room);
        safeAck(ack, { ok: true, room });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("room:join", (payload, ack) => {
      try {
        const { roomId } = roomIdSchema.parse(payload);
        const detail = store.joinRoom(roomId, user.uid);
        socket.join(roomId);
        socket.data.joinedRooms.add(roomId);
        io.to(roomId).emit("room:updated", detail);
        safeAck(ack, { ok: true, room: detail });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("room:leave", (payload, ack) => {
      try {
        const { roomId } = roomIdSchema.parse(payload);
        socket.leave(roomId);
        socket.data.joinedRooms.delete(roomId);
        const detail = store.leaveRoom(roomId, user.uid);
        if (detail) io.to(roomId).emit("room:updated", detail);
        safeAck(ack, { ok: true });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("room:message", ({ roomId, text } = {}, ack) => {
      try {
        const msg = store.addRoomMessage(roomId, user.uid, text);
        io.to(roomId).emit("room:message", msg);
        safeAck(ack, { ok: true, message: msg });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    // --- Voice Seats ---
    socket.on("seat:take", ({ roomId, seatIndex } = {}, ack) => {
      try {
        const seats = store.takeSeat(roomId, user.uid, Number(seatIndex));
        io.to(roomId).emit("seat:updated", { roomId, seats });
        safeAck(ack, { ok: true, seats });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("seat:leave", ({ roomId } = {}, ack) => {
      try {
        const seats = store.leaveSeat(roomId, user.uid);
        io.to(roomId).emit("seat:updated", { roomId, seats });
        safeAck(ack, { ok: true, seats });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("seat:toggle_mute", ({ roomId, muted } = {}, ack) => {
      try {
        const seats = store.toggleSeatMute(roomId, user.uid, muted);
        io.to(roomId).emit("seat:updated", { roomId, seats });
        safeAck(ack, { ok: true, seats });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("seat:lock", ({ roomId, seatIndex, locked } = {}, ack) => {
      try {
        const seats = store.lockSeat(roomId, user.uid, Number(seatIndex), Boolean(locked));
        io.to(roomId).emit("seat:updated", { roomId, seats });
        safeAck(ack, { ok: true, seats });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    // --- WebRTC Signaling (scoped to room members) ---
    function relayWebRtcSignal(eventName, { roomId, targetUid, data } = {}, ack) {
      try {
        const room = store.rooms.get(roomId);
        if (!room || !room.members.includes(user.uid) || !room.members.includes(targetUid)) {
          throw new Error("Both peers must be inside the room");
        }
        emitToUser(targetUid, eventName, { roomId, fromUid: user.uid, data });
        safeAck(ack, { ok: true });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    }

    socket.on("webrtc:offer", (payload, ack) => relayWebRtcSignal("webrtc:offer", payload, ack));
    socket.on("webrtc:answer", (payload, ack) => relayWebRtcSignal("webrtc:answer", payload, ack));
    socket.on("webrtc:ice-candidate", (payload, ack) =>
      relayWebRtcSignal("webrtc:ice-candidate", payload, ack)
    );

    // --- Direct Messages (1-on-1) ---
    socket.on("dm:list", (_payload, ack) => {
      safeAck(ack, { ok: true, threads: store.listDmThreads(user.uid) });
    });

    socket.on("dm:open", ({ peerUid } = {}, ack) => {
      try {
        const thread = store.openDmThread(user.uid, peerUid);
        safeAck(ack, { ok: true, thread });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("dm:send", ({ threadId, text } = {}, ack) => {
      try {
        const result = store.sendDmMessage(user.uid, threadId, text);
        for (const pid of result.thread.participantIds) {
          emitToUser(pid, "dm:message", result);
        }
        safeAck(ack, { ok: true, ...result });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    // --- Gifts & Wallet ---
    socket.on("wallet:history", (_payload, ack) => {
      const current = store.getPublicUser(user.uid);
      safeAck(ack, { ok: true, coins: current?.coins ?? 0, history: store.getWalletHistory(user.uid) });
    });

    socket.on("wallet:claim_bonus", (_payload, ack) => {
      try {
        const res = store.claimDailyBonus(user.uid);
        safeAck(ack, { ok: true, ...res });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    socket.on("gift:send", ({ roomId, receiverId, giftId } = {}, ack) => {
      try {
        const res = store.sendGift({ roomId, senderId: user.uid, receiverId, giftId });
        io.to(roomId).emit("gift:received", res.event);
        emitToUser(user.uid, "wallet:updated", { coins: res.senderCoins });
        emitToUser(receiverId, "wallet:updated", { coins: res.receiverCoins });
        safeAck(ack, { ok: true, ...res });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    // --- Moderation ---
    socket.on("mod:action", ({ roomId, targetId, action, reason } = {}, ack) => {
      try {
        const res = store.moderate({ roomId, actorId: user.uid, targetId, action, reason });
        io.to(roomId).emit("room:updated", res.room);
        io.to(roomId).emit("mod:log", res.log);
        if (action === "KICK" || action === "BAN") {
          emitToUser(targetId, "room:removed", { roomId, action, reason: reason || "" });
        }
        safeAck(ack, { ok: true, ...res });
      } catch (err) {
        safeAck(ack, { ok: false, error: err.message });
      }
    });

    // --- Disconnect cleanup ---
    socket.on("disconnect", () => {
      untrackSocket(user.uid, socket.id);
      for (const roomId of socket.data.joinedRooms) {
        const detail = store.leaveRoom(roomId, user.uid);
        if (detail) io.to(roomId).emit("room:updated", detail);
      }
      socket.data.joinedRooms.clear();
    });
  });
}
