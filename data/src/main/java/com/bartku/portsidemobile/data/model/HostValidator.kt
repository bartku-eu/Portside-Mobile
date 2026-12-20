package com.bartku.portsidemobile.data.model

import java.net.Inet6Address
import java.net.InetAddress
import java.util.UUID

object HostValidator {
    const val DEFAULT_GROUP = "HOMELAB & LAN"
    const val TAILSCALE_GROUP = "TAILSCALE"
    const val DEFAULT_BROADCAST = "255.255.255.255"
    const val DEFAULT_WOL_PORT = 9
    const val DEFAULT_PORT = 22
    const val DEFAULT_RELAY_COMMAND = "wakeonlan -i {broadcast} -p {port} {mac}"

    private val hostnameLabel = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
    private val macGroup = Regex("^[0-9A-Fa-f]{2}$")

    fun validate(input: HostInput): HostValidation {
        val errors = linkedMapOf<HostField, HostFieldError>()

        val name = input.name.trim()
        when {
            name.isEmpty() -> errors[HostField.NAME] = HostFieldError.REQUIRED
            name.length > 80 -> errors[HostField.NAME] = HostFieldError.TOO_LONG
        }

        val groupName = input.groupName.trim().ifEmpty { DEFAULT_GROUP }
        if (groupName.length > 40) {
            errors[HostField.GROUP] = HostFieldError.TOO_LONG
        }

        val address = input.address.trim()
        when {
            address.isEmpty() -> errors[HostField.ADDRESS] = HostFieldError.REQUIRED
            !isValidHostOrIp(address) -> errors[HostField.ADDRESS] = HostFieldError.INVALID_ADDRESS
        }

        val fallback = input.fallbackAddress.trim().takeIf { it.isNotEmpty() }
        if (fallback != null && !isValidHostOrIp(fallback)) {
            errors[HostField.FALLBACK_ADDRESS] = HostFieldError.INVALID_ADDRESS
        }
        var fallbackPort: Int? = null
        if (fallback != null && input.fallbackPort.isNotBlank()) {
            val parsedFallbackPort = input.fallbackPort.trim().toIntOrNull()
            if (parsedFallbackPort == null || parsedFallbackPort !in 1..65535) {
                errors[HostField.FALLBACK_PORT] = HostFieldError.INVALID_PORT
            } else {
                fallbackPort = parsedFallbackPort
            }
        }

        val port = input.port.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            errors[HostField.PORT] = HostFieldError.INVALID_PORT
        }

        val username = input.username.trim()
        when {
            username.isEmpty() -> errors[HostField.USERNAME] = HostFieldError.REQUIRED
            username.length > 64 || username.any { it.isWhitespace() } ->
                errors[HostField.USERNAME] = HostFieldError.INVALID_USERNAME
        }

        val hasExistingSecret = !input.secretId.isNullOrBlank()
        val authTypeChanged = input.existingAuthType != null && input.existingAuthType != input.authType
        val secretIsBlank = input.secret.isBlank()
        if (secretIsBlank && (!hasExistingSecret || authTypeChanged)) {
            errors[HostField.SECRET] = HostFieldError.SECRET_REQUIRED
        } else if (!secretIsBlank && input.authType == AuthType.PRIVATE_KEY && !looksLikePrivateKey(input.secret)) {
            errors[HostField.SECRET] = HostFieldError.INVALID_SECRET
        }

        var mac: String? = null
        var broadcast = DEFAULT_BROADCAST
        var wolPort = DEFAULT_WOL_PORT
        if (input.wolEnabled) {
            mac = normalizeMac(input.macAddress)
            if (mac == null) {
                errors[HostField.MAC_ADDRESS] = HostFieldError.INVALID_MAC
            }
            broadcast = input.broadcastAddress.trim().ifEmpty { DEFAULT_BROADCAST }
            if (!isValidIpv4(broadcast)) {
                errors[HostField.BROADCAST_ADDRESS] = HostFieldError.INVALID_BROADCAST
            }
            val parsedWolPort = input.wolPort.trim().toIntOrNull()
            if (parsedWolPort == null || parsedWolPort !in 1..65535) {
                errors[HostField.WOL_PORT] = HostFieldError.INVALID_PORT
            } else {
                wolPort = parsedWolPort
            }
        }

