package app.euganeo

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing

/**
 * Ingresso a cascata come in SELF, solo la prima volta: tornando sulla sezione non si ripete sopra lo scorrimento.
 * Il valore si legge dentro graphicsLayer, così l'animazione non ricompone né rimisura nulla.
 */
@Composable
fun Modifier.entra(indice: Int): Modifier {
    var fatto by rememberSaveable { mutableStateOf(false) }
    val p = remember { Animatable(if (fatto) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (fatto) return@LaunchedEffect
        delay(minOf(indice * 60L, 300L))
        fatto = true
        p.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 180f))
    }
    return graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 40.dp.toPx()
        scaleX = 0.96f + 0.04f * v
        scaleY = scaleX
    }
}

/** Anello dell'attesa: si chiude man mano che la data si avvicina, con i giorni che mancano al centro. */
@Composable
fun AnelloScadenza(valore: Float, giorni: Long, colore: Color, spento: Color, testo: Color, modifier: Modifier = Modifier) {
    val pieno = remember { Animatable(0f) }
    LaunchedEffect(valore) { pieno.animateTo(valore.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing)) }
    val detto = if (giorni < 0) "Scaduta" else if (giorni == 0L) "Oggi" else if (giorni == 1L) "Domani" else "Tra $giorni giorni"
    Box(modifier.size(84.dp).clearAndSetSemantics { contentDescription = detto }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val spessore = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
            val bordo = spessore.width / 2
            val lato = Size(size.width - spessore.width, size.height - spessore.width)
            drawArc(spento, 0f, 360f, false, Offset(bordo, bordo), lato, style = spessore)
            drawArc(colore, -90f, 360f * pieno.value, false, Offset(bordo, bordo), lato, style = spessore)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (giorni < 0) "!" else if (giorni == 0L) "oggi" else "$giorni", fontSize = if (giorni == 0L) 18.sp else 24.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, color = testo)
            if (giorni > 0) Text(if (giorni == 1L) "giorno" else "giorni", fontSize = 11.sp, lineHeight = 13.sp, color = testo)
        }
    }
}

/** Una manciata di coriandoli, una volta sola ogni volta che [volta] cambia. Con le animazioni spente non si vede. */
@Composable
fun Coriandoli(volta: Int, colori: List<Color>, modifier: Modifier = Modifier) {
    if (volta == 0) return
    val tempo = remember(volta) { Animatable(0f) }
    LaunchedEffect(volta) { tempo.animateTo(1f, tween(1600, easing = LinearEasing)) }
    val pezzi = remember(volta) {
        val caso = Random(volta)
        List(90) { floatArrayOf(caso.nextFloat() * 2f - 1f, 0.5f + caso.nextFloat(), caso.nextFloat() * 720f, caso.nextFloat()) }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = tempo.value
        if (t >= 1f) return@Canvas
        pezzi.forEachIndexed { i, (lato, spinta, giro, scarto) ->
            val x = size.width / 2 + lato * size.width * 0.6f * t
            val y = size.height * 0.4f - spinta * size.height * 0.5f * t + size.height * 0.9f * t * t
            rotate(giro * t, Offset(x, y)) {
                drawRect(colori[i % colori.size], Offset(x, y), Size(7.dp.toPx() + scarto * 5.dp.toPx(), 5.dp.toPx()), alpha = 1f - t * t)
            }
        }
    }
}
