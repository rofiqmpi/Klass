package com.mpi.klass

import java.security.SecureRandom

actual fun generateRandomSaltHex(byteCount: Int): String {
    val bytes = ByteArray(byteCount.coerceAtLeast(16))
    SecureRandom().nextBytes(bytes)
    return PasswordCrypto.bytesToHex(bytes)
}
