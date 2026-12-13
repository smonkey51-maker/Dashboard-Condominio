// Testo di un'email diviso in paragrafi, per mostrarlo a blocchi nell'app. Letto da Gmail
// quando si apre il dettaglio e mai salvato (come gli allegati).

const ENTITIES: Record<string, string> = { amp: "&", nbsp: " ", euro: "€", quot: '"', apos: "'", lt: "<", gt: ">", egrave: "è", eacute: "é", agrave: "à", ograve: "ò", ugrave: "ù", igrave: "ì" };

export function decodeEntities(text: string) {
  return text
    .replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(+n))
    .replace(/&#x([0-9a-f]+);/gi, (_, n) => String.fromCodePoint(parseInt(n, 16)))
    .replace(/&([a-z]+);/gi, (m, name) => ENTITIES[name.toLowerCase()] ?? m);
}

// Testo segnaposto che alcuni programmi di invio lasciano nell'anteprima.
const PREHEADER = /this is your preheader text for this email\s*\(read more about email preheaders here\s*-?\s*\)\s*/gi;

/** Anteprima di Gmail pulita da entità HTML e dal testo segnaposto. */
export function cleanSnippet(text: string | null) {
  if (!text) return text;
  const out = decodeEntities(text).replace(PREHEADER, "").replace(/\s+/g, " ").trim();
  return out || null;
}

export function htmlToText(html: string) {
  return decodeEntities(
    html
      .replace(/<(style|script|head)[\s\S]*?<\/\1>/gi, " ")
      .replace(/<br\s*\/?>|<\/(p|div|tr|li|h[1-6]|table)>/gi, "\n")
      .replace(/<[^>]+>/g, " "),
  );
}

/**
 * Righe a capo "visive" (PDF, email a larghezza fissa) riunite in frasi; una riga corta o che
 * finisce con punteggiatura resta un blocco a sé, così indirizzi e intestazioni non si fondono.
 */
export function paragraphs(text: string, max = 40): string[] {
  const out: string[] = [];
  let current = "";
  const push = () => {
    const t = current.replace(/\s+/g, " ").trim();
    if (t && !/preheader/i.test(t) && !/^pagina:?\s*\d+\s*\/\s*\d+/i.test(t)) out.push(t);
    current = "";
  };
  for (const raw of text.replace(PREHEADER, "").split(/\r?\n/)) {
    const line = raw.replace(/[ \t\f]+/g, " ").trim();
    if (!line) { push(); continue; }
    current += (current ? " " : "") + line;
    if (/[.:;!?]$/.test(line) || line.length < 55) push();
  }
  push();
  return out.slice(0, max);
}

// La causale del bonifico, come scritta nell'email o nell'allegato. Null se non c'è.
const CAUSALE = /\bcausale(?:\s+(?:del|di|per\s+il)\s+(?:versamento|pagamento|bonifico))?(?:\s+da\s+indicare)?\s*(?:è\s*)?[:\-–]?\s*(.*)$/i;

export function findCausale(sections: { paragraphs: string[] }[]): string | null {
  const lines = sections.flatMap((s) => s.paragraphs.flatMap((p) => p.split(/\n+/).map((l) => l.trim()).filter(Boolean)));
  for (let i = 0; i < lines.length; i++) {
    const m = CAUSALE.exec(lines[i]);
    if (!m) continue;
    let text = m[1].trim();
    if (text.length < 4) text = (lines[i + 1] || "").trim();
    text = text.replace(/\s+/g, " ").replace(/[\s.;,]+$/, "").slice(0, 140);
    if (text.length >= 4) return text;
  }
  return null;
}
