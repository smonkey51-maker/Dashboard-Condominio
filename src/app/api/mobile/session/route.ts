import { NextRequest, NextResponse } from "next/server";
import { createSessionValue, openAppCode } from "@/lib/auth";

export const dynamic = "force-dynamic";

// L'app scambia il codice ricevuto dal browser, più il suo `verifier`, con il valore di sessione.
export async function POST(request: NextRequest) {
  const body = (await request.json().catch(() => null)) as { code?: string; verifier?: string } | null;
  const user = openAppCode(body?.code, body?.verifier || "");
  if (!user) return NextResponse.json({ error: "Codice non valido o scaduto" }, { status: 401 });
  return NextResponse.json({ session: createSessionValue(user.id), name: user.name });
}
