package app.euganeo

import java.time.LocalDate

// I dati arrivano da email: prima di mostrarli si sistemano titoli, date impossibili e doppioni.

fun pulisciTitolo(t: String): String = t
    // Prefissi da oggetto dell'email: risposte, inoltri e il nome del condominio, che qui è sempre quello.
    .replace(Regex("""^\s*((re|r|fwd|fw|i)\s*:\s*)+""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""^\s*cond(o)?minio\s+euganeo\s*[-–—:|]\s*(?=.*[\p{L}\p{N}])""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""\bCONDMINIO\b""", RegexOption.IGNORE_CASE), "CONDOMINIO")
    .replace(Regex("""\bassemblea a invio\b""", RegexOption.IGNORE_CASE), "assemblea e invio")
    .replace(Regex("""\s*[-–—]+\s*$"""), "")
    .replace(Regex("""\s{2,}"""), " ")
    .trim().removeSurrounding("\"").removeSurrounding("'").trim()
    .replaceFirstChar { it.uppercase() }

/** La data scritta nel titolo ("assemblea del 11-02-2026"), se c'è ed è una data vera. */
fun dataNelTitolo(t: String): LocalDate? {
    val m = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})\b""").find(t) ?: return null
    val (g, mese, anno) = m.destructured
    return runCatching { LocalDate.of(anno.toInt(), mese.toInt(), g.toInt()) }.getOrNull()
}

private fun giorno(e: Entry) = e.date?.atZone(TZ)?.toLocalDate()

/** Titolo pulito; una data fuori da ogni logica (prima del 2020 o oltre due anni) diventa "da verificare". */
fun pulisci(e: Entry, oggi: LocalDate): Entry {
    val anno = e.due?.atZone(TZ)?.year
    val impossibile = anno != null && (anno < 2020 || anno > oggi.year + 2)
    return e.copy(
        title = pulisciTitolo(e.title),
        due = if (impossibile) null else e.due,
        hasTime = e.hasTime && !impossibile,
        whenKnown = e.whenKnown && !impossibile,
    )
}

/** Un'assemblea senza data certa è passata se lo dice il titolo, o se la convocazione ha più di due mesi. */
fun pulisciAssemblea(e: Entry, oggi: LocalDate): Entry {
    val p = pulisci(e, oggi)
    if (p.past || (p.whenKnown && p.due != null)) return p
    val scritta = dataNelTitolo(p.title)
    val passata = if (scritta != null) scritta.isBefore(oggi) else giorno(p)?.isBefore(oggi.minusDays(60)) == true
    return p.copy(past = passata)
}

/** Stesso titolo, stesso giorno e stessi allegati: è la stessa cosa arrivata due volte. */
fun senzaDoppioni(voci: List<Entry>): List<Entry> =
    voci.distinctBy { e -> Triple(e.title.lowercase(), giorno(e), e.attachments.map { it.filename to it.size }.toSet()) }