        val relayHostId = input.relayHostId
        if (relayHostId != null && input.id != 0L && relayHostId == input.id) {
            errors[HostField.RELAY_HOST] = HostFieldError.INVALID_RELAY
        }
        val relayCommand = input.relayCommand.trim()
        if (relayHostId != null) {
            when {
                relayCommand.isEmpty() -> errors[HostField.RELAY_COMMAND] = HostFieldError.REQUIRED
                relayCommand.length > 500 -> errors[HostField.RELAY_COMMAND] = HostFieldError.TOO_LONG
            }
        }
        val sleepCommand = input.powerSleepCommand.trim()
        val rebootCommand = input.powerRebootCommand.trim()
        val poweroffCommand = input.powerPoweroffCommand.trim()
        when {
            sleepCommand.isEmpty() -> errors[HostField.POWER_SLEEP] = HostFieldError.REQUIRED
            sleepCommand.length > 500 -> errors[HostField.POWER_SLEEP] = HostFieldError.TOO_LONG
        }
        when {
            rebootCommand.isEmpty() -> errors[HostField.POWER_REBOOT] = HostFieldError.REQUIRED
            rebootCommand.length > 500 -> errors[HostField.POWER_REBOOT] = HostFieldError.TOO_LONG
        }
        when {
            poweroffCommand.isEmpty() -> errors[HostField.POWER_POWEROFF] = HostFieldError.REQUIRED
            poweroffCommand.length > 500 -> errors[HostField.POWER_POWEROFF] = HostFieldError.TOO_LONG
        }

        if (errors.isNotEmpty()) return HostValidation(errors = errors, host = null)

        val normalizedSecret = when {
            secretIsBlank -> null
            input.authType == AuthType.PRIVATE_KEY -> input.secret.trim()
            else -> input.secret
        }
        val secretId = input.secretId?.takeIf { it.isNotBlank() }
            ?: if (normalizedSecret != null) UUID.randomUUID().toString() else null

        return HostValidation(
            errors = emptyMap(),
            host = Host(
                id = input.id,
                name = name,
                groupName = groupName,
                address = address,
                fallbackAddress = fallback,
                fallbackPort = fallbackPort,
                port = port ?: DEFAULT_PORT,
                username = username,
                authType = input.authType,
                secretId = secretId,
                wolEnabled = input.wolEnabled,
                macAddress = mac,
                broadcastAddress = broadcast,
                wolPort = wolPort,
                relayHostId = relayHostId,
                relayCommand = relayCommand.ifEmpty { DEFAULT_RELAY_COMMAND },
                powerSleepCommand = sleepCommand,
                powerRebootCommand = rebootCommand,
                powerPoweroffCommand = poweroffCommand,
            ),
        )
    }

    fun normalizeSecret(authType: AuthType, secret: String): String? =
        secret.takeIf { it.isNotBlank() }?.let { if (authType == AuthType.PRIVATE_KEY) it.trim() else it }

    fun normalizeMac(raw: String): String? {
        val parts = raw.trim().split(':', '-')
        if (parts.size != 6 || parts.any { !macGroup.matches(it) }) return null
        return parts.joinToString(":") { it.uppercase() }
    }

    fun isValidIpv4(value: String): Boolean {
        val parts = value.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all(Char::isDigit) &&
                part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    fun isValidHostOrIp(value: String): Boolean {
        if (value.isEmpty() || value.length > 253 || value.any { it.isWhitespace() }) return false
        if (value.contains(':')) {
            return try {
                InetAddress.getByName(value) is Inet6Address
            } catch (_: Exception) {
                false
            }
        }
        val ipv4Parts = value.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.isNotEmpty() && it.all(Char::isDigit) }) {
            return isValidIpv4(value)
        }
        if (value.endsWith('.')) return false
        return value.split('.').all { hostnameLabel.matches(it) }
    }

    fun looksLikePrivateKey(secret: String): Boolean {
        val trimmed = secret.trim()
        return trimmed.contains("-----BEGIN") && trimmed.contains("PRIVATE KEY-----")
    }
}
