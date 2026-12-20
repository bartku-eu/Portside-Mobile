package com.bartku.portsidemobile

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.ui.hosts.MAX_PRIVATE_KEY_FILE_BYTES
import com.bartku.portsidemobile.ui.hosts.PrivateKeyFileResult
import com.bartku.portsidemobile.ui.hosts.readPrivateKeyFile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivateKeyFileReaderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun tempFile(content: String): File =
        File.createTempFile("portside-key-test", ".pem", context.cacheDir).apply {
            writeText(content)
            deleteOnExit()
        }

    @Test
    fun readsValidPrivateKeyAndStripsBom() {
        val file = tempFile("\uFEFF-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----\n")

        val result = readPrivateKeyFile(context, Uri.fromFile(file))

        assertTrue(result is PrivateKeyFileResult.Success)
        assertEquals(
            "-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----",
            (result as PrivateKeyFileResult.Success).text,
        )
    }

    @Test
    fun rejectsInvalidContentAndOversizedFiles() {
        val invalid = tempFile("not a private key")
        assertEquals(PrivateKeyFileResult.Invalid, readPrivateKeyFile(context, Uri.fromFile(invalid)))

        val oversized = tempFile("x".repeat(MAX_PRIVATE_KEY_FILE_BYTES + 1))
        assertEquals(PrivateKeyFileResult.TooLarge, readPrivateKeyFile(context, Uri.fromFile(oversized)))
    }

    @Test
    fun reportsUnreadableUri() {
        val missing = File(context.cacheDir, "missing-private-key.pem")
        assertEquals(
            PrivateKeyFileResult.Unreadable,
            readPrivateKeyFile(context, Uri.fromFile(missing)),
        )
    }
}
