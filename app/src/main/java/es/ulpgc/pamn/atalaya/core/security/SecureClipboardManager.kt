package es.ulpgc.pamn.atalaya.core.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import java.util.UUID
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

    fun clearPendingSensitiveClip()

    companion object {
        const val DEFAULT_AUTO_CLEAR_DELAY_MILLIS = 30_000L
    }
}

/** Abstracción mínima del portapapeles de Android para permitir tests unitarios deterministas. */
interface ClipboardBackend {
    fun writeClip(label: String, text: String, sensitiveToken: String? = null)
    fun readSensitiveToken(): String?
    fun clearClip()
}

/** Implementación de [ClipboardBackend] sobre el [ClipboardManager] del sistema Android. */
@Singleton
class AndroidClipboardBackend @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ClipboardBackend {

    private val clipboardManager: ClipboardManager?
        get() = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    override fun writeClip(label: String, text: String, sensitiveToken: String?) {
        val manager = clipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        if (sensitiveToken != null) {
            val extras = PersistableBundle().apply {
                val extraKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    EXTRA_IS_SENSITIVE_COMPAT
                }
                putBoolean(extraKey, true)
                putString(ATALAYA_CLIP_TOKEN, sensitiveToken)
            }
            clip.description.extras = extras
        }
        manager.setPrimaryClip(clip)
    }

    override fun readSensitiveToken(): String? =
        clipboardManager?.primaryClipDescription?.extras?.getString(ATALAYA_CLIP_TOKEN)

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
        const val ATALAYA_CLIP_TOKEN = "es.ulpgc.pamn.atalaya.clip_token"
    }
}

/**
 * Implementación de [SecureClipboardManager] que programa la limpieza automática a los 30 s
 * identificando el clip mediante sus metadatos. La limpieza pendiente se reintenta
 * cuando Atalaya recupera el foco si Android restringió el acceso al portapapeles.
 */
@Singleton
class DefaultSecureClipboardManager @Inject constructor(
    private val backend: ClipboardBackend,
    dispatchers: DispatcherProvider
) : SecureClipboardManager {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    private val lockObj = Any()
    private var clearJob: Job? = null
    private var sensitiveToken: String? = null
    private var clearPending = false

    override fun copySensitive(label: String, text: String, autoClearDelayMillis: Long) {
        require(autoClearDelayMillis > 0L) { "El retardo de limpieza debe ser positivo" }
        val token = UUID.randomUUID().toString()
        synchronized(lockObj) {
            backend.writeClip(label = label, text = text, sensitiveToken = token)
            clearJob?.cancel()
            sensitiveToken = token
            clearPending = false
            clearJob = scope.launch {
                delay(autoClearDelayMillis)
                synchronized(lockObj) {
                    if (sensitiveToken == token) {
                        clearJob = null
                        clearPending = true
                        clearOwnedClip()
                    }
                }
            }
        }
    }

    override fun copyPlain(label: String, text: String) {
        synchronized(lockObj) {
            clearJob?.cancel()
            clearJob = null
            sensitiveToken = null
            clearPending = false
            backend.writeClip(label = label, text = text)
        }
    }

    override fun clearClipboard() {
        synchronized(lockObj) {
            clearJob?.cancel()
            clearJob = null
            clearPending = sensitiveToken != null
            clearOwnedClip()
        }
    }

    override fun clearPendingSensitiveClip() {
        synchronized(lockObj) {
            clearOwnedClip()
        }
    }

    private fun clearOwnedClip() {
        if (!clearPending) return
        val currentToken = backend.readSensitiveToken() ?: return
        if (currentToken == sensitiveToken) backend.clearClip()
        sensitiveToken = null
        clearPending = false
    }
}
