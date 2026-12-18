package com.bartku.portsidemobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.ui.PortsideApp
import com.bartku.portsidemobile.ui.components.PortsideLogo
import com.bartku.portsidemobile.ui.settings.SettingsViewModel
import com.bartku.portsidemobile.ui.theme.PortsideTheme

private const val BIOMETRIC_ALLOWED =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

class MainActivity : AppCompatActivity() {
    private var appLocked by mutableStateOf(false)
    private var shortcutDestination by mutableStateOf<ShortcutDestination?>(null)
    private var settingsInitialized = false
    private var latestSettings: AppSettings = AppSettings()
    private var biometricPromptInProgress = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleShortcutIntent(intent)
        }
        enableEdgeToEdge()

        val container = (application as PortsideApplication).container
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(
                    repository = container.settingsRepository,
                    keyManager = container.generatedKeyManager,
                    knownHostsStore = container.knownHostsStore,
                ),
            )
            val loadedSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val settings = loadedSettings ?: AppSettings()
            val systemDark = isSystemInDarkThemeCompat()
            val darkTheme = when (settings.theme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            var initialized by remember { mutableStateOf(settingsInitialized) }

            LaunchedEffect(loadedSettings?.language) {
                val language = loadedSettings?.language ?: return@LaunchedEffect
                val desired = when (language) {
                    AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
                    else -> LocaleListCompat.forLanguageTags(language.tag)
                }
                if (AppCompatDelegate.getApplicationLocales() != desired) {
                    AppCompatDelegate.setApplicationLocales(desired)
                }
            }

            LaunchedEffect(loadedSettings?.biometricLockEnabled) {
                val current = loadedSettings ?: return@LaunchedEffect
                if (!settingsInitialized) {
                    settingsInitialized = true
                    initialized = true
                    appLocked = current.biometricLockEnabled
                } else if (!current.biometricLockEnabled) {
                    appLocked = false
                }
            }

            SideEffect {
                latestSettings = settings
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            PortsideTheme(darkTheme = darkTheme) {
                if (!initialized) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Box(Modifier.fillMaxSize())
                    }
                } else if (settings.biometricLockEnabled && appLocked) {
                    BiometricLockGate(
                        onUnlockRequested = ::requestBiometricUnlock,
                        onDisableLock = { settingsViewModel.setBiometricLockEnabled(false) },
                    )
                } else {
                    PortsideApp(
                        container = container,
                        settings = settings,
                        settingsViewModel = settingsViewModel,
                        shortcutDestination = shortcutDestination,
                        onShortcutHandled = { shortcutDestination = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val destination = ShortcutDestination.parse(intent?.data) ?: return
        shortcutDestination = destination
    }

    override fun onStop() {
        super.onStop()
        if (
            settingsInitialized &&
            latestSettings.biometricLockEnabled &&
            !biometricPromptInProgress &&
            !isChangingConfigurations
        ) {
            appLocked = true
        }
    }

    private fun requestBiometricUnlock(onError: (String?) -> Unit) {
        biometricPromptInProgress = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    biometricPromptInProgress = false
                    appLocked = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    biometricPromptInProgress = false
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED,
                        -> onError(null)
                        else -> onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    biometricPromptInProgress = false
                    onError(getString(R.string.lock_failed))
                }
            },
        )
        runCatching {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(getString(R.string.lock_prompt_title))
                    .setSubtitle(getString(R.string.lock_prompt_subtitle))
                    .setAllowedAuthenticators(BIOMETRIC_ALLOWED)
                    .build(),
            )
        }.onFailure { error ->
            biometricPromptInProgress = false
            onError(error.message ?: getString(R.string.lock_failed))
        }
    }
}

@Composable
private fun BiometricLockGate(
    onUnlockRequested: (onError: (String?) -> Unit) -> Unit,
    onDisableLock: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var error by remember { mutableStateOf<String?>(null) }
    var biometricAvailable by remember { mutableStateOf<Boolean?>(null) }
    val unlockAction: () -> Unit = {
        error = null
        onUnlockRequested { message -> error = message }
    }
    LaunchedEffect(Unit) {
        // Only auto-prompt when the activity is attached and the device can authenticate.
        val manager = BiometricManager.from(context)
        val available = manager.canAuthenticate(BIOMETRIC_ALLOWED) == BiometricManager.BIOMETRIC_SUCCESS
        biometricAvailable = available
        if (available) {
            unlockAction()
        } else {
            error = resources.getString(R.string.settings_biometric_unavailable)
        }
    }
    BackHandler(enabled = true) { }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PortsideLogo(
                modifier = Modifier.size(96.dp),
                contentDescription = null,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.lock_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.lock_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            error?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = unlockAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(stringResource(R.string.lock_unlock))
            }
            if (biometricAvailable == false) {
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.TextButton(onClick = onDisableLock) {
                    Text(stringResource(R.string.lock_disable))
                }
            }
        }
    }
}

@Composable
private fun isSystemInDarkThemeCompat(): Boolean =
    androidx.compose.foundation.isSystemInDarkTheme()
