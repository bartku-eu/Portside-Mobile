<p align="center">
  <img src="assets/brand/png/Portside-256.png" width="148" alt="Logo Portside Mobile" />
</p>

<h1 align="center">Portside Mobile</h1>

<p align="center">
  Prywatna, lokalna aplikacja Android do zarządzania homelabem przez SSH, SFTP i Wake-on-LAN.
</p>

<p align="center">
  Status: <strong>RC</strong> · Build <strong>261230007</strong> (versionCode 160) · Android (Kotlin + Jetpack Compose)
</p>

<p align="center">
  <a href="README.md">English</a>
</p>

## Pobieranie i instalacja

- **Wydanie:** [Portside Mobile RC-261230007](https://github.com/bartku-eu/Portside-Mobile/releases/tag/rc-261230007) (GitHub pre-release)
- **APK:** `Portside-RC-261230007.apk`
- **Wymagania:** Android 8.0 lub nowszy (API 26+)
- **SHA-256:** `f58b02b549f1e4de37f553c0e2eb79db1cd9e6372b1784825e2d39cc2d383118`

Instalacja na telefonie:
1. Otwórz stronę wydania w przeglądarce telefonu i pobierz `Portside-RC-261230007.apk`.
2. Po pojawieniu się monitu włącz **Instaluj nieznane aplikacje** dla przeglądarki.
3. Otwórz pobrany plik APK i potwierdź instalację.

Jeśli zainstalowana jest wcześniejsza wersja Beta/debug, najpierw wykonaj eksport backupu JSON w Ustawieniach i odinstaluj ją — RC jest podpisana nowym kluczem wydawniczym, więc Android nie zainstaluje jej jako aktualizacji nad wersją debug.

## Zrzuty ekranu

Zrzuty wygenerowane przez Roborazzi na JVM (jasny/ciemny motyw, PL/EN).

| Dashboard — ciemny | Dashboard — jasny |
| :---: | :---: |
| <img src="app/screenshots/dashboard_dark.png" width="250" alt="Dashboard w ciemnym motywie"> | <img src="app/screenshots/dashboard_light.png" width="250" alt="Dashboard w jasnym motywie"> |

| Terminal SSH | Pliki SFTP |
| :---: | :---: |
| <img src="app/screenshots/terminal_connected_dark.png" width="250" alt="Terminal SSH"> | <img src="app/screenshots/files_favorites_search_dark.png" width="250" alt="Pliki SFTP"> |

| Formularz hosta | Ustawienia |
| :---: | :---: |
| <img src="app/screenshots/host_form_edit_light.png" width="250" alt="Formularz hosta"> | <img src="app/screenshots/settings_light.png" width="250" alt="Ustawienia"> |

## Funkcje

- **Dashboard i hosty:** grupy hostów, wyszukiwanie, filtry `Online` / `Offline` / `Wszystkie`, kafelki z trasą `LAN` / `Tailscale`, odświeżanie gestem i FAB dodawania hosta.
- **Połączenia:** sprawdzanie dostępności TCP z adresem zapasowym, wybór trasy LAN/Tailscale, wiele równoległych sesji SSH (moduły Termuxa + SSHJ), hasło lub klucz prywatny, Known Hosts z weryfikacją odcisku `SHA256`.
- **Terminal:** menedżer aktywnych sesji, zmiana rozmiaru czcionki (10–24 sp), pinch-to-zoom, zwijany pasek Extra Keys (`CTRL`/`ALT`, `Wklej`, `Snippety`, nawigacja), paleta terminala dopasowana do motywu, usługa pierwszoplanowa utrzymująca sesje.
- **SFTP:** wiele równoczesnych sesji w tle, breadcrumb, wyszukiwanie rekurencyjne, ulubione pliki/foldery, ukryte pliki, wysyłanie/pobieranie przez SAF, zmiana nazwy, usuwanie i edycja plików tekstowych do 1 MB.
- **Wake-on-LAN i zasilanie:** bezpośredni WoL, relay przez inny host SSH z placeholderami `{mac}`, `{broadcast}`, `{port}`, akcje `Uśpij`, `Restart`, `Wyłącz` z potwierdzeniem.
- **Bezpieczeństwo i dane:** Room v5 (hosty, snippety, Known Hosts, ulubione), DataStore, Android Keystore (AES-256-GCM) dla haseł i kluczy, generator kluczy Ed25519, import klucza z pliku, blokada biometryczna, backup/import JSON z opcjonalnym szyfrowaniem.
- **Dodatki:** snippets, skróty aplikacji (SSH/SFTP i aktywne sesje), motywy ciemny/jasny/systemowy, lokalizacja PL/EN, sekcja INFORMACJE (panel aplikacji i panel autora BARTKU.EU).

## Technologia

| Obszar | Szczegóły |
| --- | --- |
| Język | Kotlin 2.4.21, Jetpack Compose (BOM 2026.08.00), Material 3 |
| Android | `minSdk 26`, `targetSdk 36`, `compileSdk 37`, build-tools 36 |
| Build | Gradle 9.7.1 wrapper, Android Gradle Plugin 9.3.1, JDK 21 |
| Moduły | `app`, `data`, `ssh`, `terminal-emulator`, `terminal-view` |
| Testy | JUnit, Robolectric, ViewModel tests, SSHJ integration z lokalnym SSHD, zrzuty Roborazzi |

## Budowanie i testy

Wskaż SDK Androida przez `ANDROID_HOME` lub niewersjonowany `local.properties` (`sdk.dir=/workspace/android-sdk`).

```bash
python3 tools/allocate_build_id.py --phase RC
./gradlew :app:assembleDebug

./gradlew :data:testDebugUnitTest :ssh:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true -Proborazzi.test.verify=false
```

APK debug trafia do `app/build/outputs/apk/debug/app-debug.apk`. Testy JVM i zrzuty działają na Linuksie bez emulatora; instalację APK i zachowanie aplikacji sprawdza właściciel na telefonie. Budowa wydania wymaga konfiguracji klucza poza repozytorium (`PORTSIDE_KEYSTORE_PROPERTIES` wskazujące `keystore.properties`).

## Ograniczenia

- To **pre-release RC**; weryfikacja na prawdziwym telefonie jest nadal w toku.
- Testy JVM i zrzuty Roborazzi nie sprawdzają systemowych pasków, klawiatury, TalkBack, zachowania producenta urządzenia, rzeczywistego DPI ani wydajności.
- Aktualizacja z wersji Beta podpisanej kluczem debug wymaga odinstalowania starej aplikacji (najpierw eksport backupu).

## Dokumentacja

[Project.md](Project.md) · [Release.md](Release.md) · [Structure.md](Structure.md) · [Github.md](Github.md) · [Design.md](Design.md) · [Environment.md](Environment.md) · [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) · [profiles/kotlin-android.md](profiles/kotlin-android.md)

## Licencja

MIT — zobacz [LICENSE](LICENSE). Biblioteki zewnętrzne i komponenty Termux zachowują własne licencje.

**Autor:** BARTKU.EU · [bartku.eu](https://bartku.eu) · [github.bartku.eu](https://github.bartku.eu) · © 2026 Bartosz Kuźduba
