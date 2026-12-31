import { google } from "googleapis";
import { createOAuthClient } from "./googleClient";

const oauthClient = () => createOAuthClient("/api/google/callback");
import { loadState, saveState, type Attachment, type SyncedItem } from "./db";
import { decryptSecret, encryptSecret } from "./crypto";
import { classify } from "./classify";
import { extractFromTexts, type Extracted } from "./extract";
import { htmlToText, paragraphs } from "./emailText";

const googleScopes = [
  "https://www.googleapis.com/auth/gmail.readonly",
  "https://www.googleapis.com/auth/calendar.readonly",
];


export function googleAuthorizationUrl(state: string) {
  const loginHint = process.env.GOOGLE_LOGIN_EMAIL_NICOLO?.trim();
  return createOAuthClient("/api/google/callback").generateAuthUrl({
    access_type: "offline",
    prompt: "consent",
    scope: googleScopes,
    include_granted_scopes: true,
    login_hint: loginHint || undefined,
    state,
  });
}

export async function saveGoogleAuthorization(code: string) {
  const client = createOAuthClient("/api/google/callback");
  const { tokens } = await client.getToken(code);
  if (!tokens.refresh_token) throw new Error("Google did not return a refresh token");
  const granted = (tokens.scope || "").split(" ");
  const missing = googleScopes.filter((scope) => !granted.includes(scope));
  if (missing.length) throw new Error(`Permessi Google mancanti: ${missing.join(", ")}`);
  const state = await loadState();
  state.googleRefreshToken = encryptSecret(tokens.refresh_token);
  delete state.gmailRefreshToken;
  delete state.calendarRefreshToken;
  state.lastRun = undefined;
  await saveState(state);
}

function clientFor(refreshToken: string | undefined) {
  if (!refreshToken) return null;
  const auth = createOAuthClient("/api/google/callback");
  auth.setCredentials({ refresh_token: decryptSecret(refreshToken) });
  return auth;
}

function isRevoked(error: unknown) {
  const text = error instanceof Error ? error.message : String(error);
  return /invalid_grant|invalid_rapt|unauthorized_client|Token has been expired or revoked/i.test(text);
}

type MessagePart = { partId?: string | null; filename?: string | null; mimeType?: string | null; body?: { size?: number | null; attachmentId?: string | null; data?: string | null } | null; parts?: MessagePart[] | null };

// Visita tutte le parti del messaggio, la radice compresa: unico punto che scende nell'albero MIME.
function* walkParts(part: MessagePart | undefined): Generator<MessagePart> {
  if (!part) return;
  yield part;
  for (const child of part.parts || []) yield* walkParts(child);
}

function attachmentCount(part: MessagePart | undefined): number {
  let n = 0;
  for (const p of walkParts(part)) if (p.filename) n++;
  return n;
}

function attachmentList(part: MessagePart | undefined): Attachment[] {
  const found: Attachment[] = [];
  for (const p of walkParts(part)) {
    if (p.filename && p.partId) found.push({ part_id: p.partId, filename: p.filename, mime: p.mimeType || "application/octet-stream", size: p.body?.size || 0 });
  }
  return found;
}

function findPart(part: MessagePart | undefined, partId: string): MessagePart | undefined {
  for (const p of walkParts(part)) if (p.partId === partId) return p;
  return undefined;
}

// Attachments are never stored: the file is fetched from Gmail when it is opened.
export async function fetchAttachment(messageId: string, partId: string) {
  const state = await loadState();
  const auth = clientFor(state.googleRefreshToken || state.gmailRefreshToken);
  if (!auth) throw new Error("Nessun account Google collegato");
  const gmail = google.gmail({ version: "v1", auth });
  const message = await gmail.users.messages.get({ userId: "me", id: messageId, format: "full" });
  const part = findPart((message.data.payload || undefined) as MessagePart | undefined, partId);
  if (!part) return null;
  let data = part.body?.data || null;
  if (!data && part.body?.attachmentId) {
    const att = await gmail.users.messages.attachments.get({ userId: "me", messageId, id: part.body.attachmentId });
    data = att.data.data || null;
  }
  if (!data) return null;
  return { buffer: Buffer.from(data, "base64url"), mime: part.mimeType || "application/octet-stream", filename: part.filename || "allegato" };
}

