package app.euganeo

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val fmtData = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN)

private fun dataNovita(iso: String): String = runCatching { LocalDate.parse(iso).format(fmtData) }.getOrDefault(iso)

/** Elenco delle build pubblicate con la nota di cosa è cambiato, letto dal sito alla prima apertura. */
@Composable
fun NovitaSection(site: String) {
    var aperta by remember { mutableStateOf(false) }
    var elenco by remember { mutableStateOf<List<Novita>?>(null) }
    var errore by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(aperta) {
        if (aperta && elenco == null) {
            runCatching { withContext(Dispatchers.IO) { Updater.novita(site) } }
                .onSuccess { elenco = it; errore = null }
                .onFailure { errore = it.motivo("Non riesco a leggere le novità") }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ aperta = !aperta }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
            Text(if (aperta) "Nascondi le novità" else "Novità delle versioni", color = Palette.Primary)
        }
        if (aperta) {
            errore?.let { Text(it, color = Palette.Muted, fontSize = 14.sp) }
            val lista = elenco
            if (lista == null && errore == null) Text("Carico…", color = Palette.Muted, fontSize = 14.sp)
            if (lista != null && lista.isEmpty()) Text("Le note compaiono dalla prossima build.", color = Palette.Muted, fontSize = 14.sp)
            lista?.forEach { n ->
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text("Build ${n.build} · ${dataNovita(n.data)}", color = Palette.Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (n.testo.isNotBlank()) Text(n.testo, color = Palette.Ink, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
        }
    }
}
