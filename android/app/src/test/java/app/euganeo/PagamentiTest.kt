package app.euganeo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PagamentiTest {
    private fun p(amount: String?, due: String?, paid: Boolean = false, label: String = "") = Entry(
        ref = "gmail~x", title = "t", sender = null, summary = null, date = null, location = null, sourceUrl = null,
        attachments = emptyList(), label = label, amount = amount,
        due = due?.let { Instant.parse("${it}T10:00:00Z") }, paid = paid, section = "da pagare",
    )

    @Test fun importiItaliani() {
        assertEquals(258.56, importoDi("€ 258,56")!!, 0.001)
        assertEquals(1234.5, importoDi("1.234,50 €")!!, 0.001)
        assertNull(importoDi("da verificare"))
    }

    @Test fun totaleTreMesi() {
        val oggi = LocalDate.parse("2026-12-13")
        val l = listOf(
            p("€ 100,00", "2027-01-10"),
            p("€ 50,50", "2026-12-01"), // già scaduto e non pagato: conta
            p("€ 70,00", "2027-06-01"), // oltre i tre mesi
            p("€ 30,00", "2027-01-15", paid = true),
            p("€ 20,00", "2027-02-01", label = "Pagamento confermato"),
            p("€ 10,00", null),
        )
        val (somma, voci, senza) = totaleTreMesi(l, oggi)
        assertEquals(150.5, somma, 0.001)
        assertEquals(2, voci)
        assertEquals(1, senza)
    }
}
