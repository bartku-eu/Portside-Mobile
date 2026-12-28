<p align="center">
  <img src="assets/brand/png/Portside-256.png" width="148" alt="Portside Mobile logo" />
</p>

<h1 align="center">Portside Mobile</h1>

<p align="center">
  <strong>PL:</strong> Prywatna, lokalna aplikacja Android do zarządzania homelabem przez SSH, SFTP i Wake-on-LAN.<br />
  <strong>EN:</strong> A private, local Android app for managing a homelab over SSH, SFTP and Wake-on-LAN.
</p>

<p align="center">
  Status: <strong>Beta</strong> (etap 3/4) · Build <strong>261222008</strong> · Android (Kotlin + Jetpack Compose)
</p>

## Zrzuty ekranu / Screenshots

Zrzuty wygenerowane przez Roborazzi na JVM (jasny/ciemny motyw, PL/EN) / Roborazzi JVM screenshots (light/dark, PL/EN).

| Dashboard — ciemny / dark | Dashboard — jasny / light |
| :---: | :---: |
| <img src="app/screenshots/dashboard_dark.png" width="250" alt="Dashboard dark"> | <img src="app/screenshots/dashboard_light.png" width="250" alt="Dashboard light"> |

| Terminal SSH | Pliki SFTP / SFTP files |
| :---: | :---: |
| <img src="app/screenshots/terminal_connected_dark.png" width="250" alt="Terminal SSH"> | <img src="app/screenshots/files_favorites_search_dark.png" width="250" alt="SFTP files"> |

| Formularz hosta / Host form | Ustawienia / Settings |
| :---: | :---: |
| <img src="app/screenshots/host_form_edit_light.png" width="250" alt="Host form"> | <img src="app/screenshots/settings_light.png" width="250" alt="Settings"> |

## Funkcje / Features

### Polski

- **Dashboard i hosty:** grupy hostów, wyszukiwanie, filtry `Online` / `Offline` / `Wszystkie`, kafelki z trasą `LAN` / `Tailscale`, odświeżanie gestem i FAB dodawania hosta.
- **Połączenia:** sprawdzanie dostępności TCP z adresem zapasowym, wybór trasy LAN/Tailscale, wiele równoległych sesji SSH (moduły Termuxa + SSHJ), hasło lub klucz prywatny, Known Hosts z weryfikacją odcisku `SHA256`.
- **Terminal:** menedżer aktywnych sesji, zmiana rozmiaru czcionki (10–24 sp), pinch-to-zoom, zwijany pasek Extra Keys (`CTRL`/`ALT`, `Wklej`, `Snippety`, nawigacja), paleta terminala dopasowana do motywu, usługa pierwszoplanowa utrzymująca sesje.
- **SFTP:** wiele równoczesnych sesji w tle, breadcrumb, wyszukiwanie rekurencyjne, ulubione pliki/foldery, ukryte pliki, wysyłanie/pobieranie przez SAF, zmiana nazwy, usuwanie i edycja plików tekstowych do 1 MB.
- **Wake-on-LAN i zasilanie:** bezpośredni WoL, relay przez inny host SSH z placeholderami `{mac}`, `{broadcast}`, `{port}`, akcje `Uśpij`, `Restart`, `Wyłącz` z potwierdzeniem.
- **Bezpieczeństwo i dane:** Room v5 (hosty, snippety, Known Hosts, ulubione), DataStore, Android Keystore (AES-256-GCM) dla haseł i kluczy, generator kluczy Ed25519, import klucza z pliku, blokada biometryczna, backup/import JSON z opcjonalnym szyfrowaniem.
- **Dodatki:** snippets, skróty aplikacji (SSH/SFTP i aktywne sesje), motywy ciemny/jasny/systemowy, lokalizacja PL/EN, sekcja Autor.

### English

