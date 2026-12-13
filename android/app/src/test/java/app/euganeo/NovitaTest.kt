package app.euganeo

import org.junit.Assert.assertEquals
import org.junit.Test

class NovitaTest {
    @Test fun leggeLeNoteDallaPiuRecente() {
        val l = Updater.parseNovita("""[{"build":3,"data":"2026-12-10","testo":"Filtro solo da pagare"},{"build":5,"data":"2026-12-13","testo":"Copia causale"}]""")
        assertEquals(listOf(5L, 3L), l.map { it.build })
        assertEquals("Copia causale", l[0].testo)
    }
}
