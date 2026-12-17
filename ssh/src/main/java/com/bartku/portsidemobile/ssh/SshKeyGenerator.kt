package com.bartku.portsidemobile.ssh

import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.util.PrivateKeyInfoFactory

data class GeneratedSshKey(
    val privateKeyPem: String,
    val publicKeyOpenSsh: String,
)

object SshKeyGenerator {
    fun generateEd25519(): GeneratedSshKey {
        SshCrypto.initialize()
        val generator = Ed25519KeyPairGenerator()
        generator.init(Ed25519KeyGenerationParameters(SecureRandom()))
        val pair = generator.generateKeyPair()
        val privateKey = pair.private as Ed25519PrivateKeyParameters
        val publicKey = pair.public as Ed25519PublicKeyParameters

        val pkcs8 = PrivateKeyInfoFactory.createPrivateKeyInfo(privateKey).encoded
        val base64 = Base64.getMimeEncoder(64, "\n".toByteArray())
        val privateKeyPem = buildString {
            append("-----BEGIN PRIVATE KEY-----\n")
            append(base64.encodeToString(pkcs8))
            append("\n-----END PRIVATE KEY-----")
        }

        val algorithm = "ssh-ed25519".toByteArray(Charsets.US_ASCII)
        val publicBytes = publicKey.encoded
        val blob = ByteBuffer.allocate(4 + algorithm.size + 4 + publicBytes.size)
            .putInt(algorithm.size)
            .put(algorithm)
            .putInt(publicBytes.size)
            .put(publicBytes)
            .array()
        val publicKeyOpenSsh = "ssh-ed25519 ${Base64.getEncoder().encodeToString(blob)} portside"
        return GeneratedSshKey(privateKeyPem, publicKeyOpenSsh)
    }
}
