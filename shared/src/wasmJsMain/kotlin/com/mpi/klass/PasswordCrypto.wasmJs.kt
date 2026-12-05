@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.mpi.klass

@JsFun(
    """(count) => {
        var bytes = new Uint8Array(count);
        if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
            crypto.getRandomValues(bytes);
        } else {
            for (var i = 0; i < count; i++) bytes[i] = Math.floor(Math.random() * 256);
        }
        var hex = '';
        for (var i = 0; i < bytes.length; i++) {
            hex += ('0' + bytes[i].toString(16)).slice(-2);
        }
        return hex;
    }"""
)
private external fun jsRandomHex(count: Int): String

actual fun generateRandomSaltHex(byteCount: Int): String =
    jsRandomHex(byteCount.coerceAtLeast(16))
