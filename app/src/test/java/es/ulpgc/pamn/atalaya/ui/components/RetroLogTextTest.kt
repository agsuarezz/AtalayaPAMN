package es.ulpgc.pamn.atalaya.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class RetroLogTextTest {

    @Test
    fun `stripTerminalPrefix elimina adornos de consola para TalkBack`() {
        assertEquals(
            "Bóveda desbloqueada",
            stripTerminalPrefix("[OK] Bóveda desbloqueada")
        )
        assertEquals(
            "Consultando Have I Been Pwned…",
            stripTerminalPrefix("[INFO] Consultando Have I Been Pwned…")
        )
        assertEquals(
            "Contraseña maestra incorrecta.",
            stripTerminalPrefix("[ERROR] Contraseña maestra incorrecta.")
        )
        assertEquals(
            "Contraseña comprometida",
            stripTerminalPrefix("[AVISO] Contraseña comprometida")
        )
        assertEquals(
            "Mensaje normal sin prefijo",
            stripTerminalPrefix("Mensaje normal sin prefijo")
        )
    }
}
