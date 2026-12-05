package com.mpi.klass

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.mpi.klass.theme.getAppContext

actual val isWebPlatform: Boolean = false

actual fun copyTextToClipboard(text: String, label: String) {
    val ctx = getAppContext() ?: return
    val manager = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}
