package com.bartku.portsidemobile

import android.app.Application
import android.content.Context
import com.bartku.portsidemobile.data.db.PortsideDatabase
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.RoomHostRepository
import com.bartku.portsidemobile.data.secrets.KeystoreSecretStore
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.data.settings.DataStoreSettingsRepository
import com.bartku.portsidemobile.data.settings.SettingsRepository
import com.bartku.portsidemobile.ssh.NetworkProbe
import com.bartku.portsidemobile.ssh.SshCrypto
import com.bartku.portsidemobile.ssh.TcpHostProbe
import com.bartku.portsidemobile.ssh.WakeOnLanGateway
import com.bartku.portsidemobile.ssh.WakeOnLanSender
import com.bartku.portsidemobile.terminal.TerminalSessionManager

class PortsideApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SshCrypto.initialize()
    }

    val container: AppContainer by lazy { AppContainer(this) }
}

class AppContainer(context: Context) {
    private val database: PortsideDatabase = PortsideDatabase.create(context)
    val secretStore: SecretStore = KeystoreSecretStore(context)

    val hostRepository: HostRepository = RoomHostRepository(database.hostDao(), secretStore)
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(context)
    val networkProbe: NetworkProbe = TcpHostProbe()
    val wakeOnLanGateway: WakeOnLanGateway = WakeOnLanSender()
    val terminalSessionManager: TerminalSessionManager = TerminalSessionManager(
        context = context,
        hostRepository = hostRepository,
        secretStore = secretStore,
    )
}
