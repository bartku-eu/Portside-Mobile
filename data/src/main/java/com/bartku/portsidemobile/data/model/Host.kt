package com.bartku.portsidemobile.data.model

enum class AuthType {
    PASSWORD,
    PRIVATE_KEY,
}

data class Host(
    val id: Long = 0L,
    val name: String,
    val groupName: String,
    val address: String,
    val fallbackAddress: String? = null,
    val fallbackPort: Int? = null,
    val port: Int = 22,
    val username: String,
    val authType: AuthType = AuthType.PASSWORD,
    val secretId: String? = null,
    val wolEnabled: Boolean = false,
    val macAddress: String? = null,
    val broadcastAddress: String = "255.255.255.255",
    val wolPort: Int = 9,
    val relayHostId: Long? = null,
    val relayCommand: String = HostValidator.DEFAULT_RELAY_COMMAND,
    val powerSleepCommand: String = "sudo systemctl suspend",
    val powerRebootCommand: String = "sudo systemctl reboot",
    val powerPoweroffCommand: String = "sudo poweroff",
)

data class HostInput(
    val id: Long = 0L,
    val name: String,
    val groupName: String,
    val address: String,
    val fallbackAddress: String = "",
    val fallbackPort: String = "",
    val port: String = "22",
    val username: String,
    val authType: AuthType = AuthType.PASSWORD,
    val secret: String = "",
    val secretId: String? = null,
    val existingAuthType: AuthType? = null,
    val wolEnabled: Boolean = false,
    val macAddress: String = "",
    val broadcastAddress: String = "255.255.255.255",
    val wolPort: String = "9",
    val relayHostId: Long? = null,
    val relayCommand: String = HostValidator.DEFAULT_RELAY_COMMAND,
    val powerSleepCommand: String = "sudo systemctl suspend",
    val powerRebootCommand: String = "sudo systemctl reboot",
    val powerPoweroffCommand: String = "sudo poweroff",
)

enum class HostField {
    NAME,
    GROUP,
    ADDRESS,
    FALLBACK_ADDRESS,
    FALLBACK_PORT,
    PORT,
    USERNAME,
    SECRET,
    MAC_ADDRESS,
    BROADCAST_ADDRESS,
    WOL_PORT,
    RELAY_HOST,
    RELAY_COMMAND,
    POWER_SLEEP,
    POWER_REBOOT,
    POWER_POWEROFF,
}

enum class HostFieldError {
    REQUIRED,
    TOO_LONG,
    INVALID_ADDRESS,
    INVALID_PORT,
    INVALID_USERNAME,
    INVALID_SECRET,
    SECRET_REQUIRED,
    INVALID_MAC,
    INVALID_BROADCAST,
    INVALID_RELAY,
    INVALID_COMMAND,
}

data class HostValidation(
    val errors: Map<HostField, HostFieldError>,
    val host: Host?,
) {
    val isValid: Boolean get() = errors.isEmpty() && host != null
}
