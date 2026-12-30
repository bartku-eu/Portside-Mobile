<p align="center">
  <img src="assets/brand/png/Portside-256.png" width="148" alt="Portside Mobile logo" />
</p>

<h1 align="center">Portside Mobile</h1>

<p align="center">
  A private, local Android app for managing a homelab over SSH, SFTP and Wake-on-LAN.
</p>

<p align="center">
  Status: <strong>RC</strong> · Build <strong>261230007</strong> (versionCode 160) · Android (Kotlin + Jetpack Compose)
</p>

<p align="center">
  <a href="README.pl.md">Polski</a>
</p>

## Download and installation

- **Release:** [Portside Mobile RC-261230007](https://github.com/bartku-eu/Portside-Mobile/releases/tag/rc-261230007) (GitHub pre-release)
- **APK:** `Portside-RC-261230007.apk`
- **Requirement:** Android 8.0 or newer (API 26+)
- **SHA-256:** `f58b02b549f1e4de37f553c0e2eb79db1cd9e6372b1784825e2d39cc2d383118`

Installation on the phone:
1. Open the release page in the phone browser and download `Portside-RC-261230007.apk`.
2. When prompted, enable **Install unknown apps** for the browser.
3. Open the downloaded APK and confirm installation.

If an earlier Beta/debug build is installed, export a JSON backup in Settings, uninstall it first, and then install this RC — the release APK is signed with a new release key, so Android cannot update over the debug-signed build.

## Screenshots

Roborazzi JVM screenshots (light/dark, PL/EN).

| Dashboard — dark | Dashboard — light |
| :---: | :---: |
| <img src="app/screenshots/dashboard_dark.png" width="250" alt="Dashboard dark"> | <img src="app/screenshots/dashboard_light.png" width="250" alt="Dashboard light"> |

| SSH terminal | SFTP files |
| :---: | :---: |
| <img src="app/screenshots/terminal_connected_dark.png" width="250" alt="SSH terminal"> | <img src="app/screenshots/files_favorites_search_dark.png" width="250" alt="SFTP files"> |

| Host form | Settings |
| :---: | :---: |
| <img src="app/screenshots/host_form_edit_light.png" width="250" alt="Host form"> | <img src="app/screenshots/settings_light.png" width="250" alt="Settings"> |

## Features

- **Dashboard and hosts:** host groups, search, `Online` / `Offline` / `All` filters, `LAN` / `Tailscale` route badges, pull-to-refresh and an add-host FAB.
- **Connections:** TCP availability checks with fallback address, LAN/Tailscale route selection, multiple parallel SSH sessions (Termux modules + SSHJ), password or private key, Known Hosts with `SHA256` fingerprint verification.
- **Terminal:** active-session manager, font size (10–24 sp), pinch-to-zoom, collapsible Extra Keys bar (`CTRL`/`ALT`, Paste, Snippets, navigation), theme-matched terminal palette and a foreground service keeping sessions alive.
- **SFTP:** multiple background sessions, breadcrumb navigation, recursive search, favourite files/folders, hidden files, SAF upload/download, rename, delete and text editing up to 1 MB.
- **Wake-on-LAN and power:** direct WoL, relay through another SSH host with `{mac}`, `{broadcast}`, `{port}` placeholders, and confirmed Sleep/Restart/Power-off actions.
- **Security and data:** Room v5 (hosts, snippets, Known Hosts, favourites), DataStore, Android Keystore (AES-256-GCM) for passwords and keys, Ed25519 key generator, key import, biometric lock, JSON backup/import with optional encryption.
- **Extras:** snippets, app shortcuts (SSH/SFTP and active sessions), light/dark/system themes, PL/EN localization and an Information section (app panel plus BARTKU.EU author panel).

## Tech stack

| Area | Details |
| --- | --- |
| Language | Kotlin 2.4.21, Jetpack Compose (BOM 2026.08.00), Material 3 |
| Android | `minSdk 26`, `targetSdk 36`, `compileSdk 37`, build-tools 36 |
| Build | Gradle 9.7.1 wrapper, Android Gradle Plugin 9.3.1, JDK 21 |
| Modules | `app`, `data`, `ssh`, `terminal-emulator`, `terminal-view` |
| Tests | JUnit, Robolectric, ViewModel tests, SSHJ integration with local SSHD, Roborazzi screenshots |

## Build and tests

Point `ANDROID_HOME` or an untracked `local.properties` at the Android SDK.

```bash
python3 tools/allocate_build_id.py --phase RC
./gradlew :app:assembleDebug

./gradlew :data:testDebugUnitTest :ssh:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true -Proborazzi.test.verify=false
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. JVM tests and screenshots run on Linux without an emulator; APK installation and real-device behaviour are verified by the owner on a phone. Release builds require a release keystore configuration outside the repository (`PORTSIDE_KEYSTORE_PROPERTIES` pointing to `keystore.properties`).

## Limitations

- This is a **pre-release RC**; real-phone verification is still in progress.
- JVM tests and Roborazzi screenshots do not cover system bars, keyboard, TalkBack, vendor-specific behaviour, real DPI or performance.
- Upgrading from a debug-signed Beta build requires uninstalling the old app (and exporting a backup first).

## Documentation

[Project.md](Project.md) · [Release.md](Release.md) · [Structure.md](Structure.md) · [Github.md](Github.md) · [Design.md](Design.md) · [Environment.md](Environment.md) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) · [profiles/kotlin-android.md](profiles/kotlin-android.md)

## License

MIT — see [LICENSE](LICENSE). Third-party libraries and Termux components keep their own licenses.

**Author:** BARTKU.EU · [bartku.eu](https://bartku.eu) · [github.bartku.eu](https://github.bartku.eu) · © 2026 Bartosz Kuźduba
