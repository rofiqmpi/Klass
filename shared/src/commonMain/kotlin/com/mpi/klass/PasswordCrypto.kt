package com.mpi.klass

expect fun generateRandomSaltHex(byteCount: Int = 16): String

object PasswordCrypto {
    const val ALGO_PBKDF2_SHA256 = "PBKDF2-SHA256-10000"
    const val DEFAULT_ITERATIONS = 10_000

    private val SHA256_K = intArrayOf(
        0x428a2f98, 0x71374491, 0xb5c0fbcf.toInt(), 0xe9b5dba5.toInt(),
        0x3956c25b, 0x59f111f1, 0x923f82a4.toInt(), 0xab1c5ed5.toInt(),
        0xd807aa98.toInt(), 0x12835b01, 0x243185be, 0x550c7dc3,
        0x72be5d74, 0x80deb1fe.toInt(), 0x9bdc06a7.toInt(), 0xc19bf174.toInt(),
        0xe49b69c1.toInt(), 0xefbe4786.toInt(), 0x0fc19dc6, 0x240ca1cc,
        0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
        0x983e5152.toInt(), 0xa831c66d.toInt(), 0xb00327c8.toInt(), 0xbf597fc7.toInt(),
        0xc6e00bf3.toInt(), 0xd5a79147.toInt(), 0x06ca6351, 0x14292967,
        0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13,
        0x650a7354, 0x766a0abb, 0x81c2c92e.toInt(), 0x92722c85.toInt(),
        0xa2bfe8a1.toInt(), 0xa81a664b.toInt(), 0xc24b8b70.toInt(), 0xc76c51a3.toInt(),
        0xd192e819.toInt(), 0xd6990624.toInt(), 0xf40e3585.toInt(), 0x106aa070,
        0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5,
        0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, 0x84c87814.toInt(), 0x8cc70208.toInt(),
        0x90befffa.toInt(), 0xa4506ceb.toInt(), 0xbef9a3f7.toInt(), 0xc67178f2.toInt(),
    )

    fun sha256(data: ByteArray): ByteArray {
        val bitLen = data.size.toLong() * 8L
        val zeroPadLen = ((55 - data.size) % 64 + 64) % 64
        val padded = ByteArray(data.size + 1 + zeroPadLen + 8)
        data.copyInto(padded, 0)
        padded[data.size] = 0x80.toByte()
        for (i in 0 until 8) {
            padded[padded.size - 1 - i] = ((bitLen ushr (i * 8)) and 0xFFL).toByte()
        }

        var h0 = 0x6a09e667
        var h1 = 0xbb67ae85.toInt()
        var h2 = 0x3c6ef372
        var h3 = 0xa54ff53a.toInt()
        var h4 = 0x510e527f
        var h5 = 0x9b05688c.toInt()
        var h6 = 0x1f83d9ab
        var h7 = 0x5be0cd19

        val w = IntArray(64)
        var offset = 0
        while (offset < padded.size) {
            for (i in 0 until 16) {
                val idx = offset + i * 4
                w[i] = ((padded[idx].toInt() and 0xFF) shl 24) or
                    ((padded[idx + 1].toInt() and 0xFF) shl 16) or
                    ((padded[idx + 2].toInt() and 0xFF) shl 8) or
                    (padded[idx + 3].toInt() and 0xFF)
            }
            for (i in 16 until 64) {
                val s0 = w[i - 15].rotateRight(7) xor w[i - 15].rotateRight(18) xor (w[i - 15] ushr 3)
                val s1 = w[i - 2].rotateRight(17) xor w[i - 2].rotateRight(19) xor (w[i - 2] ushr 10)
                w[i] = w[i - 16] + s0 + w[i - 7] + s1
            }

            var a = h0
            var b = h1
            var c = h2
            var d = h3
            var e = h4
            var f = h5
            var g = h6
            var h = h7

            for (i in 0 until 64) {
                val s1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
                val ch = (e and f) xor (e.inv() and g)
                val temp1 = h + s1 + ch + SHA256_K[i] + w[i]
                val s0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
                val maj = (a and b) xor (a and c) xor (b and c)
                val temp2 = s0 + maj

                h = g
                g = f
                f = e
                e = d + temp1
                d = c
                c = b
                b = a
                a = temp1 + temp2
            }

            h0 += a
            h1 += b
            h2 += c
            h3 += d
            h4 += e
            h5 += f
            h6 += g
            h7 += h
            offset += 64
        }

        val out = ByteArray(32)
        val hs = intArrayOf(h0, h1, h2, h3, h4, h5, h6, h7)
        for (i in hs.indices) {
            val v = hs[i]
            out[i * 4] = ((v ushr 24) and 0xFF).toByte()
            out[i * 4 + 1] = ((v ushr 16) and 0xFF).toByte()
            out[i * 4 + 2] = ((v ushr 8) and 0xFF).toByte()
            out[i * 4 + 3] = (v and 0xFF).toByte()
        }
        return out
    }