function attachmentTypes(part: MessagePart | undefined): string[] {
  const found = new Set<string>();
  for (const p of walkParts(part)) {
    const ext = p.filename?.split(".").pop()?.toLowerCase();
    if (p.filename && ext && ext.length <= 5 && ext !== p.filename.toLowerCase()) found.add(ext);
  }
  return [...found];
}

type IncomingItem = Omit<SyncedItem, "external_id" | "occurred_at" | "ends_at" | "source_url" | "attachment_count" | "file_types" | "attachments"> & {
  externalId: string;
  occurredAt: string;
  endsAt: string | null;
  sourceUrl: string | null;
  attachmentCount: number;
  fileTypes?: string[];
  attachments?: Attachment[];
};

function normalize(item: IncomingItem): SyncedItem {
  return {
    source: item.source,
    external_id: item.externalId,
    kind: item.kind,
    title: item.title,
    sender: item.sender,
    summary: item.summary,
    occurred_at: item.occurredAt,
    ends_at: item.endsAt,
    location: item.location,
    source_url: item.sourceUrl,
    unread: item.unread,
    attachment_count: item.attachmentCount,
    file_types: item.fileTypes,
    attachments: item.attachments,
  };
}

const CONDOMINIO_LABELS = ["condominio euganeo", "condominio_elaborato"];
const MAX_EMAILS = 300;

// Le etichette non le mette nessuno da sé: chi scrive più volte nelle mail già raccolte (l'amministratore)
// viene cercato anche senza etichetta. Gli indirizzi di chi usa l'app restano fuori.
const VOLTE_PER_MITTENTE = 3;
export function mittentiAbituali(items: Pick<SyncedItem, "source" | "sender">[], esclusi: string[]) {
  const volte = new Map<string, number>();
  for (const item of items) {
    if (item.source !== "gmail" || !item.sender) continue;
    const indirizzo = (item.sender.match(/<([^>]+)>/)?.[1] ?? item.sender).trim().toLowerCase();
    if (!/^[^\s@()<>]+@[^\s@()<>]+$/.test(indirizzo) || esclusi.includes(indirizzo)) continue;
    volte.set(indirizzo, (volte.get(indirizzo) ?? 0) + 1);
  }
  return [...volte].filter(([, n]) => n >= VOLTE_PER_MITTENTE).map(([indirizzo]) => indirizzo);
}

async function listEmailIds(gmail: ReturnType<typeof google.gmail>, mittenti: string[]) {
  const { data } = await gmail.users.labels.list({ userId: "me" });
  const labelIds = (data.labels || [])
    .filter((label) => label.id && CONDOMINIO_LABELS.includes((label.name || "").trim().toLowerCase()))
    .map((label) => label.id!);

  const ids = new Set<string>();
  if (!labelIds.length) {
    // Labels not found (renamed?): fall back to a text search so the sync never goes empty.
    console.warn("Gmail labels for the condominio not found, using text search");
    const fallback = await gmail.users.messages.list({ userId: "me", maxResults: 100, q: 'in:anywhere ("Condominio Euganeo" OR Euganeo) -in:spam -in:trash' });
    (fallback.data.messages || []).forEach((m) => m.id && ids.add(m.id));
    return [...ids];
  }
  if (mittenti.length) {
    // Per prime, così il tetto di MAX_EMAILS non taglia le più recenti.
    const recenti = await gmail.users.messages.list({ userId: "me", maxResults: 50, q: `from:{${mittenti.join(" ")}} newer_than:90d` });
    (recenti.data.messages || []).forEach((m) => m.id && ids.add(m.id));
  }
  for (const labelId of labelIds) {
    let pageToken: string | undefined;
    do {
      const page = await gmail.users.messages.list({ userId: "me", labelIds: [labelId], maxResults: 100, pageToken });
      (page.data.messages || []).forEach((m) => m.id && ids.add(m.id));
      pageToken = ids.size < MAX_EMAILS ? page.data.nextPageToken || undefined : undefined;
    } while (pageToken);
  }
  return [...ids].slice(0, MAX_EMAILS);
}

