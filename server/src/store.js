import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { randomUUID } from "node:crypto";
import { findGift } from "./catalog.js";

function nowIso() {
  return new Date().toISOString();
}

function makeEmptySeats(count = 8) {
  return Array.from({ length: count }, (_, index) => ({
    index,
    userId: null,
    displayName: null,
    avatarUrl: "",
    isMuted: false,
    isLocked: false,
    isSpeaking: false,
  }));
}

function makeThreadId(a, b) {
  return [a, b].sort().join("__");
}

export class AppStore {
  constructor(config) {
    this.config = config;
    this.users = new Map();
    this.rooms = new Map();
    this.dmThreads = new Map();
    this.transactions = new Map(); // uid -> array
    this.moderationLogs = new Map(); // roomId -> array
    this.seedDefaults();
    this.loadFromDisk();
  }

  seedDefaults() {
    if (this.rooms.size > 0) return;
    const systemOwner = {
      uid: "system_host",
      displayName: "مضيف نبض الصوت",
      avatarUrl: "",
      status: "متصل الآن",
      bio: "الحساب الرسمي لإدارة الغرف الافتراضية",
      coins: 5000,
      friends: [],
      lastBonusAt: 0,
      createdAt: nowIso(),
    };
    this.users.set(systemOwner.uid, systemOwner);

    const starterRooms = [
      { title: "ديوانية العرب", category: "general", description: "غرفة دردشة نصية يومية وترحيب بالأعضاء الجدد (حتى 25 شخص)" },
      { title: "ملتقى الألعاب والبطولات", category: "gaming", description: "تنسيق مباريات وتحديات الألعاب الجماعية" },
      { title: "مقهى التقنية والمبرمجين", category: "tech", description: "نقاشات البرمجة والتطبيقات والذكاء الاصطناعي" },
    ];
    for (const r of starterRooms) {
      this.createRoom({ ownerId: systemOwner.uid, ...r });
    }
  }

  loadFromDisk() {
    if (!this.config.dataFile || !existsSync(this.config.dataFile)) return;
    try {
      const raw = JSON.parse(readFileSync(this.config.dataFile, "utf8"));
      if (raw.users) this.users = new Map(Object.entries(raw.users));
      if (raw.rooms) this.rooms = new Map(Object.entries(raw.rooms));
      if (raw.dmThreads) this.dmThreads = new Map(Object.entries(raw.dmThreads));
      if (raw.transactions) this.transactions = new Map(Object.entries(raw.transactions));
      if (raw.moderationLogs) this.moderationLogs = new Map(Object.entries(raw.moderationLogs));
    } catch (err) {
      console.warn("Failed to load persisted state, starting fresh:", err.message);
    }
  }

  persist() {
    if (!this.config.dataFile) return;
    try {
      mkdirSync(dirname(this.config.dataFile), { recursive: true });
      const snapshot = {
        users: Object.fromEntries(this.users),
        rooms: Object.fromEntries(this.rooms),
        dmThreads: Object.fromEntries(this.dmThreads),
        transactions: Object.fromEntries(this.transactions),
        moderationLogs: Object.fromEntries(this.moderationLogs),
      };
      writeFileSync(this.config.dataFile, JSON.stringify(snapshot, null, 2), "utf8");
    } catch (err) {
      console.warn("Failed to persist state:", err.message);
    }
  }

  ensureUser({ uid, displayName, avatarUrl = "" }) {
    let user = this.users.get(uid);
    if (!user) {
      user = {
        uid,
        displayName: displayName || uid,
        avatarUrl,
        status: "متصل الآن",
        bio: "",
        coins: this.config.defaultCoins,
        friends: [],
        lastBonusAt: 0,
        createdAt: nowIso(),
      };
      this.users.set(uid, user);
      this.pushTransaction(uid, {
        type: "SIGNUP_BONUS",
        amount: this.config.defaultCoins,
        note: "رصيد ترحيبي",
      });
      this.persist();
    } else if (displayName && !user.displayName) {
      user.displayName = displayName;
    }
    return user;
  }

