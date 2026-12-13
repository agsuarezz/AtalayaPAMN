package es.ulpgc.pamn.atalaya.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle

private val TERMINAL_LOG_PREFIX_REGEX = Regex("^\\[(OK|INFO|ERROR|AVISO)]\\s*", RegexOption.IGNORE_CASE)

/**
 * Elimina los prefijos decorativos de consola (`[OK]`, `[INFO]`, `[ERROR]`, `[AVISO]`)
 * para que TalkBack lea mensajes naturales sin deletrear corchetes.
 */
fun stripTerminalPrefix(text: String): String =
    text.replaceFirst(TERMINAL_LOG_PREFIX_REGEX, "").trimStart()

/**
 * Texto en formato log retro que muestra visualmente el prefijo de terminal pero
 * expone a TalkBack una descripción limpia sin símbolos decorativos.
 */
@Composable
fun RetroLogText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    isLiveRegion: Boolean = false
) {
    val spokenText = stripTerminalPrefix(text)
    Text(
        text = text,
        color = color,
        style = style,
        modifier = modifier.semantics {
            contentDescription = spokenText
            if (isLiveRegion) {
                liveRegion = LiveRegionMode.Polite
            }
        }
    )
}
