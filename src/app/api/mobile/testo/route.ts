import { NextRequest, NextResponse } from "next/server";
import { getSessionUser } from "@/lib/auth";
import { loadState } from "@/lib/db";
import { findCausale } from "@/lib/emailText";
import { fetchEmailSections } from "@/lib/google";

export const dynamic = "force-dynamic";
export const maxDuration = 30;

// Testo dell'email (e dei PDF allegati) a paragrafi. Letto da Gmail a ogni apertura, mai salvato.
export async function GET(request: NextRequest) {
  if (!(await getSessionUser())) return NextResponse.json({ error: "Unauthorized" }, { status: 401 });
  const [source, ...rest] = (request.nextUrl.searchParams.get("ref") || "").split("~");
  const id = rest.join("~");
  const state = await loadState();
  const item = state.items.find((i) => i.source === source && i.external_id === id);
  if (!item || source !== "gmail") return NextResponse.json({ sections: [], causale: null });
  try {
    const sections = await fetchEmailSections(item.external_id);
    return NextResponse.json({ sections, causale: findCausale(sections) }, { headers: { "Cache-Control": "private, no-store" } });
  } catch (error) {
    console.error("Email text read failed", error);
    return NextResponse.json({ error: "Impossibile leggere il testo" }, { status: 502 });
  }
}
