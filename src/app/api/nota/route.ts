import { NextRequest, NextResponse } from "next/server";
import { getSessionUser } from "@/lib/auth";
import { setNote } from "@/lib/db";

// Annotazioni dell'utente su una scadenza: "pagato" e data scelta a mano.
// Accetta JSON (app Android) o un modulo HTML (pagina di dettaglio del sito).
export async function POST(request: NextRequest) {
  if (!(await getSessionUser())) return NextResponse.json({ error: "Unauthorized" }, { status: 401 });

  const isJson = (request.headers.get("content-type") ?? "").includes("application/json");
  let ref = "";
  let paid: boolean | undefined;
  let due: string | null | undefined;
  try {
    if (isJson) {
      const body = await request.json();
      ref = String(body.ref ?? "");
      if (typeof body.paid === "boolean") paid = body.paid;
      if (body.due === null || typeof body.due === "string") due = body.due;
    } else {
      const form = await request.formData();
      ref = String(form.get("ref") ?? "");
      const p = form.get("paid");
      if (p === "1" || p === "0") paid = p === "1";
      const d = form.get("due");
      if (typeof d === "string") due = d === "" ? null : d;
    }
  } catch {
    return NextResponse.json({ error: "Bad request" }, { status: 400 });
  }
  if (typeof due === "string" && !/^\d{4}-\d{2}-\d{2}$/.test(due)) return NextResponse.json({ error: "Data non valida" }, { status: 400 });
  if (!ref) return NextResponse.json({ error: "Voce mancante" }, { status: 400 });

  let key = ref;
  try { key = decodeURIComponent(ref); } catch { /* già decodificato */ }
  const ok = await setNote(key, { paid, due });
  if (!ok) return NextResponse.json({ error: "Voce non trovata" }, { status: 404 });
  if (isJson) return NextResponse.json({ ok: true });
  return NextResponse.redirect(new URL(`/dettaglio/${encodeURIComponent(key)}`, request.url), 303);
}