function decode(data?: string | null) {
  return data ? Buffer.from(data, "base64url").toString("utf8") : "";
}

// Molte email hanno una parte "testo semplice" che è solo un segnaposto ("usa un visualizzatore HTML…"):
// in quel caso il contenuto vero è nella parte HTML.
const SEGNAPOSTO = /visualizzatore\s+html|html\s+compatibile|enable\s+html|view\s+(this\s+)?(message|email)|non\s+(riesci|si\s+vede)|can'?t\s+see\s+this/i;
function sceglieTesto(plain: string, daHtml: () => string): string {
  const semplice = plain.trim();
  if (semplice && !(semplice.length < 300 && SEGNAPOSTO.test(semplice))) return semplice;
  const ricavato = daHtml();
  return ricavato.trim() || semplice;
}

function bodyText(part: MessagePart | undefined): string {
  if (!part) return "";
  const plain: string[] = [];
  const html: string[] = [];
  const walk = (p: MessagePart) => {
    if (p.mimeType === "text/plain" && !p.filename) plain.push(decode(p.body?.data));
    else if (p.mimeType === "text/html" && !p.filename) html.push(decode(p.body?.data));
    for (const child of p.parts || []) walk(child);
  };
  walk(part);
  const text = sceglieTesto(plain.join("\n"), () => html.join("\n").replace(/<(style|script)[\s\S]*?<\/\1>/gi, " ").replace(/<[^>]+>/g, " ").replace(/&nbsp;/g, " ").replace(/&euro;/g, "€").replace(/&amp;/g, "&"));
  return text.replace(/[ \t\r\f]+/g, " ").slice(0, 20000);
}

// Testo dell'email e degli allegati PDF a blocchi, letto da Gmail al momento e mai salvato.
export type EmailSection = { title: string; paragraphs: string[] };
export async function fetchEmailSections(messageId: string): Promise<EmailSection[]> {
  const state = await loadState();
  const auth = clientFor(state.googleRefreshToken || state.gmailRefreshToken);
  if (!auth) throw new Error("Nessun account Google collegato");
  const gmail = google.gmail({ version: "v1", auth });
  const message = await gmail.users.messages.get({ userId: "me", id: messageId, format: "full" });
  const payload = (message.data.payload || undefined) as MessagePart | undefined;
  const sections: EmailSection[] = [];
  const plain: string[] = [];
  const html: string[] = [];
  const walk = (p: MessagePart) => {
    if (p.mimeType === "text/plain" && !p.filename) plain.push(decode(p.body?.data));
    else if (p.mimeType === "text/html" && !p.filename) html.push(decode(p.body?.data));
    for (const child of p.parts || []) walk(child);
  };
  if (payload) walk(payload);
  const body = paragraphs(sceglieTesto(plain.join("\n"), () => html.map(htmlToText).join("\n")));
  if (body.length) sections.push({ title: "Testo dell’email", paragraphs: body });
  for (const pdf of await readPdfAttachments(gmail, messageId, payload)) {
    try {
      const text = paragraphs(await pdfText(pdf.buffer));
      if (text.length) sections.push({ title: `Allegato: ${pdf.filename}`, paragraphs: text });
    } catch (error) {
      console.error("PDF text read failed", error);
    }
  }
  return sections;
}

// Fino a due PDF piccoli di un messaggio, letti da Gmail; un errore su un allegato non blocca gli altri.
async function readPdfAttachments(gmail: ReturnType<typeof google.gmail>, messageId: string, payload: MessagePart | undefined) {
  const pdfs = attachmentList(payload).filter((a) => (/pdf/i.test(a.mime) || /\.pdf$/i.test(a.filename)) && a.size <= 3 * 1024 * 1024).slice(0, 2);
  const out: { filename: string; buffer: Buffer }[] = [];
  for (const att of pdfs) {
    try {
      const part = findPart(payload, att.part_id);
      let data = part?.body?.data || null;
      if (!data && part?.body?.attachmentId) {
        data = (await gmail.users.messages.attachments.get({ userId: "me", messageId, id: part.body.attachmentId })).data.data || null;
      }
      if (data) out.push({ filename: att.filename, buffer: Buffer.from(data, "base64url") });
    } catch (error) {
      console.error("PDF attachment read failed", error);
    }
  }
  return out;
}

