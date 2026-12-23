import { readFileSync } from "node:fs";

/**
 * Creates a Socket.IO authentication verifier.
 * - In "firebase" mode: verifies Firebase ID tokens via firebase-admin (installed optionally by the operator).
 * - In "dev" mode: accepts explicit uid/displayName from handshake auth for local development and testing.
 */
export async function createAuthenticator(config) {
  if (config.authMode === "firebase") {
    if (!config.firebaseServiceAccountPath) {
      throw new Error(
        "AUTH_MODE=firebase requires FIREBASE_SERVICE_ACCOUNT_PATH pointing to a service account JSON file."
      );
    }
    const adminModule = await import("firebase-admin");
    const admin = adminModule.default ?? adminModule;
    if (!admin.apps?.length) {
      const certJson = JSON.parse(readFileSync(config.firebaseServiceAccountPath, "utf8"));
      admin.initializeApp({
        credential: admin.credential.cert(certJson),
      });
    }

    return async function verifyFirebaseHandshake(auth = {}) {
      const token = auth.idToken || auth.token;
      if (!token || typeof token !== "string") {
        throw new Error("Missing Firebase ID token");
      }
      const decoded = await admin.auth().verifyIdToken(token);
      return {
        uid: decoded.uid,
        displayName: decoded.name || decoded.email?.split("@")[0] || "User",
        avatarUrl: decoded.picture || "",
      };
    };
  }

  return async function verifyDevHandshake(auth = {}) {
    const uid = typeof auth.uid === "string" ? auth.uid.trim() : "";
    if (!uid || uid.length < 2 || uid.length > 64) {
      throw new Error("Invalid dev uid in handshake auth");
    }
    const displayName =
      typeof auth.displayName === "string" && auth.displayName.trim()
        ? auth.displayName.trim().slice(0, 40)
        : uid;
    const avatarUrl = typeof auth.avatarUrl === "string" ? auth.avatarUrl.trim().slice(0, 300) : "";
    return { uid, displayName, avatarUrl };
  };
}
