package app.euganeo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PuliziaTest {
    @Test fun titoli() {
        assertEquals("CONDOMINIO Euganeo", pulisciTitolo("CONDMINIO  Euganeo --"))
        assertEquals("Convocazione assemblea e invio elaborati", pulisciTitolo("Convocazione assemblea a invio elaborati"))
    }

    @Test fun prefissi() {
        assertEquals("Trasmissione documenti", pulisciTitolo("CONDMINIO EUGANEO - Trasmissione documenti"))
        assertEquals("Verbale", pulisciTitolo("Re: Fwd: verbale"))
    }

    @Test fun dataNelTitolo() {
        assertEquals(LocalDate.of(2026, 2, 11), dataNelTitolo("Prossima assemblea del 11-02-2026"))
        assertEquals(null, dataNelTitolo("Assemblea del 31-02-2026"))
    }
}
