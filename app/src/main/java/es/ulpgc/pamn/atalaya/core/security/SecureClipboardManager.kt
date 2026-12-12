package es.ulpgc.pamn.atalaya.core.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Contrato del portapapeles seguro con marcado sensible y borrado diferido. */
interface SecureClipboardManager {
    fun copySensitive(
        label: String,
        text: String,
        autoClearDelayMillis: Long = DEFAULT_AUTO_CLEAR_DELAY_MILLIS
    )

    fun copyPlain(label: String, text: String)

    fun clearClipboard()

    companion object {
        const val DEFAULT_AUTO_CLEAR_DELAY_MILLIS = 30_000L
    }
}

/** Abstracción mínima del portapapeles de Android para permitir tests unitarios deterministas. */
interface ClipboardBackend {
    fun writeClip(label: String, text: String, sensitive: Boolean)
    fun readCurrentText(): String?
    fun clearClip()
}

/** Implementación de [ClipboardBackend] sobre el [ClipboardManager] del sistema Android. */
@Singleton
class AndroidClipboardBackend @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ClipboardBackend {

    private val clipboardManager: ClipboardManager?
        get() = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    override fun writeClip(label: String, text: String, sensitive: Boolean) {
        val manager = clipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        if (sensitive) {
            val extras = PersistableBundle().apply {
                val extraKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    EXTRA_IS_SENSITIVE_COMPAT
                }
                putBoolean(extraKey, true)
            }
            clip.description.extras = extras
        }
        manager.setPrimaryClip(clip)
    }

    override fun readCurrentText(): String? {
        val manager = clipboardManager ?: return null
        val clip = manager.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).text?.toString()
    }

    override fun clearClip() {
        val manager = clipboardManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.clearPrimaryClip()
        } else {
            manager.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    private companion object {
        const val EXTRA_IS_SENSITIVE_COMPAT = "android.content.extra.IS_SENSITIVE"
    }
}

/**
 * Implementación de [SecureClipboardManager] que programa la limpieza automática a los 30 s
 * comprobando que el contenido actual siga siendo el secreto copiado para no sobrescribir
 * copias posteriores del usuario.
 */
@Singleton
class DefaultSecureClipboardManager @Inject constructor(
    private val backend: ClipboardBackend,
    dispatchers: DispatcherProvider
) : SecureClipboardManager {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    private val lockObj = Any()
    private var clearJob: Job? = null
    private var lastSensitiveText: String? = null

    override fun copySensitive(label: String, text: String, autoClearDelayMillis: Long) {
        require(autoClearDelayMillis > 0L) { "El retardo de limpieza debe ser positivo" }
        backend.writeClip(label = label, text = text, sensitive = true)
        synchronized(lockObj) {
            clearJob?.cancel()
            lastSensitiveText = text
            clearJob = scope.launch {
                delay(autoClearDelayMillis)
                clearIfUnchanged(text)
            }
        }
    }

    override fun copyPlain(label: String, text: String) {
        synchronized(lockObj) {
            clearJob?.cancel()
            clearJob = null
            lastSensitiveText = null
        }
        backend.writeClip(label = label, text = text, sensitive = false)
    }

    override fun clearClipboard() {
        synchronized(lockObj) {
            clearJob?.cancel()
            clearJob = null
            lastSensitiveText = null
        }
        backend.clearClip()
    }

    private fun clearIfUnchanged(expectedSecret: String) {
        val shouldClear = synchronized(lockObj) {
            if (lastSensitiveText != expectedSecret) {
                false
            } else {
                val current = backend.readCurrentText()
                val matches = current == null || current == expectedSecret
                lastSensitiveText = null
                clearJob = null
                matches
            }
        }
        if (shouldClear) {
            backend.clearClip()
        }
    }
}
