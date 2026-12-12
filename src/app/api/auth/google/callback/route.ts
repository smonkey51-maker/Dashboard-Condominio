import { NextRequest, NextResponse } from "next/server";
import { attachSession, findUserByEmail, verifySignedState } from "@/lib/auth";
import { verifyGoogleLogin } from "@/lib/googleLogin";

export async function GET(request: NextRequest) {
  const state = request.nextUrl.searchParams.get("state");
  const code = request.nextUrl.searchParams.get("code");
  const payload = verifySignedState(state);
  if (payload === null || !code) {
    console.error("Google login callback: state/code check failed", {
      hasValidState: payload !== null,
      hasCode: Boolean(code),
    });
    return NextResponse.redirect(new URL("/login?error=1", request.url));
  }
  try {
    const email = await verifyGoogleLogin(code);
    const user = findUserByEmail(email);
    if (!user) {
      console.error(`Google login callback: email not in allowlist (${email})`);
      return NextResponse.redirect(new URL("/login?error=denied", request.url));
    }
    // Accesso iniziato dall'app Android: si torna al passaggio che le consegna il codice.
    const target = /^m[0-9a-f]{64}$/.test(payload) ? `/api/mobile/link?c=${payload.slice(1)}` : "/";
    return attachSession(NextResponse.redirect(new URL(target, request.url), 303), user.id);
  } catch (error) {
    console.error("Google login callback failed", error);
    return NextResponse.redirect(new URL("/login?error=1", request.url));
  }
}