async function pdfText(buffer: Buffer) {
  const { extractText, getDocumentProxy } = await import("unpdf");
  const pdf = await getDocumentProxy(new Uint8Array(buffer));
  const { text } = await extractText(pdf, { mergePages: true });
  return text.slice(0, 20000);
}

// Amounts and due dates are often only in the body or in the attached PDF, not in the subject.
// Only what is found is stored (never the text itself), and each email is read once.
async function extractFor(gmail: ReturnType<typeof google.gmail>, id: string, payload: MessagePart | undefined, sentAt: string): Promise<Extracted> {
  const sources: { label: "testo email" | "allegato"; text: string }[] = [];
  const body = bodyText(payload);
  if (body) sources.push({ label: "testo email", text: body });
  for (const pdf of await readPdfAttachments(gmail, id, payload)) {
    try {
      sources.push({ label: "allegato", text: await pdfText(pdf.buffer) });
    } catch (error) {
      console.error("PDF text extraction failed", error);
    }
  }
  return extractFromTexts(sources, sentAt);
}

// A reading that found neither amount nor deadline (PDF not readable yet, temporary error) is retried
// at most every 6 hours instead of being kept forever.
const RETRY_EMPTY_MS = 6 * 3600000;
// Le letture della tabella fatte con le regole precedenti si rifanno.
const needsReading = (e?: Extracted) => !e || "tabella" in e || "rate" in e || (!e.amount && !e.due && Date.now() - new Date(e.checked_at).getTime() > RETRY_EMPTY_MS);

const MAX_NEW_EXTRACTIONS = 25; // keeps a sync well inside the function time limit; the rest follows next time

async function fetchEmails(auth: ReturnType<typeof oauthClient>, previous: Map<string, SyncedItem>) {
  const gmail = google.gmail({ version: "v1", auth });
  const nostri = [process.env.GOOGLE_LOGIN_EMAIL_NICOLO, process.env.GOOGLE_LOGIN_EMAIL_JESSICA].map((e) => (e || "").trim().toLowerCase());
  const messageIds = await listEmailIds(gmail, mittentiAbituali([...previous.values()], nostri));
  let budget = MAX_NEW_EXTRACTIONS;

  const fetchOne = async (id: string) => {
    const known = previous.get(`gmail:${id}`);
    const complete = Boolean(known?.attachments !== undefined && (!needsReading(known.extracted) || classify(known.title, known.attachment_count) !== "payment"));
    // Already seen and fully read: only the light metadata (read/unread, subject) is refreshed.
    const response = await gmail.users.messages.get(complete
      ? { userId: "me", id, format: "metadata", metadataHeaders: ["Subject", "From"] }
      : { userId: "me", id, format: "full" });
    const message = response.data;
    const headers = Object.fromEntries((message.payload?.headers || []).map((header) => [header.name?.toLowerCase(), header.value || ""]));
    const occurredAt = new Date(Number(message.internalDate || Date.now())).toISOString();
    const subject = headers.subject || "(senza oggetto)";
    const unread = message.labelIds?.includes("UNREAD") ? 1 : 0;
    if (complete && known) {
      return { ...known, title: subject, sender: headers.from || known.sender, summary: message.snippet || known.summary, occurred_at: occurredAt, unread };
    }
    const payload = (message.payload || undefined) as MessagePart | undefined;
    const attachments = attachmentCount(message.payload || undefined);
    const kind = classify(subject, attachments);
    let extracted: Extracted | undefined = known?.extracted;
    if (kind === "payment" && needsReading(extracted) && budget > 0) {
      budget -= 1;
      extracted = await extractFor(gmail, id, payload, occurredAt);
    }
    return { ...normalize({
      source: "gmail",
      externalId: id,
      kind,
      title: subject,
      sender: headers.from || "",
      summary: message.snippet || "",
      occurredAt,
      endsAt: null,
      location: null,
      sourceUrl: `https://mail.google.com/mail/#all/${id}`,
      unread,
      attachmentCount: attachments,
      fileTypes: attachmentTypes(message.payload || undefined),
      attachments: attachmentList(payload),
    }), extracted };
  };

  // Chunked to stay under Gmail's per-user concurrency limits.
  const emails: SyncedItem[] = [];
  for (let i = 0; i < messageIds.length; i += 20) {
    emails.push(...(await Promise.all(messageIds.slice(i, i + 20).map(fetchOne))));
  }
  return emails;
}

