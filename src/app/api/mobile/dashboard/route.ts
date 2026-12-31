import { NextResponse } from "next/server";
import { getSessionUser, unauthorized } from "@/lib/auth";
import { cleanSnippet } from "@/lib/emailText";
import { dashboardData, type SyncedItem } from "@/lib/db";
import { syncGoogle } from "@/lib/google";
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
export const maxDuration = 60;

// Il cron passa una volta al giorno: l'app, che qui si collega anche in sottofondo ogni 30 minuti
// per gli avvisi, deve far rileggere Gmail quando i dati sono vecchi.
const VECCHI_DOPO_MS = 25 * 60_000;

const iso = (d: Date | null) => (d ? d.toISOString() : null);

// Le date lette dal testo di un'email sono "ore locali" senza fuso: il server le ha costruite con i
// getter locali, quindi vanno scritte allo stesso modo. Inviarle come istante UTC le sposterebbe
// di un'ora o di un giorno sul telefono.
const p2 = (n: number) => String(n).padStart(2, "0");
const day = (d: Date | null) => (d ? `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}` : null);
const stamp = (d: Date, withTime: boolean) => (withTime ? `${day(d)}T${p2(d.getHours())}:${p2(d.getMinutes())}:00` : day(d));

function base(item: SyncedItem) {
  return {
    ref: decodeURIComponent(itemRef(item)),
    sender: item.sender,
    summary: cleanSnippet(item.summary),
    date: item.occurred_at,
    location: item.location,
    subject: item.title,
    unread: Boolean(item.unread),
    sourceUrl: item.source_url,
    attachments: (item.attachments ?? []).map((a, index) => ({ index, filename: a.filename, mime: a.mime, size: a.size })),
  };
}

// Stessi dati della dashboard web, in JSON per l'app Android. Usa lo stesso cookie di sessione
// del sito: l'app lo ottiene accedendo con Google nella pagina di login.
export async function GET() {
  const user = await getSessionUser();
  if (!user) return unauthorized();

  let data = await dashboardData();
  if (data.connected && (!data.lastRun || Date.now() - new Date(data.lastRun.synced_at).getTime() > VECCHI_DOPO_MS)) {
    try {
      await syncGoogle();
    } catch (error) {
      console.error("Mobile sync failed", error); // si mostrano i dati salvati
    }
    data = await dashboardData();
  }
  const { items, lastRun, connected } = data;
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
            when: day(action.payment.due),
            hasTime: false,
            location: null,
            progress: elapsedPct(action.payment),
          }
        : {
            kind: "meeting",
            ref: decodeURIComponent(itemRef(action.meeting.item)),
            title: action.meeting.title,
            amount: null,
            when: action.meeting.item.source === "calendar" ? iso(action.meeting.when) : stamp(action.meeting.when, action.meeting.hasTime),
            hasTime: action.meeting.hasTime,
            location: action.meeting.item.location,
            progress: null,
          }
      : null,
    payments: paymentsOf(items).map((p) => ({
      ...base(p.item),
      title: p.title,
      amount: p.amount,
      amountSource: p.amountSource,
      amountAmbiguous: p.amountAmbiguous,
      due: day(p.due),
      status: p.status,
      statusLabel: paymentStatusLabels[p.status],
      section: p.section,
      rata: p.rata,
      paid: p.paid,
      dueManual: p.dueManual,
    })),
    meetings: meetings.map((m) => ({
      ...base(m.item),
      title: m.title,
      when: m.item.source === "calendar" ? iso(m.when) : stamp(m.when, m.hasTime),
      whenKnown: m.whenKnown,
      hasTime: m.hasTime,
      past: m.past,
    })),
    communications: communicationsOf(items).map((c) => ({ ...base(c.item), title: c.title, type: c.type, kind: c.kind })),
    documents: documentsOf(items).map((d) => ({ ...base(d.item), title: d.title, type: d.type, year: d.year })),
  });
}