- **Dashboard and hosts:** host groups, search, `Online` / `Offline` / `All` filters, `LAN` / `Tailscale` route badges, pull-to-refresh and an add-host FAB.
- **Connections:** TCP availability checks with fallback address, LAN/Tailscale route selection, multiple parallel SSH sessions (Termux modules + SSHJ), password or private key, Known Hosts with `SHA256` fingerprint verification.
- **Terminal:** active-session manager, font size (10–24 sp), pinch-to-zoom, collapsible Extra Keys bar (`CTRL`/`ALT`, Paste, Snippets, navigation), theme-matched terminal palette and a foreground service keeping sessions alive.
- **SFTP:** multiple background sessions, breadcrumb navigation, recursive search, favourite files/folders, hidden files, SAF upload/download, rename, delete and text editing up to 1 MB.
- **Wake-on-LAN and power:** direct WoL, relay through another SSH host with `{mac}`, `{broadcast}`, `{port}` placeholders, and confirmed Sleep/Restart/Power-off actions.
- **Security and data:** Room v5 (hosts, snippets, Known Hosts, favourites), DataStore, Android Keystore (AES-256-GCM) for passwords and keys, Ed25519 key generator, key import, biometric lock, JSON backup/import with optional encryption.
- **Extras:** snippets, app shortcuts (SSH/SFTP and active sessions), light/dark/system themes, PL/EN localization and an Author section.

## Technologia / Tech stack

| Obszar / Area | Szczegóły / Details |
| --- | --- |
| Język / Language | Kotlin 2.4.21, Jetpack Compose (BOM 2026.08.00), Material 3 |
| Android | `minSdk 26`, `targetSdk 36`, `compileSdk 37`, build-tools 36 |
| Build | Gradle 9.7.1 wrapper, Android Gradle Plugin 9.3.1, JDK 21 |
| Moduły / Modules | `app`, `data`, `ssh`, `terminal-emulator`, `terminal-view` |
| Testy / Tests | JUnit, Robolectric, ViewModel tests, SSHJ integration with local SSHD, Roborazzi screenshots |

## Budowanie i testy / Build and tests

Wskaż SDK Androida przez `ANDROID_HOME` lub niewersjonowany `local.properties` (`sdk.dir=/workspace/android-sdk`). / Point `ANDROID_HOME` or an untracked `local.properties` at the Android SDK.

```bash
python3 tools/allocate_build_id.py --phase Beta
./gradlew :app:assembleDebug

./gradlew :data:testDebugUnitTest :ssh:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true -Proborazzi.test.verify=false
```

**PL:** APK debug trafia do `app/build/outputs/apk/debug/app-debug.apk`. Testy JVM i zrzuty działają na Linuksie bez emulatora; instalację APK i zachowanie aplikacji sprawdza właściciel na telefonie.

**EN:** The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. JVM tests and screenshots run on Linux without an emulator; APK installation and real-device behaviour are verified by the owner on a phone.

## Ograniczenia / Limitations

- **PL:** Wszystkie funkcje etapów 3 i 4 są w fazie Beta. Zmiana na RC wymaga testów na prawdziwym telefonie i zgody właściciela. Testy JVM nie sprawdzają systemowych pasków, klawiatury, TalkBack ani zachowania producenta urządzenia.
- **EN:** All stage 3 and 4 features are in Beta. Moving to RC requires real-phone testing and owner approval. JVM tests do not cover system bars, keyboard, TalkBack or vendor-specific behaviour.

## Dokumentacja / Documentation

[Project.md](Project.md) · [Release.md](Release.md) · [Structure.md](Structure.md) · [Github.md](Github.md) · [Design.md](Design.md) · [Environment.md](Environment.md) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) · [profiles/kotlin-android.md](profiles/kotlin-android.md)

## Licencja / License

MIT — zobacz [LICENSE](LICENSE). / MIT — see [LICENSE](LICENSE). Biblioteki zewnętrzne i komponenty Termux zachowują własne licencje / third-party libraries and Termux components keep their own licenses.

**Autor / Author:** BARTKU Dev Studio · [github.com/bartku-eu](https://github.com/bartku-eu) · © 2026 Bartosz Kuźduba