async function fetchEvents(auth: ReturnType<typeof oauthClient>) {
  const calendar = google.calendar({ version: "v3", auth });
  const now = new Date();
  const calendarResponse = await calendar.events.list({
    calendarId: "primary",
    q: "Euganeo",
    singleEvents: true,
    orderBy: "startTime",
    timeMin: new Date(now.getTime() - 730 * 86400000).toISOString(),
    timeMax: new Date(now.getTime() + 540 * 86400000).toISOString(),
    maxResults: 250,
  });

  return (calendarResponse.data.items || []).filter((event) => event.id && event.summary).map((event) => normalize({
    source: "calendar",
    externalId: event.id!,
    kind: /assemblea|riunione|convocazione/i.test(event.summary || "") ? "assembly" : "event",
    title: event.summary!,
    sender: null,
    summary: event.description || "",
    occurredAt: event.start?.dateTime || event.start?.date || now.toISOString(),
    endsAt: event.end?.dateTime || event.end?.date || null,
    location: event.location || null,
    sourceUrl: event.htmlLink || null,
    unread: 0,
    attachmentCount: 0,
  }));
}

export async function syncGoogle() {
  const state = await loadState();
  const legacy = state.gmailRefreshToken || state.calendarRefreshToken;
  const token = state.googleRefreshToken || legacy;
  const auth = clientFor(token);
  if (!auth) throw new Error("Nessun account Google collegato");
  // A legacy single-service token only covers one service: don't query the other.
  const useGmail = Boolean(state.googleRefreshToken || state.gmailRefreshToken);
  const useCalendar = Boolean(state.googleRefreshToken || (!state.gmailRefreshToken && state.calendarRefreshToken));

  const [gmailResult, calendarResult] = await Promise.allSettled([
    useGmail ? fetchEmails(auth, new Map(state.items.map((item) => [`${item.source}:${item.external_id}`, item]))) : Promise.resolve([] as SyncedItem[]),
    useCalendar ? fetchEvents(auth) : Promise.resolve([] as SyncedItem[]),
  ]);
  const failures = [gmailResult, calendarResult].filter((r): r is PromiseRejectedResult => r.status === "rejected");
  const emails = gmailResult.status === "fulfilled" ? gmailResult.value : [];
  const events = calendarResult.status === "fulfilled" ? calendarResult.value : [];

  if (failures.length) {
    failures.forEach((f) => console.error("Google sync partial failure", f.reason));
    // Keep whatever succeeded, and record the failure so the UI can show it.
    const reconnect = failures.some((f) => isRevoked(f.reason));
    state.lastRun = {
      synced_at: new Date().toISOString(),
      email_count: emails.length,
      event_count: events.length,
      status: "error",
      error: reconnect ? "Autorizzazione Google scaduta o revocata" : "Errore durante la lettura di Gmail o Calendar",
      needs_reconnect: reconnect,
    };
  }

  const merged = new Map(state.items.map((item) => [`${item.source}:${item.external_id}`, item]));
  for (const item of [...emails, ...events]) merged.set(`${item.source}:${item.external_id}`, item);
  state.items = [...merged.values()]
    .sort((a, b) => b.occurred_at.localeCompare(a.occurred_at))
    .slice(0, 300);
  if (!failures.length) {
    state.lastRun = { synced_at: new Date().toISOString(), email_count: emails.length, event_count: events.length, status: "success" };
  }
  await saveState(state);
  if (failures.length === 2 || (failures.length && !emails.length && !events.length)) {
    throw new Error(state.lastRun!.error);
  }
  return { emails: emails.length, events: events.length, partial: failures.length > 0 };
}