    fun hmacSha256(key: ByteArray, message: ByteArray): ByteArray {
        val blockKey = if (key.size > 64) sha256(key) else key
        val keyPadded = ByteArray(64)
        blockKey.copyInto(keyPadded, 0)

        val oKeyPad = ByteArray(64) { i -> (keyPadded[i].toInt() xor 0x5c).toByte() }
        val iKeyPad = ByteArray(64) { i -> (keyPadded[i].toInt() xor 0x36).toByte() }

        val inner = ByteArray(64 + message.size)
        iKeyPad.copyInto(inner, 0)
        message.copyInto(inner, 64)
        val innerHash = sha256(inner)

        val outer = ByteArray(64 + 32)
        oKeyPad.copyInto(outer, 0)
        innerHash.copyInto(outer, 64)
        return sha256(outer)
    }

    fun pbkdf2HmacSha256(
        password: String,
        saltHex: String,
        iterations: Int = DEFAULT_ITERATIONS,
    ): String {
        val pwBytes = password.encodeToByteArray()
        val saltBytes = hexToBytes(saltHex)
        val saltWithBlock = ByteArray(saltBytes.size + 4)
        saltBytes.copyInto(saltWithBlock, 0)
        saltWithBlock[saltBytes.size] = 0
        saltWithBlock[saltBytes.size + 1] = 0
        saltWithBlock[saltBytes.size + 2] = 0
        saltWithBlock[saltBytes.size + 3] = 1

        var u = hmacSha256(pwBytes, saltWithBlock)
        val result = u.copyOf()
        for (i in 2..iterations) {
            u = hmacSha256(pwBytes, u)
            for (j in result.indices) {
                result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
            }
        }
        return bytesToHex(result)
    }

    fun verifyPassword(
        password: String,
        saltHex: String,
        expectedHashHex: String,
        iterations: Int = DEFAULT_ITERATIONS,
    ): Boolean {
        if (password.isEmpty() || saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actualHashHex = pbkdf2HmacSha256(password, saltHex, iterations)
        return constantTimeEquals(actualHashHex, expectedHashHex.trim().lowercase())
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        val lenDiff = a.length xor b.length
        val maxLen = maxOf(a.length, b.length)
        var diff = lenDiff
        for (i in 0 until maxLen) {
            val ca = if (i < a.length) a[i].code else 0
            val cb = if (i < b.length) b[i].code else 0
            diff = diff or (ca xor cb)
        }
        return diff == 0
    }

    fun bytesToHex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(digits[v ushr 4])
            sb.append(digits[v and 0x0F])
        }
        return sb.toString()
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        if (clean.isEmpty()) return ByteArray(0)
        val evenHex = if (clean.length % 2 != 0) "0$clean" else clean
        val out = ByteArray(evenHex.length / 2)
        for (i in out.indices) {
            val hi = evenHex[i * 2].digitToIntOrNull(16) ?: 0
            val lo = evenHex[i * 2 + 1].digitToIntOrNull(16) ?: 0
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
