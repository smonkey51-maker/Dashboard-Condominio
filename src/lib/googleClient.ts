import { google } from "googleapis";

// Client OAuth Google condiviso da login e collegamento Calendar: cambia solo il percorso di callback.
export function createOAuthClient(callbackPath: string) {
  const clientId = process.env.GOOGLE_CLIENT_ID;
  const clientSecret = process.env.GOOGLE_CLIENT_SECRET;
  const appUrl = process.env.APP_URL;
  const missing = [!clientId && "GOOGLE_CLIENT_ID", !clientSecret && "GOOGLE_CLIENT_SECRET", !appUrl && "APP_URL"].filter(Boolean);
  if (missing.length) throw new Error(`Google OAuth is not configured: missing ${missing.join(", ")}`);
  return new google.auth.OAuth2(clientId, clientSecret, `${appUrl}${callbackPath}`);
}
