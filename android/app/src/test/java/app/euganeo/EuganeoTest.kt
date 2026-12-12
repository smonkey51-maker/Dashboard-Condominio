package app.euganeo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EuganeoTest {
    @Test fun `il numero di build sta nel nome dell'APK`() {
        assertEquals(16L, Updater.buildOf("Euganeo-16.apk"))
        assertNull(Updater.buildOf("Altro-16.apk"))
        assertNull(Updater.buildOf("Euganeo-16.apk.zip"))
    }

    @Test fun `l'indirizzo del sito si normalizza`() {
        assertEquals("https://casa.vercel.app", Api.normalizeSite(" casa.vercel.app/ "))
        assertEquals("https://casa.vercel.app", Api.normalizeSite("https://casa.vercel.app/login"))
        assertNull(Api.normalizeSite("casa"))
        assertNull(Api.normalizeSite(""))
    }

    @Test fun `la sfida è l'impronta SHA-256 del verifier`() {
        val v = Api.newVerifier()
        assertEquals(64, v.length)
        assertEquals(64, Api.challengeOf(v).length)
        // Vettore noto: sha256("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Api.challengeOf("abc"))
    }

    @Test fun `le date accettano istanti e giorni interi`() {
        assertNotNull(parseInstant("2026-12-20T09:00:00.000Z"))
        assertNotNull(parseInstant("2026-12-20"))
        assertNull(parseInstant(null))
        assertNull(parseInstant("boh"))
    }

    @Test fun `il JSON della dashboard si legge`() {
        val d = parseDashboard(
            """{"user":"Nicolò","connected":true,"iban":"IT00","lastRun":{"syncedAt":"2026-12-12T06:00:00.000Z","ok":true,"error":null,"needsReconnect":false},
            "next":{"kind":"payment","ref":"gmail~1","title":"Rata 3","amount":"€ 120,00","when":"2026-12-31T00:00:00.000Z","hasTime":false,"location":null,"progress":40},
            "payments":[{"ref":"gmail~1","sender":null,"summary":"Testo","date":"2026-12-01T00:00:00.000Z","location":null,"sourceUrl":null,"attachments":[{"index":0,"filename":"rata.pdf","mime":"application/pdf","size":10}],"title":"Rata 3","amount":"€ 120,00","due":"2026-12-31T00:00:00.000Z","status":"futura","statusLabel":"Scadenza futura","section":"arrivo","rata":true}],
            "meetings":[{"ref":"calendar~2","title":"Assemblea","date":"2027-01-10T18:00:00.000Z","when":"2027-01-10T18:00:00.000Z","whenKnown":true,"hasTime":true,"past":false,"location":"Sala","attachments":[]}],
            "communications":[],"documents":[]}"""
        )
        assertEquals("Rata 3", d.next?.title)
        assertEquals(40, d.next?.progress)
        assertEquals("Scadenza futura", d.payments.single().label)
        assertEquals("rata.pdf", d.payments.single().attachments.single().filename)
        assertTrue(d.meetings.single().hasTime)
        assertTrue(d.communications.isEmpty())
    }
}
