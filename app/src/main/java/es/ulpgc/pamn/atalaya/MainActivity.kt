package es.ulpgc.pamn.atalaya

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import es.ulpgc.pamn.atalaya.ui.components.ScanlineOverlay
import es.ulpgc.pamn.atalaya.ui.navigation.AtalayaNavGraph
import es.ulpgc.pamn.atalaya.ui.navigation.VaultAutoLockViewModel
import es.ulpgc.pamn.atalaya.ui.theme.AtalayaTheme
import es.ulpgc.pamn.atalaya.ui.theme.TerminalBlack

/**
 * Actividad única de Atalaya. Activa `FLAG_SECURE` desde el arranque para impedir
 * capturas de pantalla y ocultar el contenido en la vista de aplicaciones recientes.
 * Extiende [FragmentActivity] para compatibilidad con `BiometricPrompt` en API 26+.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val autoLockViewModel: VaultAutoLockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        val darkBarStyle = SystemBarStyle.dark(TerminalBlack.toArgb())
        enableEdgeToEdge(
            statusBarStyle = darkBarStyle,
            navigationBarStyle = darkBarStyle
        )
        setContent {
            val scanlinesEnabled by autoLockViewModel.scanlinesEnabled.collectAsStateWithLifecycle()
            AtalayaTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    AtalayaNavGraph(
                        isVaultUnlocked = autoLockViewModel.isUnlocked,
                        onPrepareExternalPicker = autoLockViewModel::suspendLockForSystemPicker
                    )
                    ScanlineOverlay(enabled = scanlinesEnabled)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        autoLockViewModel.onForeground()
    }

    override fun onStop() {
        if (!isChangingConfigurations) autoLockViewModel.onBackground()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) autoLockViewModel.onWindowFocused()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        autoLockViewModel.onUserInteraction()
    }
}
