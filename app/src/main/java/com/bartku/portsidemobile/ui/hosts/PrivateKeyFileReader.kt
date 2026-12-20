package com.bartku.portsidemobile.ui.hosts

import android.content.Context
import android.net.Uri
import com.bartku.portsidemobile.data.model.HostValidator
import java.io.ByteArrayOutputStream

internal const val MAX_PRIVATE_KEY_FILE_BYTES = 64 * 1024

sealed interface PrivateKeyFileResult {
    data class Success(val text: String) : PrivateKeyFileResult
    data object TooLarge : PrivateKeyFileResult
    data object Invalid : PrivateKeyFileResult
    data object Unreadable : PrivateKeyFileResult
}

internal fun readPrivateKeyFile(context: Context, uri: Uri): PrivateKeyFileResult {
    val input = try {
        context.contentResolver.openInputStream(uri)
    } catch (_: Exception) {
        null
    } ?: return PrivateKeyFileResult.Unreadable

    return input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var total = 0
        try {
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_PRIVATE_KEY_FILE_BYTES) return PrivateKeyFileResult.TooLarge
                output.write(buffer, 0, read)
            }
        } catch (_: Exception) {
            return PrivateKeyFileResult.Unreadable
        }
        val text = String(output.toByteArray(), Charsets.UTF_8)
            .removePrefix("\uFEFF")
            .trim()
        if (HostValidator.looksLikePrivateKey(text)) {
            PrivateKeyFileResult.Success(text)
        } else {
            PrivateKeyFileResult.Invalid
        }
    }
}
