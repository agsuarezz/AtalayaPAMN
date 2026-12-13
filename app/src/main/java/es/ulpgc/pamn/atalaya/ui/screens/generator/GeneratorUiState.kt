package es.ulpgc.pamn.atalaya.ui.screens.generator

import es.ulpgc.pamn.atalaya.domain.model.GeneratedPassword
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import es.ulpgc.pamn.atalaya.ui.state.UiState

/** Opciones de consola y resultado de la última generación en memoria. */
data class GeneratorUiState(
    val options: PasswordGeneratorOptions = PasswordGeneratorOptions(),
    val result: UiState<GeneratedPassword>? = null,
    val isCopied: Boolean = false
)
