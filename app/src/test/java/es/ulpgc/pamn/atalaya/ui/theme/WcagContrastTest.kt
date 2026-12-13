package es.ulpgc.pamn.atalaya.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifica matemáticamente que todos los pares texto/fondo de la paleta retro de Atalaya
 * cumplen el contraste mínimo WCAG 2.1 AA (4,5:1) para texto normal.
 */
class WcagContrastTest {

    @Test
    fun `todos los pares de texto y fondo del tema cumplen WCAG AA 4_5 a 1`() {
        val pairs = listOf(
            "PhosphorGreen sobre TerminalBlack" to (PhosphorGreen to TerminalBlack),
            "PhosphorGreen sobre TerminalSurface" to (PhosphorGreen to TerminalSurface),
            "PhosphorGreen sobre TerminalSurfaceVariant" to (PhosphorGreen to TerminalSurfaceVariant),
            "PhosphorGreenDim sobre TerminalBlack" to (PhosphorGreenDim to TerminalBlack),
            "PhosphorGreenDim sobre TerminalSurface" to (PhosphorGreenDim to TerminalSurface),
            "PhosphorGreenDim sobre TerminalSurfaceVariant" to (PhosphorGreenDim to TerminalSurfaceVariant),
            "TerminalAmber sobre TerminalBlack" to (TerminalAmber to TerminalBlack),
            "TerminalAmber sobre TerminalSurface" to (TerminalAmber to TerminalSurface),
            "TerminalRed sobre TerminalBlack" to (TerminalRed to TerminalBlack),
            "TerminalRed sobre TerminalSurface" to (TerminalRed to TerminalSurface),
            "TerminalRed sobre TerminalSurfaceVariant" to (TerminalRed to TerminalSurfaceVariant),
            "TerminalOnPrimary sobre PhosphorGreen" to (TerminalOnPrimary to PhosphorGreen),
            "TerminalOnSecondary sobre TerminalAmber" to (TerminalOnSecondary to TerminalAmber),
            "TerminalOnError sobre TerminalRed" to (TerminalOnError to TerminalRed),
            "Texto deshabilitado (85%) sobre TerminalSurfaceVariant" to
                (blendOver(PhosphorGreenDim.copy(alpha = 0.85f), TerminalSurfaceVariant) to TerminalSurfaceVariant)
        )

        for ((label, pair) in pairs) {
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue(
                "$label tiene contraste ${"%.2f".format(ratio)}:1 (< 4.5:1)",
                ratio >= WCAG_AA_NORMAL_TEXT
            )
        }
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun blendOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha
        val inv = 1f - a
        return Color(
            red = foreground.red * a + background.red * inv,
            green = foreground.green * a + background.green * inv,
            blue = foreground.blue * a + background.blue * inv,
            alpha = 1f
        )
    }

    private companion object {
        const val WCAG_AA_NORMAL_TEXT = 4.5
    }
}
