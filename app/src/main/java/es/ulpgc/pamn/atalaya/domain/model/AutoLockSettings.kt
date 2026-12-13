package es.ulpgc.pamn.atalaya.domain.model

enum class AutoLockTrigger {
    SHAKE,
    FACE_DOWN,
    POCKET
}

enum class InactivityTimeout(val seconds: Int) {
    THIRTY_SECONDS(30),
    ONE_MINUTE(60),
    TWO_MINUTES(120),
    FIVE_MINUTES(300)
}

/** Preferencias locales de autobloqueo y apariencia retro. Los gestos y scanlines empiezan desactivados. */
data class AutoLockSettings(
    val enabledTriggers: Set<AutoLockTrigger> = emptySet(),
    val inactivityTimeout: InactivityTimeout = InactivityTimeout.TWO_MINUTES,
    val scanlinesEnabled: Boolean = false
)
