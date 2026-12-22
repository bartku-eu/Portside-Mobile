<p align="center">
  <img src="assets/brand/png/Portside-256.png" width="148" alt="Portside logo" />
</p>

<h1 align="center">Portside Mobile</h1>

<p align="center">Prywatna, lokalna aplikacja Android do zarządzania homelabem przez SSH, SFTP i Wake-on-LAN.</p>

## Status

**Etap 3/4 — Beta** (Kotlin + Jetpack Compose, Android).

Zaimplementowany zakres:

- fundament Gradle i pięć modułów aplikacji (`:app`, `:data`, `:ssh`, `:terminal-emulator`, `:terminal-view`);
- **ikona aplikacji i splash screen** według trybu systemowego: jasne/ciemne tło ikony z delikatnym gradientem oraz splash screen z samym logo (bez tła), przeskalowanym z zapasem, aby nie zostało przycięte;
- Material 3 z motywami ciemnym, jasnym i systemowym, polską i angielską lokalizacją oraz ikoną z dostarczonych zasobów marki;
- nawigacja główna przez szufladę (hamburger) zamiast dolnego paska, z Ustawieniami na dole szuflady, pełnoszerokim podświetleniem aktywnej pozycji i łagodnymi przejściami fade;
- spójne, wyrównane przyciski akcji na kartach hostów oraz menu `⋮` w linii statusu;
- ujednolicone ekrany wyboru hosta SSH/SFTP (ten sam top bar bez separatora, dodawanie hosta przez FAB `+` w prawym dolnym rogu, odświeżanie listy gestem przeciągnięcia w dół, lupa obok licznika sesji rozwijająca pole wyszukiwania hostów po nazwie, adresie, grupie lub `adres:port`, bez zbędnych opisów i skrótu do Dashboardu, hosty pogrupowane w kategorie `HOMELAB & LAN` / `TAILSCALE` z możliwością zwijania/rozwijania sekcji strzałką, kropka statusu online/offline/sprawdzanie zamiast przycisku `Połącz` — cała karta jest klikalna); `Sesje` w szufladzie zawsze wraca do wyboru hosta, wybór hosta zawsze tworzy nową sesję, a ikona warstw z licznikiem aktywnych sesji (badge) otwiera listę otwartych sesji;
- Room v5 (migracje 1→2, 2→3, 3→4, 4→5) dla hostów, snippetów, zaufanych kluczy hostów (Known Hosts) i ulubionych plików SFTP, DataStore dla ustawień, Android Keystore (AES-256-GCM) dla haseł i kluczy prywatnych;
- Dashboard z grupami, wyszukiwaniem rozwijanym ikoną lupy w top barze, kompaktowymi klikalnymi kafelkami filtrów `Online` / `Offline` / `Wszystkie` (licznik + kropka + etykieta w jednej linii) pokazywanymi/ukrywanymi ikoną filtra (ikona filtra przed lupą, lupa skrajnie po prawej; stan zapamiętywany w DataStore), odświeżaniem gestem i przyciskiem FAB do dodawania hosta; przyciski `Terminal` i `Pliki (SFTP)` pokazują licznik otwartych sesji danego hosta i rozwijają menu z listą sesji (z `X` do szybkiego zamykania) oraz opcją otwarcia nowej sesji; sidebar pokazuje liczniki otwartych sesji terminala przy `Sesje` i sesji SFTP przy `Pliki`;
- dodawanie, edycja i usuwanie hostów z walidacją oraz szyfrowanym przechowywaniem poświadczeń;
- sprawdzanie dostępności TCP z adresem zapasowym (opcjonalny port zapasowy) i konfigurowalnym timeoutem; inteligentny wybór trasy LAN/Tailscale (krótki równoległy test, preferencja LAN, zapamiętanie trasy) oraz plakietka `LAN` / `Tailscale` przy statusie ONLINE na karcie hosta;
- bezpośredni Wake-on-LAN z odpytywaniem statusu co 2 sekundy przez maksymalnie 60 sekund;
- wiele równoległych sesji SSH opartych na modułach Termuxa i bibliotece SSHJ, z hasłem lub kluczem prywatnym, przełączanych przez menedżer aktywnych sesji; automatyczne nazwy `Sesja 1`, `Sesja 2`… z możliwością zmiany nazwy tylko na czas otwartej sesji;
- szybkie dodawanie kolejnej sesji z nagłówka terminala, zamykanie pojedynczych sesji i „Rozłącz wszystkie”;
- zmiana rozmiaru czcionki terminala z poziomu nagłówka oraz w Ustawieniach (10–24 sp), niezależny pinch-to-zoom;
- kompaktowy, zwijany dwurzędowy pasek Extra Keys bez poziomego przewijania (uchwyt reaguje na stuknięcie oraz przeciągnięcie w dół/w górę) ze sticky `CTRL`/`ALT`, `Wklej` i `Snippety` jako kompaktowe przyciski tekstowe, stałymi odstępami 3 dp i elastycznymi szerokościami klawiszy, dwurzędowym klastrem nawigacji (`PGUP`, `↑`, `PGDN` / `←`, `↓`, `→`), paletą wszystkich kombinacji `Ctrl` (m.in. `Ctrl+C`, `Ctrl+D`, `Ctrl+O`, `Ctrl+X`) otwieraną długim `CTRL` oraz bezpiecznym wklejaniem wielowierszowym (bracketed paste, podgląd gdy niedostępny);
- paleta terminala automatycznie dopasowana do motywu: ciemna (tło `#0F172A`, jasny tekst, cyanowy kursor) i jasna (tło `#F8FAFC`, ciemny tekst `#0F172A`, kursor `#0369A1`), z kolorami ANSI i zaznaczeniem dopasowanymi do kontrastu;
- Ustawienia z rozwijanymi wierszami wyboru (jedna linia z aktualną wartością, po kliknięciu lista opcji z radio buttonami);
- usługa pierwszoplanowa z cichym powiadomieniem i akcją „Rozłącz wszystkie”, blokadą uśpienia CPU tylko przy aktywnych sesjach i keep-alive co 20 s;
- **WoL Relay** przez inny host SSH z konfigurowalnym poleceniem i automatycznymi placeholderami `{mac}`, `{broadcast}` i `{port}` (domyślnie `wakeonlan -i {broadcast} -p {port} {mac}`);
- **akcje zasilania** (`Uśpij`, `Restart`, `Wyłącz`) z konfigurowalnymi poleceniami SSH i obowiązkowym potwierdzeniem;
- **snippety** zapisywane w Room, z możliwością wstawienia do terminala z Enterem lub bez;
- **skróty aplikacji (długie przytrzymanie ikony)**: stałe `SSH` (nowa sesja SSH) i `SFTP` (nowa sesja SFTP) oraz dynamiczne skróty aktywnych sesji z etykietą `nazwa sesji · host` (`Produkcja · Debian`, `Testy · Homeport`), znikające po zamknięciu sesji; obsługa zimnego startu, `onNewIntent`, blokady biometrycznej i wygasłych skrótów;
- **menedżer plików SFTP**: wiele równoczesnych sesji SFTP w tle (także kilka do tego samego hosta), każda z własnym folderem i nazwą (`Sesja 1`, `Sesja 2`… z możliwością zmiany nazwy w arkuszu sesji), wybór i zamykanie sesji z arkusza pod ikoną warstw z plakietką, sesje zostają otwarte po przejściu na terminal/dashboard i po powrocie do wyboru serwera; zwykłe kliknięcie `Pliki` w szufladzie wraca do aktywnej sesji i folderu, długie przytrzymanie otwiera wybór serwera, a plakietka z liczbą otwartych sesji SFTP jest widoczna po prawej stronie pozycji `Pliki` w szufladzie; w przypadku zerwania połączenia w tle operacje listowania automatycznie ponawiają połączenie SFTP; skróty w obie strony między terminalem a plikami tego samego hosta; nawigacja: jednoliniowy, poziomo przewijany breadcrumb z klikalnymi segmentami otwierającymi katalogi nadrzędne; systemowy Back w podfolderach idzie do folderu nadrzędnego, w katalogu HOME wychodzi do listy serwerów (sesje zostają w tle), UP kliknięty idzie do rodzica, a długo przytrzymany wraca do HOME; odświeżanie folderu gestem przeciągnięcia w dół (bez przycisku refresh w belce), rozwijany FAB z akcjami `Wyślij plik`, `Nowy folder`, `Nowy plik`, `Szukaj` (rekurencyjne wyszukiwanie w bieżącym folderze i podfolderach, pole pod nagłówkiem, wyniki ze ścieżką względną), `Ulubione` i `Ukryte pliki` (domyślnie ukryte pliki z kropką; stan w DataStore; animowane wysuwanie MiniFAB-ów, delikatny scrim + blur na Androidzie 12+), informacje o dacie, rozmiarze i uprawnieniach pliku (`rw-r--r--`), zaokrąglone menu akcji zakotwiczone przy `⋮` (w tym `Kopiuj ścieżkę`), **ulubione pliki i foldery** (dodawanie/usuwanie z menu `⋮`, gwiazdka przy wierszu i widok `Ulubione` z MiniFAB-a zamiast gwiazdki w top barze; w nagłówku ulubionych lupa rozwija wyszukiwanie po nazwie i ścieżce, a systemowy Wstecz zamyka najpierw pole wyszukiwania; zapis w Room per host), wysyłanie i pobieranie przez SAF, zmiana nazwy, usuwanie oraz edycja plików tekstowych do 1 MB;
- **generator kluczy SSH Ed25519** z kluczem publicznym w formacie OpenSSH, szyfrowanym przechowywaniem klucza prywatnego i kopiowaniem obu kluczy do schowka; import klucza prywatnego hosta z pliku (`.pem`, `id_ed25519`, `id_rsa`) przez SAF w formularzu hosta;
- **Known Hosts**: weryfikacja klucza hosta przy pierwszym połączeniu z dialogiem odcisku `SHA256`, ostrzeżenie i ponowne potwierdzenie po zmianie klucza (dla terminala, SFTP, Relay i akcji zasilania) oraz lista zaufanych hostów w Ustawieniach z możliwością usunięcia wpisu;
- **blokada biometryczna** całej aplikacji (`BiometricPrompt`, biometria lub blokada ekranu), włączana w Ustawieniach, z ponownym blokowaniem po przejściu w tło;
- **backup/import JSON** hostów i snippetów przez SAF, z opcjonalnym szyfrowaniem hasłem (PBKDF2-HMAC-SHA256 + AES-256-GCM) i zachowaniem połączeń Relay po imporcie;
- sekcja **Autor** w Ustawieniach (BARTKU Dev Studio, linki społecznościowe, copyright i stopka Build ID);
- testy JUnit/Robolectric, testy ViewModeli, testy weryfikacji kluczy hosta, integracyjny test SSHJ z lokalnym serwerem SSHD i zrzuty ekranu Roborazzi (PL/EN, ciemny/jasny).

