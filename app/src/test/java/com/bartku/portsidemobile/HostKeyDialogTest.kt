package com.bartku.portsidemobile

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.bartku.portsidemobile.ssh.HostKeyChallenge
import com.bartku.portsidemobile.ssh.KnownHostKey
import com.bartku.portsidemobile.ui.components.HostKeyDialog
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HostKeyDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val key = KnownHostKey(
        host = "example.com",
        port = 22,
        algorithm = "ssh-ed25519",
        fingerprint = "SHA256:abc123",
        publicKey = "blob",
    )

    @Test
    fun unknownHostShowsFingerprintAndAcceptsTrust() {
        var decision: Boolean? = null
        composeRule.setContent {
            PortsideTheme {
                HostKeyDialog(
                    challenge = HostKeyChallenge("example.com", 22, key, existing = null),
                    onDecision = { decision = it },
                )
            }
        }
        composeRule.onNodeWithText("SHA256:abc123").assertExists()
        composeRule.onNodeWithText("Trust and connect").performClick()
        composeRule.waitForIdle()
        assertEquals(true, decision)
    }

    @Test
    fun changedHostShowsBothFingerprintsAndWarning() {
        val oldKey = key.copy(fingerprint = "SHA256:old456")
        var decision: Boolean? = null
        composeRule.setContent {
            PortsideTheme {
                HostKeyDialog(
                    challenge = HostKeyChallenge("example.com", 22, key, existing = oldKey),
                    onDecision = { decision = it },
                )
            }
        }
        composeRule.onNodeWithText("Host key changed").assertExists()
        composeRule.onNodeWithText("SHA256:abc123").assertExists()
        composeRule.onNodeWithText("SHA256:old456").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(false, decision)
    }
}
