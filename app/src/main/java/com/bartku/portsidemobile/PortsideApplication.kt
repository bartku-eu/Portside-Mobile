package com.bartku.portsidemobile

import android.app.Application
import android.content.Context
import com.bartku.portsidemobile.backup.BackupManager
import com.bartku.portsidemobile.backup.PortsideBackupManager
import com.bartku.portsidemobile.data.db.PortsideDatabase
import com.bartku.portsidemobile.data.repository.FavoriteRepository
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.RoomFavoriteRepository
import com.bartku.portsidemobile.data.repository.RoomHostRepository
import com.bartku.portsidemobile.data.repository.RoomSnippetRepository
import com.bartku.portsidemobile.data.repository.SnippetRepository
import com.bartku.portsidemobile.data.secrets.KeystoreSecretStore
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.data.settings.DataStoreSettingsRepository
import com.bartku.portsidemobile.data.settings.SettingsRepository
import com.bartku.portsidemobile.security.HostKeyPromptCoordinator
import com.bartku.portsidemobile.security.RoomKnownHostsStore
import com.bartku.portsidemobile.ssh.HostRouteResolver
import com.bartku.portsidemobile.ssh.KnownHostsVerifier
import com.bartku.portsidemobile.ssh.NetworkProbe
import com.bartku.portsidemobile.ssh.RemoteCommandExecutor
import com.bartku.portsidemobile.ssh.SshCrypto
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshRemoteCommandExecutor
import com.bartku.portsidemobile.ssh.TcpHostProbe
import com.bartku.portsidemobile.ssh.WakeOnLanGateway
import com.bartku.portsidemobile.ssh.WakeOnLanSender
import com.bartku.portsidemobile.terminal.GeneratedKeyManager
import com.bartku.portsidemobile.terminal.HostActionService
import com.bartku.portsidemobile.terminal.TerminalSessionManager
import com.bartku.portsidemobile.ui.files.FilesSessionManager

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
    val snippetRepository: SnippetRepository = RoomSnippetRepository(database.snippetDao())
    val favoriteRepository: FavoriteRepository = RoomFavoriteRepository(database.favoriteDao())
    val backupManager: BackupManager = PortsideBackupManager(hostRepository, snippetRepository, secretStore)
    val generatedKeyManager: GeneratedKeyManager = GeneratedKeyManager(context, secretStore)
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(context)
    val knownHostsStore: RoomKnownHostsStore = RoomKnownHostsStore(database.knownHostDao())
    val hostKeyPromptCoordinator: HostKeyPromptCoordinator = HostKeyPromptCoordinator()
    val hostKeyVerifier: SshHostKeyVerifier = KnownHostsVerifier(knownHostsStore, hostKeyPromptCoordinator)
    val networkProbe: NetworkProbe = TcpHostProbe()
    val hostRouteResolver: HostRouteResolver = HostRouteResolver()
    val wakeOnLanGateway: WakeOnLanGateway = WakeOnLanSender()
    private val remoteCommandExecutor: RemoteCommandExecutor = SshRemoteCommandExecutor()
    val hostActionService: HostActionService = HostActionService(
        hostRepository = hostRepository,
        secretStore = secretStore,
        directWakeOnLan = wakeOnLanGateway,
        commandExecutor = remoteCommandExecutor,
        hostKeyVerifier = hostKeyVerifier,
        routeResolver = hostRouteResolver,
    )
    val terminalSessionManager: TerminalSessionManager = TerminalSessionManager(
        context = context,
        hostRepository = hostRepository,
        secretStore = secretStore,
        hostKeyVerifier = hostKeyVerifier,
        routeResolver = hostRouteResolver,
    )
    val filesSessionManager: FilesSessionManager = FilesSessionManager(
        context = context,
        hostRepository = hostRepository,
        secretStore = secretStore,
        hostKeyVerifier = hostKeyVerifier,
        favoriteRepository = favoriteRepository,
        routeResolver = hostRouteResolver,
    )
    val appShortcutsManager: AppShortcutsManager = AppShortcutsManager(
        context = context,
        terminalSessionManager = terminalSessionManager,
        filesSessionManager = filesSessionManager,
    )
}
