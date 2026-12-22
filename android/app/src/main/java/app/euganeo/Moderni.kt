package app.euganeo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Ingresso a cascata: ogni elemento sale e appare con un piccolo ritardo in più del precedente. */
@Composable
fun Modifier.entra(indice: Int): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(indice * 60L)
        p.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }
    return this.alpha(p.value.coerceIn(0f, 1f)).graphicsLayer { translationY = (1f - p.value) * 24.dp.toPx() }
}

/** Barra a tacche: dice a colpo d'occhio quanto del tempo verso la scadenza è già passato. */
@Composable
fun TacchePercorso(valore: Float, colore: androidx.compose.ui.graphics.Color, spento: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier, tacche: Int = 24) {
    val v = valore.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(14.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(v, 0f..1f) }) {
        val spazio = 3.dp.toPx()
        val larghezza = (size.width - spazio * (tacche - 1)) / tacche
        val accese = (v * tacche + 0.0001f).toInt()
        for (i in 0 until tacche) {
            drawRoundRect(
                color = if (i < accese) colore else spento,
                topLeft = Offset(i * (larghezza + spazio), 0f),
                size = Size(larghezza, size.height),
                cornerRadius = CornerRadius(larghezza / 2f, larghezza / 2f),
            )
        }
    }
}
