import { NextRequest, NextResponse } from "next/server";
import { APP_SCHEME, createAppCode, getSessionUser } from "@/lib/auth";

export const dynamic = "force-dynamic";

// Seconda metà dell'accesso dall'app: l'app apre questa pagina in Chrome con la sua sfida.
// Senza sessione si passa dal login Google, poi si torna qui e si apre l'app con un codice.
export async function GET(request: NextRequest) {
  const challenge = request.nextUrl.searchParams.get("c") || "";
  if (!/^[0-9a-f]{64}$/.test(challenge)) return NextResponse.json({ error: "Richiesta non valida" }, { status: 400 });
  const user = await getSessionUser();
  if (!user) return NextResponse.redirect(new URL(`/api/auth/google?c=${challenge}`, request.url), 303);
  const link = `${APP_SCHEME}://login?code=${encodeURIComponent(createAppCode(user.id, challenge))}`;
  const html = `<!doctype html><html lang="it"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Euganeo Casa</title></head><body style="font-family:system-ui,sans-serif;padding:2rem"><p>Accesso riuscito.</p><p><a href="${link}">Apri l’app</a></p><script>location.replace(${JSON.stringify(link)})</script></body></html>`;
  return new NextResponse(html, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
}
