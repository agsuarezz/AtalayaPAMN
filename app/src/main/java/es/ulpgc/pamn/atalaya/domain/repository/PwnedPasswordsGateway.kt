package es.ulpgc.pamn.atalaya.domain.repository

import java.io.IOException

interface PwnedPasswordsGateway {
    suspend fun getRange(prefix: String): String
}

class InvalidPwnedRangeException : IOException()
