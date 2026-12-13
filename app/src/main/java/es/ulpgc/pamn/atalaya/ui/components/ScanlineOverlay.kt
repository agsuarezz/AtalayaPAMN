package es.ulpgc.pamn.atalaya.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/**
 * Efecto opcional y muy sutil de líneas de escaneo CRT.
 * No intercepta toques, es invisible para TalkBack y se desactiva automáticamente
 * si el usuario tiene desactivadas las animaciones en los ajustes de accesibilidad de Android.
 */
@Composable
fun ScanlineOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val context = LocalContext.current
    val animationsDisabled = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    if (animationsDisabled) return

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
    ) {
        val spacingPx = 4.dp.toPx().coerceAtLeast(2f)
        val strokePx = 1.dp.toPx().coerceAtLeast(1f)
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = Color.Black.copy(alpha = 0.08f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx
            )
            y += spacingPx
        }
    }
}
