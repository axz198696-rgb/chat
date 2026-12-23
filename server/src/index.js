import http from "node:http";
import express from "express";
import cors from "cors";
import { Server as SocketIOServer } from "socket.io";
import { fileURLToPath } from "node:url";
import { loadConfig } from "./config.js";
import { createAuthenticator } from "./auth.js";
import { GIFT_CATALOG, ROOM_CATEGORIES } from "./catalog.js";
import { AppStore } from "./store.js";
import { attachSocketHandlers } from "./socketHandlers.js";

export async function createAppServer(configOverrides = {}) {
  const config = loadConfig(configOverrides);
  const store = new AppStore(config);
  const verifyHandshake = await createAuthenticator(config);

  const app = express();
  app.use(cors({ origin: config.corsOrigin }));
  app.use(express.json());

  app.get("/health", (_req, res) => {
    res.json({
      ok: true,
      service: "voicepulse-server",
      authMode: config.authMode,
      roomsCount: store.rooms.size,
      usersCount: store.users.size,
      timestamp: new Date().toISOString(),
    });
  });

  app.get("/api/catalog/gifts", (_req, res) => {
    res.json({ gifts: GIFT_CATALOG });
  });

  app.get("/api/catalog/categories", (_req, res) => {
    res.json({ categories: ROOM_CATEGORIES });
  });

  app.get("/api/ice-servers", (_req, res) => {
    res.json({ iceServers: config.iceServers });
  });

  app.get("/api/rooms", (req, res) => {
    const rooms = store.listRooms(req.query.category || null, req.query.q || "");
    res.json({ rooms });
  });

  app.get("/api/users/:uid", (req, res) => {
    const user = store.getPublicUser(req.params.uid);
    if (!user) return res.status(404).json({ error: "User not found" });
    return res.json({ user });
  });

  const httpServer = http.createServer(app);
  const io = new SocketIOServer(httpServer, {
    cors: { origin: config.corsOrigin },
  });

  io.use(async (socket, next) => {
    try {
      const identity = await verifyHandshake(socket.handshake.auth);
      socket.data.user = identity;
      next();
    } catch (err) {
      next(new Error(`Unauthorized: ${err.message}`));
    }
  });

  attachSocketHandlers(io, store);

  return { app, httpServer, io, store, config };
}

const isMain = process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1];
if (isMain) {
  const { httpServer, config } = await createAppServer();
  httpServer.listen(config.port, () => {
    console.log(`VoicePulse server listening on http://localhost:${config.port} (authMode=${config.authMode})`);
  });
}
