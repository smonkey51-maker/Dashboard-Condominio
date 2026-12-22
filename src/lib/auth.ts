import { createHash, createHmac, randomBytes, timingSafeEqual } from "node:crypto";
import { cookies } from "next/headers";
import { NextResponse } from "next/server";

export const SESSION_COOKIE = "euganeo_session";

export type AppUser = { id: string; name: string; emailEnvVar: string };

export const APP_USERS: AppUser[] = [
  { id: "nicolo", name: "Nicolò", emailEnvVar: "GOOGLE_LOGIN_EMAIL_NICOLO" },
  { id: "jessica", name: "Jessica", emailEnvVar: "GOOGLE_LOGIN_EMAIL_JESSICA" },
];

export function findUser(userId: string | undefined) {
  return APP_USERS.find((user) => user.id === userId);
}

export function findUserByEmail(email: string) {
  const normalized = email.trim().toLowerCase();
  return APP_USERS.find((user) => {
    const allowed = (process.env[user.emailEnvVar] || "").trim().toLowerCase();
    return allowed.length > 0 && allowed === normalized;
  });
}

function secret() {
  const value = process.env.SESSION_SECRET;
  if (!value || value.length < 32) throw new Error("SESSION_SECRET must contain at least 32 characters");
  return value;
}

const SIGNED_STATE_MAX_AGE_MS = 10 * 60 * 1000;

// Self-verifying (HMAC-signed) CSRF state for Google OAuth redirects, instead of a
// cookie round-tripped through Google's domain: some mobile browsers (notably Safari's
// Intelligent Tracking Prevention) drop cookies set just before a cross-site redirect,
// which made cookie-based state checks fail unpredictably. The payload (e.g. which
// Google flow this is for) travels inside the signed state itself, so no cookie is
// needed at all.
export function createSignedState(payload = "") {
  const body = `${Date.now().toString(36)}.${randomBytes(16).toString("hex")}.${payload}`;
  const signature = createHmac("sha256", secret()).update(body).digest("hex");
  return `${body}.${signature}`;
}

export function verifySignedState(state: string | null | undefined): string | null {
  if (!state) return null;
  const parts = state.split(".");
  if (parts.length !== 4) return null;
  const [timestamp, nonce, payload, signature] = parts;
  const expected = createHmac("sha256", secret()).update(`${timestamp}.${nonce}.${payload}`).digest("hex");
  const a = Buffer.from(signature);
  const b = Buffer.from(expected);
  if (a.length !== b.length || !timingSafeEqual(a, b)) return null;
  const issuedAt = parseInt(timestamp, 36);
  if (!Number.isFinite(issuedAt) || Date.now() - issuedAt >= SIGNED_STATE_MAX_AGE_MS) return null;
  return payload;
}

export function createSessionValue(userId: string) {
  const signature = createHmac("sha256", secret()).update(userId).digest("hex");
  return `${userId}.${signature}`;
}

export function verifySessionValue(value: string | undefined): AppUser | null {
  if (!value) return null;
  const separatorIndex = value.lastIndexOf(".");
  if (separatorIndex === -1) return null;
  const userId = value.slice(0, separatorIndex);
  const user = findUser(userId);
  if (!user) return null;
  const expected = createSessionValue(userId);
  const a = Buffer.from(value);
  const b = Buffer.from(expected);
  return a.length === b.length && timingSafeEqual(a, b) ? user : null;
}

export async function isAuthenticated() {
  return Boolean(await getSessionUser());
}

export async function getSessionUser() {
  return verifySessionValue((await cookies()).get(SESSION_COOKIE)?.value);
}

export function attachSession(response: NextResponse, userId: string) {
  response.cookies.set(SESSION_COOKIE, createSessionValue(userId), {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax",
    path: "/",
    maxAge: 60 * 60 * 24 * 30,
  });
  return response;
}

// ---------- accesso dall'app Android ----------

export const APP_SCHEME = "app.euganeo.casa";

// Codice monouso di fatto (vale 10 minuti) che l'app scambia con la sessione. Lega l'utente alla
// sfida generata dall'app: chi lo intercetta senza conoscere il `verifier` non può usarlo.
export function createAppCode(userId: string, challenge: string) {
  return createSignedState(`a-${userId}-${challenge}`);
}

export function openAppCode(code: string | null | undefined, verifier: string): AppUser | null {
  const payload = verifySignedState(code);
  const match = payload?.match(/^a-([a-z]+)-([0-9a-f]{64})$/);
  if (!match || !/^[0-9a-f]{32,128}$/.test(verifier)) return null;
  const digest = createHash("sha256").update(verifier).digest("hex");
  const a = Buffer.from(digest);
  const b = Buffer.from(match[2]);
  if (a.length !== b.length || !timingSafeEqual(a, b)) return null;
  return findUser(match[1]) ?? null;
}

// Risposta 401 comune alle route API protette.
export function unauthorized() {
  return NextResponse.json({ error: "Unauthorized" }, { status: 401 });
}
