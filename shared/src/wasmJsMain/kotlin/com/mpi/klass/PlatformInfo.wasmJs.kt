@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.mpi.klass

@JsFun(
    """(text) => {
        try {
            if (navigator && navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(text);
                return;
            }
        } catch (e) {}
        try {
            var ta = document.createElement('textarea');
            ta.value = text;
            ta.style.position = 'fixed';
            ta.style.opacity = '0';
            document.body.appendChild(ta);
            ta.select();
            document.execCommand('copy');
            document.body.removeChild(ta);
        } catch (e) {}
    }"""
)
private external fun jsCopyToClipboard(text: String)

actual val isWebPlatform: Boolean = true

actual fun copyTextToClipboard(text: String, label: String) {
    jsCopyToClipboard(text)
}