  getPublicUser(uid) {
    const u = this.users.get(uid);
    if (!u) return null;
    return {
      uid: u.uid,
      displayName: u.displayName,
      avatarUrl: u.avatarUrl,
      status: u.status,
      bio: u.bio,
      coins: u.coins,
      friends: [...u.friends],
    };
  }

  updateProfile(uid, { displayName, status, bio, avatarUrl }) {
    const user = this.users.get(uid);
    if (!user) throw new Error("User not found");
    if (typeof displayName === "string" && displayName.trim()) {
      user.displayName = displayName.trim().slice(0, 40);
    }
    if (typeof status === "string") user.status = status.trim().slice(0, 60);
    if (typeof bio === "string") user.bio = bio.trim().slice(0, 200);
    if (typeof avatarUrl === "string") user.avatarUrl = avatarUrl.trim().slice(0, 300);
    this.persist();
    return this.getPublicUser(uid);
  }

  addFriend(uid, friendUid) {
    if (uid === friendUid) throw new Error("Cannot add yourself as a friend");
    const u = this.users.get(uid);
    const f = this.users.get(friendUid);
    if (!u || !f) throw new Error("User not found");
    if (!u.friends.includes(friendUid)) u.friends.push(friendUid);
    if (!f.friends.includes(uid)) f.friends.push(uid);
    this.persist();
    return this.getPublicUser(uid);
  }

  removeFriend(uid, friendUid) {
    const u = this.users.get(uid);
    const f = this.users.get(friendUid);
    if (!u) throw new Error("User not found");
    u.friends = u.friends.filter((id) => id !== friendUid);
    if (f) f.friends = f.friends.filter((id) => id !== uid);
    this.persist();
    return this.getPublicUser(uid);
  }

  createRoom({ ownerId, title, category = "general", description = "" }) {
    const cleanTitle = String(title || "").trim().slice(0, 60);
    if (cleanTitle.length < 2) throw new Error("Room title must be at least 2 characters");
    const id = `room_${randomUUID().slice(0, 8)}`;
    const room = {
      id,
      title: cleanTitle,
      category: String(category || "general"),
      description: String(description || "").trim().slice(0, 200),
      ownerId,
      moderatorIds: [],
      mutedIds: [],
      bannedIds: [],
      maxMembers: this.config.maxMembersPerRoom,
      members: [],
      seats: makeEmptySeats(this.config.seatsPerRoom),
      messages: [],
      createdAt: nowIso(),
    };
    this.rooms.set(id, room);
    this.moderationLogs.set(id, []);
    this.persist();
    return this.serializeRoomSummary(room);
  }

  listRooms(category = null, search = "") {
    const q = String(search || "").trim().toLowerCase();
    return Array.from(this.rooms.values())
      .filter((r) => !category || category === "all" || r.category === category)
      .filter((r) => !q || r.title.toLowerCase().includes(q) || r.description.toLowerCase().includes(q))
      .map((r) => this.serializeRoomSummary(r))
      .sort((a, b) => b.activeCount - a.activeCount);
  }

  serializeRoomSummary(room) {
    const maxMembers = room.maxMembers ?? this.config.maxMembersPerRoom;
    return {
      id: room.id,
      title: room.title,
      category: room.category,
      description: room.description,
      ownerId: room.ownerId,
      maxMembers,
      activeCount: room.members.length,
      isFull: room.members.length >= maxMembers,
      createdAt: room.createdAt,
    };
  }

  serializeRoomDetail(room) {
    return {
      ...this.serializeRoomSummary(room),
      moderatorIds: [...room.moderatorIds],
      mutedIds: [...room.mutedIds],
      bannedIds: [...room.bannedIds],
      members: room.members.map((uid) => {
        const u = this.users.get(uid);
        return {
          uid,
          displayName: u?.displayName ?? uid,
          avatarUrl: u?.avatarUrl ?? "",
          role: this.getRoomRole(room, uid),
          isMuted: room.mutedIds.includes(uid),
        };
      }),
      seats: room.seats.map((s) => ({ ...s })),
      messages: room.messages.slice(-100),
      moderationLogs: (this.moderationLogs.get(room.id) ?? []).slice(-50),
    };
  }

