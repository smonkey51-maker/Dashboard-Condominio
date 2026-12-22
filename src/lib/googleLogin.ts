import { createOAuthClient } from "./googleClient";

const loginScopes = ["openid", "email"];


export function googleLoginUrl(state: string) {
  return createOAuthClient("/api/auth/google/callback").generateAuthUrl({ scope: loginScopes, state, prompt: "select_account" });
}

export async function verifyGoogleLogin(code: string) {
  const client = createOAuthClient("/api/auth/google/callback");
  const { tokens } = await client.getToken(code);
  if (!tokens.id_token) throw new Error("Google did not return an ID token");
  const ticket = await client.verifyIdToken({ idToken: tokens.id_token, audience: process.env.GOOGLE_CLIENT_ID! });
  const payload = ticket.getPayload();
  if (!payload?.email || !payload.email_verified) throw new Error("Google account email is not verified");
  return payload.email;
}
