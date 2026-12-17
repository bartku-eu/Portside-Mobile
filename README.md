<p align="center">
  <img src="assets/brand/png/Portside-256.png" width="148" alt="Portside logo" />
</p>

<h1 align="center">Portside Mobile</h1>

<p align="center">Prywatna, lokalna aplikacja Android do zarządzania homelabem przez SSH, SFTP i Wake-on-LAN.</p>

## Status

**Etap 1 — Pre-Alpha** (Kotlin + Jetpack Compose, Android).

Zaimplementowany zakres:

- fundament Gradle i cztery moduły aplikacji (`:app`, `:data`, `:ssh` oraz przygotowane pod etap 2 `:terminal-emulator` i `:terminal-view`);
- Material 3 z motywami ciemnym, jasnym i systemowym, polską i angielską lokalizacją oraz ikoną z dostarczonych zasobów marki;
- nawigacja główna przez szufladę (hamburger) zamiast dolnego paska, co zostawia więcej miejsca na treść;
- Room v1 dla hostów, DataStore dla ustawień, Android Keystore (AES-256-GCM) dla haseł i kluczy prywatnych;
- Dashboard z grupami, wyszukiwaniem, podsumowaniem statusów, odświeżaniem gestem i przyciskiem FAB do dodawania hosta;
- dodawanie, edycja i usuwanie hostów z walidacją oraz szyfrowanym przechowywaniem poświadczeń;
- sprawdzanie dostępności TCP z adresem zapasowym i konfigurowalnym timeoutem;
- bezpośredni Wake-on-LAN z odpytywaniem statusu co 2 sekundy przez maksymalnie 60 sekund;
- sekcja **Autor** w Ustawieniach (BARTKU Dev Studio, linki społecznościowe, copyright i stopka Build ID);
- testy JUnit/Robolectric, testy ViewModeli i zrzuty ekranu Roborazzi.

Terminal SSH, SFTP, Relay WoL, snippety i akcje zasilania są zaplanowane na kolejne etapy. Szczegóły znajdują się w [`Project.md`](Project.md).

## Stos i wymagania

- JDK 21
- Android SDK: `compileSdk 37`, `minSdk 26`, `targetSdk 36`, build-tools 36
- Gradle 9.7.1 (wrapper w repozytorium), Android Gradle Plugin 9.3.1, Kotlin 2.4.21, Compose BOM 2026.08.00
- Python 3.10+ do przydzielania Build ID

Projekt nie wymaga emulatora. Testy JVM i zrzuty ekranu działają na Linuksie; instalację APK i zachowanie aplikacji sprawdza właściciel na telefonie.

## Budowanie

Wskaż SDK Androida przez `ANDROID_HOME` albo niewersjonowany `local.properties`:

```properties
sdk.dir=/workspace/android-sdk
```

Każda próba kompilacji otrzymuje nowy Build ID. Przed uruchomieniem Gradle:

```bash
python3 tools/allocate_build_id.py --phase Pre-Alpha
./gradlew :app:assembleDebug
```

APK debug trafia do `app/build/outputs/apk/debug/app-debug.apk`. Pre-Alpha nie tworzy pakietu w `Releases/`.

## Testy i zrzuty ekranu

```bash
# testy jednostkowe i weryfikacja zapisanych zrzutów ekranu
./gradlew :data:testDebugUnitTest :ssh:testDebugUnitTest :app:testDebugUnitTest

# ponowne wygenerowanie zrzutów po świadomej zmianie wyglądu
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true -Proborazzi.test.verify=false
```

Zapisane wzorce ekranów znajdują się w `app/screenshots/`. Testy JVM nie zastępują weryfikacji na prawdziwym telefonie: nie sprawdzają systemowych pasków, klawiatury, TalkBack ani zachowania producenta urządzenia.

## Struktura

```text
app/                 UI Compose, nawigacja, ViewModele, zasoby i testy
data/                Room, DataStore, Keystore, repozytoria i walidacja hostów
ssh/                 probe TCP, Magic Packet UDP i bramy sieciowe
terminal-emulator/   moduł zarezerwowany pod źródła Termuxa (etap 2)
terminal-view/       moduł zarezerwowany pod widok terminala (etap 2)
assets/brand/        dostarczone oryginalne logo PNG i ICO
profiles/            profile technologiczne
tools/               przydzielanie Build ID i skrypt toolchainu
```

Zasady pracy, wydań, repozytorium i projektowania opisują pliki `AGENTS.md`, `Release.md`, `Github.md`, `Design.md`, `Environment.md` i `Project.md`. Licencja aplikacji nie została jeszcze wybrana.

## Autor

**BARTKU Dev Studio** · Copyright 2026 by Bartku

- GitHub: [github.com/baciany](https://github.com/baciany)
- Pinterest, Facebook i X: linki pojawią się po udostępnieniu adresów profili.
