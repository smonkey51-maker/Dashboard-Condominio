import { NextRequest, NextResponse } from "next/server";
import { createSignedState } from "@/lib/auth";
import { googleLoginUrl } from "@/lib/googleLogin";

export async function GET(request: NextRequest) {
  try {
    // Dall'app Android arriva `c`, la sfida del login: viaggia dentro lo stato firmato e
    // riporta l'utente a /api/mobile/link dopo l'accesso. Senza `c` il login è quello di sempre.
    const challenge = request.nextUrl.searchParams.get("c");
    const payload = challenge && /^[0-9a-f]{64}$/.test(challenge) ? `m${challenge}` : "";
    const url = googleLoginUrl(createSignedState(payload));
    return NextResponse.redirect(url);
  } catch (error) {
    console.error(error);
    return NextResponse.redirect(new URL("/login?error=1", request.url));
  }
}
