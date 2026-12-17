package com.bartku.portsidemobile.ssh

import java.security.Security
import javax.crypto.KeyAgreement
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SshCryptoTest {
    @Test
    fun installsBundledBouncyCastleProviderWithX25519() {
        SshCrypto.initialize()

        assertTrue(SshCrypto.isReady())
        val provider = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)
        assertTrue(provider is BouncyCastleProvider)
        assertNotNull(provider.getService("KeyAgreement", "X25519"))
        assertNotNull(KeyAgreement.getInstance("X25519", BouncyCastleProvider.PROVIDER_NAME))
    }
}
