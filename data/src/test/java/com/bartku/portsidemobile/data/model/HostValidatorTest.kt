package com.bartku.portsidemobile.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostValidatorTest {
    private fun validInput() = HostInput(
        name = "Debian Mini PC",
        groupName = "HOMELAB & LAN",
        address = "192.168.1.20",
        fallbackAddress = "100.64.0.20",
        port = "22",
        username = "bartku",
        secret = "secret-password",
        wolEnabled = true,
        macAddress = "aa:bb:cc:dd:ee:ff",
        broadcastAddress = "192.168.1.255",
        wolPort = "9",
    )

    @Test
    fun acceptsAndNormalizesACompleteHost() {
        val result = HostValidator.validate(validInput())

        assertTrue(result.isValid)
        val host = result.host
        assertNotNull(host)
        assertEquals("Debian Mini PC", host!!.name)
        assertEquals("AA:BB:CC:DD:EE:FF", host.macAddress)
        assertEquals(22, host.port)
        assertEquals(9, host.wolPort)
        assertNotNull(host.secretId)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun rejectsMissingRequiredFields() {
        val result = HostValidator.validate(
            HostInput(
                name = " ",
                groupName = "",
                address = "",
                port = "0",
                username = "",
                secret = "",
            ),
        )

        assertEquals(HostFieldError.REQUIRED, result.errors[HostField.NAME])
        assertEquals(HostFieldError.INVALID_PORT, result.errors[HostField.PORT])
        assertEquals(HostFieldError.REQUIRED, result.errors[HostField.USERNAME])
        assertEquals(HostFieldError.SECRET_REQUIRED, result.errors[HostField.SECRET])
        assertNull(result.host)
    }

    @Test
    fun rejectsMalformedAddressesAndPorts() {
        val result = HostValidator.validate(
            validInput().copy(
                address = "http://192.168.1.20",
                fallbackAddress = "bad host",
                port = "70000",
                username = "bar tku",
            ),
        )

        assertEquals(HostFieldError.INVALID_ADDRESS, result.errors[HostField.ADDRESS])
        assertEquals(HostFieldError.INVALID_ADDRESS, result.errors[HostField.FALLBACK_ADDRESS])
        assertEquals(HostFieldError.INVALID_PORT, result.errors[HostField.PORT])
        assertEquals(HostFieldError.INVALID_USERNAME, result.errors[HostField.USERNAME])
    }

    @Test
    fun validatesIpv6HostnamesAndBroadcast() {
        assertTrue(HostValidator.isValidHostOrIp("::1"))
        assertTrue(HostValidator.isValidHostOrIp("server.tailnet.ts.net"))
        assertTrue(HostValidator.isValidHostOrIp("debian-mini-pc"))
        assertTrue(HostValidator.isValidHostOrIp("255.255.255.255"))
        assertTrue(HostValidator.isValidIpv4("192.168.1.255"))
        assertTrue(!HostValidator.isValidHostOrIp("300.1.1.1"))
        assertTrue(!HostValidator.isValidHostOrIp("not a host"))
        assertTrue(!HostValidator.isValidHostOrIp("http://example.com"))
    }

    @Test
    fun requiresValidMacAndBroadcastWhenWolEnabled() {
        val result = HostValidator.validate(
            validInput().copy(
                macAddress = "aa:bb:cc:dd:ee",
                broadcastAddress = "999.1.1.1",
                wolPort = "0",
            ),
        )

        assertEquals(HostFieldError.INVALID_MAC, result.errors[HostField.MAC_ADDRESS])
        assertEquals(HostFieldError.INVALID_BROADCAST, result.errors[HostField.BROADCAST_ADDRESS])
        assertEquals(HostFieldError.INVALID_PORT, result.errors[HostField.WOL_PORT])
    }

    @Test
    fun ignoresWolFieldsWhenWolIsDisabled() {
        val result = HostValidator.validate(
            validInput().copy(
                wolEnabled = false,
                macAddress = "not-a-mac",
                broadcastAddress = "not-an-ip",
                wolPort = "nope",
            ),
        )

        assertTrue(result.isValid)
        assertNull(result.host?.macAddress)
        assertEquals("255.255.255.255", result.host?.broadcastAddress)
        assertEquals(9, result.host?.wolPort)
    }

    @Test
    fun requiresPrivateKeyToLookLikeAPrivateKey() {
        val invalid = HostValidator.validate(
            validInput().copy(
                authType = AuthType.PRIVATE_KEY,
                secret = "just some text",
            ),
        )
        assertEquals(HostFieldError.INVALID_SECRET, invalid.errors[HostField.SECRET])

        val valid = HostValidator.validate(
            validInput().copy(
                authType = AuthType.PRIVATE_KEY,
                secret = "-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----",
            ),
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun editingMayKeepExistingCredentialOnlyWhenAuthMethodIsUnchanged() {
        val base = validInput().copy(secret = "", secretId = "existing-secret", existingAuthType = AuthType.PASSWORD)
        assertTrue(HostValidator.validate(base).isValid)

        val changedMethod = base.copy(authType = AuthType.PRIVATE_KEY, secret = "")
        assertEquals(
            HostFieldError.SECRET_REQUIRED,
            HostValidator.validate(changedMethod).errors[HostField.SECRET],
        )
    }

    @Test
    fun normalizesMacAddresses() {
        assertEquals("AA:BB:CC:DD:EE:FF", HostValidator.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertNull(HostValidator.normalizeMac("AA:BB:CC:DD:EE"))
    }

    @Test
    fun validatesOptionalFallbackPort() {
        val valid = HostValidator.validate(
            validInput().copy(
                fallbackAddress = "100.64.0.20",
                fallbackPort = "2222",
            ),
        )
        assertTrue(valid.isValid)
        assertEquals(2222, valid.host?.fallbackPort)

        val invalid = HostValidator.validate(
            validInput().copy(
                fallbackAddress = "100.64.0.20",
                fallbackPort = "70000",
            ),
        )
        assertEquals(HostFieldError.INVALID_PORT, invalid.errors[HostField.FALLBACK_PORT])

        val blank = HostValidator.validate(
            validInput().copy(
                fallbackAddress = "",
                fallbackPort = "2222",
            ),
        )
        assertTrue(blank.isValid)
        assertNull(blank.host?.fallbackPort)
    }

    @Test
    fun acceptsUniversalRelayCommandPlaceholdersAndDefaultsToIt() {
        val withPlaceholders = HostValidator.validate(
            validInput().copy(
                relayHostId = 2L,
                relayCommand = "wakeonlan -i {broadcast} -p {port} {mac}",
            ),
        )
        assertTrue(withPlaceholders.isValid)
        assertEquals(
            "wakeonlan -i {broadcast} -p {port} {mac}",
            withPlaceholders.host?.relayCommand,
        )

        val withoutRelay = HostValidator.validate(validInput().copy(relayCommand = ""))
        assertEquals(HostValidator.DEFAULT_RELAY_COMMAND, withoutRelay.host?.relayCommand)
        assertEquals(
            "wakeonlan -i {broadcast} -p {port} {mac}",
            HostValidator.DEFAULT_RELAY_COMMAND,
        )
    }
}
