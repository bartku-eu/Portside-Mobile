package com.bartku.portsidemobile.terminal

import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.HostRouteResolver
import com.bartku.portsidemobile.ssh.RemoteCommandExecutor
import com.bartku.portsidemobile.ssh.SshAuth
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshSessionOptions
import com.bartku.portsidemobile.ssh.WakeOnLanGateway

enum class PowerAction {
    SLEEP,
    REBOOT,
    POWEROFF,
}

sealed interface HostActionResult {
    data object Success : HostActionResult
    data class Failure(val message: String) : HostActionResult
}

class HostActionService(
    private val hostRepository: HostRepository,
    private val secretStore: SecretStore,
    private val directWakeOnLan: WakeOnLanGateway,
    private val commandExecutor: RemoteCommandExecutor,
    private val hostKeyVerifier: SshHostKeyVerifier,
    private val routeResolver: HostRouteResolver = HostRouteResolver(),
) {
    suspend fun wake(host: Host): HostActionResult {
        if (!host.wolEnabled) return HostActionResult.Failure("Wake-on-LAN jest wyłączone dla tego hosta.")
        val mac = host.macAddress ?: return HostActionResult.Failure("Brak adresu MAC.")
        val relayId = host.relayHostId
        if (relayId == null) {
            return try {
                directWakeOnLan.send(mac, host.broadcastAddress, host.wolPort)
                HostActionResult.Success
            } catch (error: Exception) {
                HostActionResult.Failure(error.message ?: "Błąd wysyłki pakietu WoL.")
            }
        }

        val relay = hostRepository.getHost(relayId)
            ?: return HostActionResult.Failure("Nie znaleziono hosta Relay.")
        val options = relay.toSshOptions() ?: return HostActionResult.Failure("Brak poświadczenia hosta Relay.")
        val template = host.relayCommand.ifBlank { HostValidator.DEFAULT_RELAY_COMMAND }
        val command = resolveRelayCommand(
            template = template,
            mac = mac,
            broadcastAddress = host.broadcastAddress,
            wolPort = host.wolPort,
        )
        return runCommand(options, command)
    }

    suspend fun power(host: Host, action: PowerAction): HostActionResult {
        val command = when (action) {
            PowerAction.SLEEP -> host.powerSleepCommand
            PowerAction.REBOOT -> host.powerRebootCommand
            PowerAction.POWEROFF -> host.powerPoweroffCommand
        }.trim()
        if (command.isEmpty()) return HostActionResult.Failure("Brak skonfigurowanej komendy zasilania.")
        val options = host.toSshOptions() ?: return HostActionResult.Failure("Brak zapisanego poświadczenia hosta.")
        return runCommand(options, command)
    }

    private suspend fun runCommand(options: SshSessionOptions, command: String): HostActionResult =
        try {
            val result = commandExecutor.execute(options, command)
            if (result.isSuccess) {
                HostActionResult.Success
            } else {
                HostActionResult.Failure(
                    result.stderr.ifBlank { result.stdout }.ifBlank { "Polecenie zakończyło się kodem ${result.exitStatus}." },
                )
            }
        } catch (error: Exception) {
            HostActionResult.Failure(error.message ?: "Błąd połączenia SSH.")
        }

    private suspend fun Host.toSshOptions(): SshSessionOptions? {
        val secret = secretId?.let { secretStore.get(it) } ?: return null
        val preferredRoute = routeResolver.select(
            primaryAddress = address,
            primaryPort = port,
            fallbackAddress = fallbackAddress,
            fallbackPort = fallbackPort,
        )
        return SshSessionOptions(
            address = address,
            fallbackAddress = fallbackAddress,
            fallbackPort = fallbackPort,
            preferredRoute = preferredRoute,
            port = port,
            username = username,
            auth = when (authType) {
                AuthType.PASSWORD -> SshAuth.Password(secret)
                AuthType.PRIVATE_KEY -> SshAuth.PrivateKey(secret)
            },
            hostKeyVerifier = hostKeyVerifier,
        )
    }
}

internal fun resolveRelayCommand(
    template: String,
    mac: String,
    broadcastAddress: String,
    wolPort: Int,
): String {
    val broadcast = broadcastAddress.trim().ifBlank { HostValidator.DEFAULT_BROADCAST }
    val port = wolPort.takeIf { it in 1..65535 } ?: HostValidator.DEFAULT_WOL_PORT
    return template
        .replace("{mac}", mac)
        .replace("{broadcast}", broadcast)
        .replace("{port}", port.toString())
}
