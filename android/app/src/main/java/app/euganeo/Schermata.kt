package app.euganeo

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Ogni sezione sta in una schermata sola.

/** Un blocco dell'elenco; un titolo non resta mai da solo in fondo. */
class Pezzo(val titolo: Boolean = false, val contenuto: @Composable () -> Unit)

/** Alto quanto lo schermo: lo scorrimento non muove niente, serve solo a "trascina per aggiornare". */
@Composable
fun UnaSchermata(contenuto: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val alto = maxHeight
        Column(Modifier.verticalScroll(rememberScrollState())) { Column(Modifier.fillMaxWidth().height(alto)) { contenuto() } }
    }
}

@Composable
fun VediTutto(testo: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("$testo  →", fontWeight = FontWeight.SemiBold) }
}

/** Mette in colonna solo i pezzi che stanno per intero; se ne restano fuori, in fondo compare `altro`. */
@Composable
fun QuantoBasta(pezzi: List<Pezzo>, modifier: Modifier = Modifier, spazio: Dp = 10.dp, altro: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { vincoli ->
        val distanza = spazio.roundToPx()
        val largo = Constraints(minWidth = vincoli.maxWidth, maxWidth = vincoli.maxWidth)
        fun misura(id: Any, contenuto: @Composable () -> Unit) = subcompose(id) { Column { contenuto() } }.first().measure(largo)
        val tasto = misura("prova", altro).height
        val messi = mutableListOf<androidx.compose.ui.layout.Placeable>()
        var y = 0
        for ((i, pezzo) in pezzi.withIndex()) {
            val m = misura(i, pezzo.contenuto)
            val riserva = if (i == pezzi.lastIndex) 0 else tasto + distanza
            if (y + m.height + riserva > vincoli.maxHeight) break
            messi += m
            y += m.height + distanza
        }
        var visti = messi.size
        if (visti < pezzi.size) while (visti > 0 && pezzi[visti - 1].titolo) visti--
        val fine = if (visti < pezzi.size) misura("altro", altro) else null
        layout(vincoli.maxWidth, vincoli.maxHeight) {
            var alto = 0
            messi.take(visti).forEach { it.place(0, alto); alto += it.height + distanza }
            fine?.place(0, alto)
        }
    }
}
