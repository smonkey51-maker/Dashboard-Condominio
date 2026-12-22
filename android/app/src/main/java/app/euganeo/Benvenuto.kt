package app.euganeo

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Prima dell'accesso: la testata col palazzo e, sotto, un solo passo da fare. */
@Composable
fun Benvenuto(testo: String, comandi: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Background).verticalScroll(rememberScrollState()).imePadding()) {
        Box(Modifier.fillMaxWidth().background(Palette.Band)) {
            Image(painterResource(R.drawable.header), null, Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp), contentScale = ContentScale.FillWidth)
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Euganeo Casa", fontSize = 34.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, color = Palette.Primary)
            Text(testo, fontSize = 16.sp, lineHeight = 23.sp, color = Palette.Ink, textAlign = TextAlign.Center)
            comandi()
        }
    }
}
