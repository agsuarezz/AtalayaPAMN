package es.ulpgc.pamn.atalaya.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Efecto estático y tenue, sin elementos adicionales en el árbol de accesibilidad. */
fun Modifier.retroScanlines(color: Color): Modifier = drawWithCache {
    val gap = 6.dp.toPx()
    val pattern = Path()
    var y = gap
    while (y < size.height) {
        pattern.moveTo(0f, y)
        pattern.lineTo(size.width, y)
        y += gap
    }
    onDrawWithContent {
        drawContent()
        drawPath(path = pattern, color = color.copy(alpha = 0.06f), style = Stroke(width = 1.dp.toPx()))
    }
}
