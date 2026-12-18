package app.euganeo

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Ultima scadenza o assemblea nota, tenuta sul telefono per il widget. */
object Prossima {
    data class Dato(val tipo: String, val titolo: String, val importo: String?, val quando: Long?)

    private fun sp(ctx: Context) = ctx.getSharedPreferences("euganeo_widget", Context.MODE_PRIVATE)

    fun salva(ctx: Context, d: Dashboard) {
        val n = d.next
        sp(ctx).edit().apply {
            if (n == null) clear() else {
                putString("tipo", n.kind).putString("titolo", n.title).putString("importo", n.amount)
                putLong("quando", n.`when`?.toEpochMilli() ?: -1L)
            }
        }.apply()
    }

    fun leggi(ctx: Context): Dato? {
        val p = sp(ctx)
        val titolo = p.getString("titolo", null) ?: return null
        return Dato(p.getString("tipo", "payment") ?: "payment", titolo, p.getString("importo", null), p.getLong("quando", -1L).takeIf { it >= 0 })
    }
}

class EuganeoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dato = Prossima.leggi(context)
        provideContent { Contenuto(dato) }
    }
}

class EuganeoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EuganeoWidget()
}

@Composable
private fun Contenuto(dato: Prossima.Dato?) {
    val fondo = ColorProvider(day = Color(0xFFFFFCF8), night = Color(0xFF15201C))
    val testo = ColorProvider(day = Color(0xFF1E2B26), night = Color(0xFFE6ECE8))
    val tenue = ColorProvider(day = Color(0xFF5B6F66), night = Color(0xFF9DB0A6))
    val primario = ColorProvider(day = Color(0xFF18372F), night = Color(0xFFA9D3BF))
    val urgente = ColorProvider(day = Color(0xFF8F4F34), night = Color(0xFFE2A184))
    Column(
        GlanceModifier.fillMaxSize().background(fondo).cornerRadius(24.dp).padding(16.dp).clickable(actionStartActivity(android.content.Intent(LocalContext.current, MainActivity::class.java))),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        if (dato == null) {
            Text("Euganeo Casa", style = TextStyle(color = tenue, fontSize = 13.sp))
            Text("Nessuna azione in sospeso", style = TextStyle(color = testo, fontSize = 17.sp, fontWeight = FontWeight.Bold))
            return@Column
        }
        val giorni = dato.quando?.let { ChronoUnit.DAYS.between(LocalDate.now(ZoneId.of("Europe/Rome")), java.time.Instant.ofEpochMilli(it).atZone(ZoneId.of("Europe/Rome")).toLocalDate()) }
        val tra = when {
            giorni == null -> null
            giorni < 0 -> "scaduta"
            giorni == 0L -> "oggi"
            giorni == 1L -> "domani"
            else -> "tra $giorni giorni"
        }
        Text(if (dato.tipo == "payment") "Prossima scadenza" else "Prossima assemblea", style = TextStyle(color = tenue, fontSize = 13.sp))
        Text(dato.titolo, maxLines = 2, style = TextStyle(color = testo, fontSize = 16.sp, fontWeight = FontWeight.Bold))
        if (dato.importo != null) Text(dato.importo, style = TextStyle(color = primario, fontSize = 28.sp, fontWeight = FontWeight.Bold))
        if (tra != null) Text(tra, style = TextStyle(color = if (giorni != null && giorni <= 2) urgente else tenue, fontSize = 15.sp, fontWeight = FontWeight.Medium))
    }
}
