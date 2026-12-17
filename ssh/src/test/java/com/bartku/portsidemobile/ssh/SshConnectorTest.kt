package com.bartku.portsidemobile.ssh

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider
import org.apache.sshd.server.shell.InteractiveProcessShellFactory
import org.junit.Assert.assertTrue
import org.junit.Test

class SshConnectorTest {
    @Test
    fun connectsWithPasswordAndStartsAnInteractiveShell() = runBlocking {
        val keyFile = Files.createTempFile("portside-hostkey", ".ser")
        Files.deleteIfExists(keyFile)
        val server = SshServer.setUpDefaultServer().apply {
            port = 0
            keyPairProvider = SimpleGeneratorHostKeyProvider(keyFile)
            passwordAuthenticator = org.apache.sshd.server.auth.password.PasswordAuthenticator { username, password, _ ->
                username == "tester" && password == "secret"
            }
            shellFactory = InteractiveProcessShellFactory.INSTANCE
            start()
        }

        try {
            val connection = SshConnector.connect(
                options = SshSessionOptions(
                    address = "127.0.0.1",
                    port = server.port,
                    username = "tester",
                    auth = SshAuth.Password("secret"),
                    hostKeyVerifier = SshHostKeyVerifier { _, _, _ -> true },
                ),
                columns = 80,
                rows = 24,
            )
            try {
                val command = "echo portside-shell-ok\n".toByteArray()
                connection.write(command, 0, command.size)

                val output = StringBuilder()
                val deadline = System.currentTimeMillis() + 8_000
                val input = connection.inputStream
                while (System.currentTimeMillis() < deadline && !output.contains("portside-shell-ok")) {
                    val available = input.available()
                    if (available > 0) {
                        val buffer = ByteArray(available)
                        val count = input.read(buffer)
                        if (count > 0) output.append(String(buffer, 0, count))
                    } else {
                        Thread.sleep(20)
                    }
                }
                assertTrue("Expected shell output, got: $output", output.contains("portside-shell-ok"))
            } finally {
                connection.close()
            }
        } finally {
            server.stop(true)
            Files.deleteIfExists(keyFile)
        }
    }
}
