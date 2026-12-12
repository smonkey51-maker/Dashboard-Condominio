import { NextResponse } from "next/server";
import { getSessionUser } from "@/lib/auth";
import { dashboardData, type SyncedItem } from "@/lib/db";
import {
  CONDOMINIO_IBAN,
  communicationsOf,
  documentsOf,
  elapsedPct,
  itemRef,
  meetingsOf,
  nextActionOf,
  paymentStatusLabels,
  paymentsOf,
} from "@/lib/view";

export const dynamic = "force-dynamic";

const iso = (d: Date | null) => (d ? d.toISOString() : null);

function base(item: SyncedItem) {
  return {
    ref: decodeURIComponent(itemRef(item)),
    sender: item.sender,
    summary: item.summary,
    date: item.occurred_at,
    location: item.location,
    sourceUrl: item.source_url,
    attachments: (item.attachments ?? []).map((a, index) => ({ index, filename: a.filename, mime: a.mime, size: a.size })),
  };
}

// Stessi dati della dashboard web, in JSON per l'app Android. Usa lo stesso cookie di sessione
// del sito: l'app lo ottiene accedendo con Google nella pagina di login.
export async function GET() {
  const user = await getSessionUser();
  if (!user) return NextResponse.json({ error: "Unauthorized" }, { status: 401 });

  const { items, lastRun, connected } = await dashboardData();
  const action = nextActionOf(items);
  const meetings = meetingsOf(items);

  return NextResponse.json({
    user: user.name,
    connected,
    iban: CONDOMINIO_IBAN,
    lastRun: lastRun
      ? { syncedAt: lastRun.synced_at, ok: lastRun.status === "success", error: lastRun.error ?? null, needsReconnect: Boolean(lastRun.needs_reconnect) }
      : null,
    next: action
      ? action.kind === "payment"
        ? {
            kind: "payment",
            ref: decodeURIComponent(itemRef(action.payment.item)),
            title: action.payment.title,
            amount: action.payment.amount,
            when: iso(action.payment.due),
            hasTime: false,
            location: null,
            progress: elapsedPct(action.payment),
          }
        : {
            kind: "meeting",
            ref: decodeURIComponent(itemRef(action.meeting.item)),
            title: action.meeting.title,
            amount: null,
            when: iso(action.meeting.when),
            hasTime: action.meeting.hasTime,
            location: action.meeting.item.location,
            progress: null,
          }
      : null,
    payments: paymentsOf(items).map((p) => ({
      ...base(p.item),
      title: p.title,
      amount: p.amount,
      due: iso(p.due),
      status: p.status,
      statusLabel: paymentStatusLabels[p.status],
      section: p.section,
      rata: p.rata,
    })),
    meetings: meetings.map((m) => ({
      ...base(m.item),
      title: m.title,
      when: iso(m.when),
      whenKnown: m.whenKnown,
      hasTime: m.hasTime,
      past: m.past,
    })),
    communications: communicationsOf(items).map((c) => ({ ...base(c.item), title: c.title, type: c.type, kind: c.kind })),
    documents: documentsOf(items).map((d) => ({ ...base(d.item), title: d.title, type: d.type, year: d.year })),
  });
}