Wszystkie funkcje etapów 3 i 4 są wdrożone w fazie Beta. Zmiana fazy na RC wymaga testów właściciela na telefonie i jego wyraźnej zgody; pakowanie wydania wymaga osobnej akceptacji. Szczegóły znajdują się w [`Project.md`](Project.md).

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
python3 tools/allocate_build_id.py --phase Beta
./gradlew :app:assembleDebug
```

APK debug trafia do `app/build/outputs/apk/debug/app-debug.apk`. Faza Pre-Alpha nie tworzy pakietu w `Releases/`; pakiety Beta/RC/RTM wymagają zgody właściciela.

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
app/                 UI Compose, nawigacja, ViewModele, terminal, usługa sesji, testy
data/                Room, DataStore, Keystore, repozytoria i walidacja hostów
ssh/                 probe TCP, Magic Packet UDP, SSHJ, sesja terminala i test SSHD
terminal-emulator/   źródła Termux terminal-emulator (Apache 2.0) + most sesji
terminal-view/       źródła Termux terminal-view (Apache 2.0)
assets/brand/        dostarczone oryginalne logo PNG i ICO
assets/licenses/     teksty licencji bibliotek zewnętrznych
profiles/            profile technologiczne
tools/               przydzielanie Build ID i skrypt toolchainu
```

Zasady pracy, wydań, repozytorium i projektowania opisują pliki `AGENTS.md`, `Release.md`, `Github.md`, `Design.md`, `Environment.md` i `Project.md`. Licencja aplikacji nie została jeszcze wybrana. Informacje o bibliotekach zewnętrznych znajdują się w [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Autor

**BARTKU Dev Studio** · Copyright 2026 by Bartku

- GitHub: [github.com/baciany](https://github.com/baciany)
- Pinterest, Facebook i X: linki pojawią się po udostępnieniu adresów profili.
