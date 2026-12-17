package com.bartku.portsidemobile.ssh

import java.security.Security
import java.util.concurrent.atomic.AtomicBoolean
import org.bouncycastle.jce.provider.BouncyCastleProvider

/**
 * Makes SSHJ use the Bouncy Castle version bundled in the APK instead of the
 * older "BC" provider shipped with Android. The platform provider lacks
 * X25519, which SSHJ negotiates for modern OpenSSH servers.
 */
object SshCrypto {
    private val initialized = AtomicBoolean(false)

    @Volatile
    var lastError: String? = null
        private set

    fun initialize() {
        if (initialized.get()) return
        synchronized(this) {
            if (initialized.get()) return
            try {
                val current = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)
                if (current == null || current.javaClass != BouncyCastleProvider::class.java) {
                    Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
                    Security.insertProviderAt(BouncyCastleProvider(), 1)
                }
                val installed = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)
                if (installed == null || installed.getService("KeyAgreement", "X25519") == null) {
                    lastError = "Bouncy Castle provider does not expose X25519"
                } else {
                    lastError = null
                    initialized.set(true)
                }
            } catch (error: Throwable) {
                lastError = error.message ?: error.javaClass.simpleName
            }
        }
    }

    fun isReady(): Boolean = initialized.get()
}
