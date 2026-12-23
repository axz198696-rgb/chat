import dotenv from "dotenv";

dotenv.config();

export function loadConfig(overrides = {}) {
  const iceUrls = (overrides.iceServersEnv ?? process.env.ICE_SERVERS ?? "stun:stun.l.google.com:19302")
    .split(",")
    .map((u) => u.trim())
    .filter(Boolean);

  return {
    port: Number(overrides.port ?? process.env.PORT ?? 4000),
    corsOrigin: overrides.corsOrigin ?? process.env.CORS_ORIGIN ?? "*",
    authMode: overrides.authMode ?? process.env.AUTH_MODE ?? "dev",
    firebaseServiceAccountPath:
      overrides.firebaseServiceAccountPath ?? process.env.FIREBASE_SERVICE_ACCOUNT_PATH ?? "",
    dataFile: overrides.dataFile ?? process.env.DATA_FILE ?? "",
    iceServers: iceUrls.map((urls) => ({ urls })),
    defaultCoins: 500,
    dailyBonusCoins: 100,
    maxMembersPerRoom: Number(overrides.maxMembersPerRoom ?? process.env.MAX_MEMBERS_PER_ROOM ?? 25),
    seatsPerRoom: 0,
  };
}
