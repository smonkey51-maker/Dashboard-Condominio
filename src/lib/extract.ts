import { extractKeywordDue, fineGiornata } from "./deadlines";

const KEY = /(importo|totale|rata|da versare|da pagare|acconto|saldo|quota|dovut[oa]|versamento|conguaglio|bonifico)/i;
const MONEY = /(?:€|eur(?:o)?\.?)\s*(\d{1,3}(?:\.\d{3})*(?:,\d{1,2})|\d+(?:,\d{1,2}))|(\d{1,3}(?:\.\d{3})*,\d{2})\s*(?:€|euro\b)/gi;

// An amount is reported only when it is clearly the one asked for: introduced by a keyword
// (importo, rata, da versare...), or the only distinct amount in the text.
export function pickAmount(text: string): { amount: string | null; ambiguous: boolean } {
  const found: { value: string; index: number }[] = [];
  for (const m of text.matchAll(MONEY)) {
    const raw = m[1] ?? m[2];
    const [int, dec = "00"] = raw.split(",");
    found.push({ value: `€ ${int},${dec.padEnd(2, "0")}`, index: m.index ?? 0 });
  }
  if (!found.length) return { amount: null, ambiguous: false };
  const keyed = found.find((f) => KEY.test(text.slice(Math.max(0, f.index - 70), f.index)));
  if (keyed) return { amount: keyed.value, ambiguous: false };
  if (new Set(found.map((f) => f.value)).size === 1) return { amount: found[0].value, ambiguous: false };
  return { amount: null, ambiguous: true };
}

// La «situazione contabile» dell'amministratore: una tabella senza €, con una riga per rata
// (numero, scadenza, preventivo, da versare, versato). Si segnalano tutte le rate non ancora coperte.
export type Rata = { numero: number; amount: string; due: string };
export function rateAperte(text: string): Rata[] {
  if (!/situazione contabile/i.test(text)) return [];
  const cifra = String.raw`(-?\d{1,3}(?:\.\d{3})*,\d{2})`;
  const riga = new RegExp(String.raw`^\s*(\d{1,2})\s+(\d{2})-(\d{2})-(\d{4})\s+${cifra}\s+${cifra}(?:\s+${cifra})?`, "gm");
  const numero = (s = "0") => Number(s.replace(/\./g, "").replace(",", "."));
  const aperte: Rata[] = [];
  for (const [, n, giorno, mese, anno, , daVersare, versato] of text.matchAll(riga)) {
    const resto = Math.round((numero(daVersare) - numero(versato)) * 100) / 100;
    if (resto > 0) aperte.push({ numero: +n, amount: `€ ${resto.toFixed(2).replace(".", ",")}`, due: fineGiornata(+anno, +mese - 1, +giorno).toISOString() });
  }
  return aperte;
}

export type Extracted = {
  rate?: Rata[];                 // le rate aperte della tabella: valgono più di oggetto e anteprima
  amount: string | null;
  due: string | null;            // ISO date
  source: "testo email" | "allegato" | null;
  ambiguous?: boolean;           // several different amounts and none clearly the right one
  checked_at: string;
};

export function extractFromTexts(sources: { label: "testo email" | "allegato"; text: string }[], sentAtIso: string): Extracted {
  let amount: string | null = null;
  let due: Date | null = null;
  let source: Extracted["source"] = null;
  let ambiguous = false;
  for (const s of sources) {
    const rate = rateAperte(s.text);
    if (rate.length) return { amount: rate[0].amount, due: rate[0].due, source: s.label, rate, checked_at: new Date().toISOString() };
  }
  for (const s of sources) {
    const a = pickAmount(s.text);
    if (!amount && a.amount) { amount = a.amount; source = s.label; }
    if (!a.amount && a.ambiguous) ambiguous = true;
    if (!due) due = extractKeywordDue(s.text, sentAtIso);
  }
  return { amount, due: due ? due.toISOString() : null, source, ambiguous: !amount && ambiguous ? true : undefined, checked_at: new Date().toISOString() };
}