  getRoomRole(room, uid) {
    if (room.ownerId === uid) return "OWNER";
    if (room.moderatorIds.includes(uid)) return "MODERATOR";
    return "MEMBER";
  }

  isRoomModerator(room, uid) {
    return room.ownerId === uid || room.moderatorIds.includes(uid);
  }

  joinRoom(roomId, uid) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    if (room.bannedIds.includes(uid)) throw new Error("You are banned from this room");
    const maxMembers = room.maxMembers ?? this.config.maxMembersPerRoom;
    if (!room.members.includes(uid)) {
      if (room.members.length >= maxMembers) {
        throw new Error(`Room is full (max ${maxMembers} members)`);
      }
      room.members.push(uid);
    }
    return this.serializeRoomDetail(room);
  }

  leaveRoom(roomId, uid) {
    const room = this.rooms.get(roomId);
    if (!room) return null;
    room.members = room.members.filter((m) => m !== uid);
    for (const seat of room.seats) {
      if (seat.userId === uid) {
        seat.userId = null;
        seat.displayName = null;
        seat.avatarUrl = "";
        seat.isMuted = false;
        seat.isSpeaking = false;
      }
    }
    return this.serializeRoomDetail(room);
  }

  addRoomMessage(roomId, uid, text) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    if (room.bannedIds.includes(uid)) throw new Error("You are banned from this room");
    if (room.mutedIds.includes(uid)) throw new Error("You are muted in this room");
    const clean = String(text || "").trim().slice(0, 1000);
    if (!clean) throw new Error("Message cannot be empty");
    const sender = this.users.get(uid);
    const msg = {
      id: `msg_${randomUUID().slice(0, 10)}`,
      roomId,
      senderId: uid,
      senderName: sender?.displayName ?? uid,
      senderRole: this.getRoomRole(room, uid),
      type: "TEXT",
      text: clean,
      createdAt: nowIso(),
    };
    room.messages.push(msg);
    if (room.messages.length > 500) room.messages.splice(0, room.messages.length - 500);
    this.persist();
    return msg;
  }

  takeSeat(roomId, uid, seatIndex) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    if (room.bannedIds.includes(uid)) throw new Error("You are banned from this room");
    const seat = room.seats[seatIndex];
    if (!seat) throw new Error("Invalid seat index");
    if (seat.isLocked && !this.isRoomModerator(room, uid)) throw new Error("Seat is locked");
    if (seat.userId && seat.userId !== uid) throw new Error("Seat is occupied");

    for (const s of room.seats) {
      if (s.userId === uid) {
        s.userId = null;
        s.displayName = null;
        s.avatarUrl = "";
        s.isMuted = false;
        s.isSpeaking = false;
      }
    }
    const u = this.users.get(uid);
    seat.userId = uid;
    seat.displayName = u?.displayName ?? uid;
    seat.avatarUrl = u?.avatarUrl ?? "";
    seat.isMuted = room.mutedIds.includes(uid);
    seat.isSpeaking = false;
    return room.seats.map((s) => ({ ...s }));
  }

  leaveSeat(roomId, uid) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    for (const s of room.seats) {
      if (s.userId === uid) {
        s.userId = null;
        s.displayName = null;
        s.avatarUrl = "";
        s.isMuted = false;
        s.isSpeaking = false;
      }
    }
    return room.seats.map((s) => ({ ...s }));
  }

  toggleSeatMute(roomId, uid, muted) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    const seat = room.seats.find((s) => s.userId === uid);
    if (!seat) throw new Error("Not seated on a mic");
    if (room.mutedIds.includes(uid) && muted === false) {
      throw new Error("You are muted by a moderator");
    }
    seat.isMuted = Boolean(muted);
    if (seat.isMuted) seat.isSpeaking = false;
    return room.seats.map((s) => ({ ...s }));
  }

  lockSeat(roomId, actorId, seatIndex, locked) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    if (!this.isRoomModerator(room, actorId)) throw new Error("Moderator permission required");
    const seat = room.seats[seatIndex];
    if (!seat) throw new Error("Invalid seat index");
    seat.isLocked = Boolean(locked);
    if (seat.isLocked && seat.userId && seat.userId !== room.ownerId) {
      seat.userId = null;
      seat.displayName = null;
      seat.avatarUrl = "";
      seat.isMuted = false;
      seat.isSpeaking = false;
    }
    this.appendModLog(roomId, {
      actorId,
      action: locked ? "LOCK_SEAT" : "UNLOCK_SEAT",
      targetId: `seat:${seatIndex}`,
    });
    this.persist();
    return room.seats.map((s) => ({ ...s }));
  }

  moderate({ roomId, actorId, targetId, action, reason = "" }) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    if (!this.isRoomModerator(room, actorId)) throw new Error("Moderator permission required");
    if (!targetId) throw new Error("Target user required");

    const actorRole = this.getRoomRole(room, actorId);
    const targetRole = this.getRoomRole(room, targetId);

    if (action === "PROMOTE_MOD" || action === "DEMOTE_MOD") {
      if (actorRole !== "OWNER") throw new Error("Only the room owner can manage moderators");
      if (targetId === room.ownerId) throw new Error("Cannot modify owner role");
      if (action === "PROMOTE_MOD") {
        if (!room.moderatorIds.includes(targetId)) room.moderatorIds.push(targetId);
      } else {
        room.moderatorIds = room.moderatorIds.filter((id) => id !== targetId);
      }
    } else {
      if (targetRole === "OWNER") throw new Error("Cannot moderate the room owner");
      if (targetRole === "MODERATOR" && actorRole !== "OWNER") {
        throw new Error("Only the room owner can moderate another moderator");
      }

      switch (action) {
        case "MUTE":
          if (!room.mutedIds.includes(targetId)) room.mutedIds.push(targetId);
          for (const s of room.seats) {
            if (s.userId === targetId) {
              s.isMuted = true;
              s.isSpeaking = false;
            }
          }
          break;
        case "UNMUTE":
          room.mutedIds = room.mutedIds.filter((id) => id !== targetId);
          break;
        case "KICK":
          this.leaveRoom(roomId, targetId);
          break;
        case "BAN":
          if (!room.bannedIds.includes(targetId)) room.bannedIds.push(targetId);
          this.leaveRoom(roomId, targetId);
          break;
        case "UNBAN":
          room.bannedIds = room.bannedIds.filter((id) => id !== targetId);
          break;
        case "REMOVE_SEAT":
          this.leaveSeat(roomId, targetId);
          break;
        default:
          throw new Error(`Unknown moderation action: ${action}`);
      }
    }

    const entry = this.appendModLog(roomId, {
      actorId,
      action,
      targetId,
      reason: String(reason || "").slice(0, 140),
    });
    this.persist();
    return { room: this.serializeRoomDetail(room), log: entry };
  }

  appendModLog(roomId, { actorId, action, targetId, reason = "" }) {
    const actor = this.users.get(actorId);
    const entry = {
      id: `mod_${randomUUID().slice(0, 8)}`,
      roomId,
      actorId,
      actorName: actor?.displayName ?? actorId,
      action,
      targetId,
      reason,
      createdAt: nowIso(),
    };
    const list = this.moderationLogs.get(roomId) ?? [];
    list.push(entry);
    if (list.length > 200) list.splice(0, list.length - 200);
    this.moderationLogs.set(roomId, list);
    return entry;
  }

  openDmThread(uid, peerUid) {
    if (uid === peerUid) throw new Error("Cannot open DM with yourself");
    const peer = this.users.get(peerUid);
    if (!peer) throw new Error("Peer user not found");
    const threadId = makeThreadId(uid, peerUid);
    let thread = this.dmThreads.get(threadId);
    if (!thread) {
      thread = {
        id: threadId,
        participantIds: [uid, peerUid].sort(),
        messages: [],
        updatedAt: nowIso(),
      };
      this.dmThreads.set(threadId, thread);
      this.persist();
    }
    return this.serializeDmThread(thread);
  }

  listDmThreads(uid) {
    return Array.from(this.dmThreads.values())
      .filter((t) => t.participantIds.includes(uid))
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .map((t) => this.serializeDmThread(t));
  }

  serializeDmThread(thread) {
    return {
      ...thread,
      participants: thread.participantIds.map((id) => {
        const u = this.users.get(id);
        return { uid: id, displayName: u?.displayName ?? id, avatarUrl: u?.avatarUrl ?? "", status: u?.status ?? "" };
      }),
      lastMessage: thread.messages[thread.messages.length - 1] ?? null,
    };
  }

  sendDmMessage(uid, threadId, text) {
    const thread = this.dmThreads.get(threadId);
    if (!thread) throw new Error("DM thread not found");
    if (!thread.participantIds.includes(uid)) throw new Error("Not a participant in this thread");
    const clean = String(text || "").trim().slice(0, 1000);
    if (!clean) throw new Error("Message cannot be empty");
    const sender = this.users.get(uid);
    const msg = {
      id: `dm_${randomUUID().slice(0, 10)}`,
      threadId,
      senderId: uid,
      senderName: sender?.displayName ?? uid,
      text: clean,
      createdAt: nowIso(),
    };
    thread.messages.push(msg);
    thread.updatedAt = msg.createdAt;
    this.persist();
    return { thread: this.serializeDmThread(thread), message: msg };
  }

  pushTransaction(uid, { type, amount, note = "" }) {
    const list = this.transactions.get(uid) ?? [];
    const tx = {
      id: `tx_${randomUUID().slice(0, 10)}`,
      type,
      amount,
      note,
      createdAt: nowIso(),
    };
    list.unshift(tx);
    if (list.length > 200) list.pop();
    this.transactions.set(uid, list);
    return tx;
  }

  getWalletHistory(uid) {
    return this.transactions.get(uid) ?? [];
  }

  claimDailyBonus(uid) {
    const user = this.users.get(uid);
    if (!user) throw new Error("User not found");
    const now = Date.now();
    const cooldownMs = 24 * 60 * 60 * 1000;
    if (user.lastBonusAt && now - user.lastBonusAt < cooldownMs) {
      throw new Error("Daily bonus already claimed");
    }
    user.lastBonusAt = now;
    user.coins += this.config.dailyBonusCoins;
    const tx = this.pushTransaction(uid, {
      type: "DAILY_BONUS",
      amount: this.config.dailyBonusCoins,
      note: "مكافأة يومية",
    });
    this.persist();
    return { coins: user.coins, transaction: tx };
  }

  sendGift({ roomId, senderId, receiverId, giftId }) {
    const room = this.rooms.get(roomId);
    if (!room) throw new Error("Room not found");
    const gift = findGift(giftId);
    if (!gift) throw new Error("Gift not found");
    if (senderId === receiverId) throw new Error("Cannot send gift to yourself");
    const sender = this.users.get(senderId);
    const receiver = this.users.get(receiverId);
    if (!sender || !receiver) throw new Error("Sender or receiver not found");
    if (sender.coins < gift.cost) throw new Error("Insufficient coin balance");

    // Atomic in-memory debit/credit
    sender.coins -= gift.cost;
    receiver.coins += gift.cost;

    const senderTx = this.pushTransaction(senderId, {
      type: "GIFT_SENT",
      amount: -gift.cost,
      note: `أرسلت ${gift.nameAr} إلى ${receiver.displayName}`,
    });
    this.pushTransaction(receiverId, {
      type: "GIFT_RECEIVED",
      amount: gift.cost,
      note: `استلمت ${gift.nameAr} من ${sender.displayName}`,
    });

    const eventMessage = {
      id: `gift_${randomUUID().slice(0, 10)}`,
      roomId,
      senderId,
      senderName: sender.displayName,
      senderRole: this.getRoomRole(room, senderId),
      type: "GIFT",
      gift,
      receiverId,
      receiverName: receiver.displayName,
      text: `${sender.displayName} أرسل ${gift.icon} ${gift.nameAr} إلى ${receiver.displayName}`,
      createdAt: nowIso(),
    };
    room.messages.push(eventMessage);
    this.persist();

    return {
      event: eventMessage,
      senderCoins: sender.coins,
      receiverCoins: receiver.coins,
      transaction: senderTx,
    };
  }
}
