package com.mpi.klass

/** True on the web (Kotlin/Wasm) build, false on Android. Used for web-only UI assets. */
expect val isWebPlatform: Boolean

expect fun copyTextToClipboard(text: String, label: String = "MPI Klass")
