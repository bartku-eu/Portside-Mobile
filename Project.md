# Project.md — Application Specification

> Complete this document for each new application. It is the
> project-specific product specification and the primary source of truth
> for what the agent is building. Be concrete: describe behaviour and
> expected outcomes, not only feature names.
>
> Universal working rules are in `AGENTS.md`; release rules in
> `Release.md`; layout in `Structure.md`; GitHub rules in `Github.md`;
> visual standards in `Design.md`; toolchain rules in `Environment.md`.

## 1. Application identity

- **Application name:** Portside Mobile
- **Installed application label:** `Portside`
- **Working name / codename:** `portside-mobile`
- **Gradle root project:** `PortsideMobile`
- **Short description:** Natywna aplikacja na Androida łącząca w jednym miejscu klienta SSH (wielosesyjnego), przeglądarkę plików SFTP, monitoring statusu hostów (LAN / Tailscale), Wake-on-LAN (w tym przez hosta pośredniczącego) oraz szybkie akcje zasilania (sleep / reboot / poweroff).
- **One-sentence purpose:** Zastąpienie kilku osobnych aplikacji (Termius, Wake-on-LAN, klient SFTP) jednym szybkim, lokalnym i bezabonamentowym narzędziem do zarządzania domowymi serwerami i komputerami.
- **Problem being solved:** Konieczność płacenia abonamentu w Termiusie za podstawowe funkcje (SFTP, snippety, wygodne zarządzanie hostami) oraz przełączanie się między osobnymi aplikacjami do wybudzania komputerów (WoL) i zarządzania nimi po SSH.
- **Target users:** Właściciel homelabu, administratorzy self-hosted, entuzjaści Linuxa/Tailscale.
- **Owner's intended use:** Codzienna administracja domowymi maszynami (np. Debian Mini PC, Raspberry Pi / Homeport, serwery NAS/Proxmox) z poziomu telefonu — zarówno w sieci lokalnej LAN, jak i zdalnie przez Tailscale.
- **Branding/logo supplied:** `assets/brand/png/Portside-*.png` (9 rozmiarów) oraz `assets/brand/ico/Portside*.ico` (8 plików). Ikona aplikacji i logo w UI są generowane z dostarczonych plików PNG; oryginały pozostają w `assets/brand/`.
- **Reference applications/products:** Termius (UI i UX terminala), Termux (silnik emulacji terminala), standardowe aplikacje Wake-on-LAN.

## 2. Stack and target platforms

Select exactly one stack.

- **Stack:**
  - [ ] Avalonia desktop (.NET)
  - [ ] MAUI Android (.NET)
  - [x] Kotlin + Jetpack Compose Android
- **Stack profile:** `profiles/kotlin-android.md`

| Target | Selected | Notes |
|---|---|---|
| Windows x64 | [ ] | Avalonia only |
| Android | [x] | Natywna aplikacja Kotlin + Jetpack Compose |
| Linux x64 (optional) | [ ] | Avalonia only |

- **Android package name / applicationId:** `com.bartku.portsidemobile`
- **Android namespace:** `com.bartku.portsidemobile`
- **APK base name:** `Portside`
- **Windows executable name:** N/A
- **Minimum Android version (minSdk):** 26 (Android 8.0)
- **Target Android version (targetSdk):** 36 (Android 16)
- **Compile SDK:** 37
- **Supported Windows versions:** N/A
- **Supported Linux distributions (if selected):** N/A
- **Deployment modes:** Release/Debug APK (lokalna instalacja)
- **Owner verification device(s):** Android phone (Samsung Galaxy S22 Ultra)

## 3. Scope and goals

### 3.1 Main goals

Stworzyć stabilną, szybką i bezpieczną aplikację mobilną działającą w 100% lokalnie (bez chmury i abonamentu), która pozwala sprawdzić stan maszyn, wybudzić je, połączyć się z nimi w wielu zakładkach terminala jednocześnie, zarządzać plikami przez SFTP oraz bezpiecznie je uśpić lub wyłączyć.

### 3.2 Must-have features

1. Dodawanie, edycja i usuwanie hostów (adres IP LAN lub MagicDNS/IP Tailscale, opcjonalny adres fallback, port, użytkownik, uwierzytelnianie hasłem lub kluczem SSH `Ed25519`/`RSA`).
2. Dashboard z listą hostów podzielonych na grupy (np. `HOMELAB & LAN`, `TAILSCALE`), sprawdzanie statusu Online/Offline przez szybki probe TCP na port SSH.
3. Obsługa Wake-on-LAN (Magic Packet UDP broadcast) dla hostów z włączoną opcją `wolEnabled` oraz opcja **WoL Relay** (wywołanie komendy `wakeonlan`/`etherwake` przez inny, działający 24/7 host SSH, np. Raspberry Pi — kluczowe dla Tailscale).
4. Natywny emulator terminala oparty na `terminal-emulator` + `terminal-view` z Termuxa z obsługą wielu równoległych sesji w zakładkach (tabs).
5. Dwurzędowy pasek dodatkowych klawiszy (Extra Keys Toolbar) nad klawiaturą systemową (`ESC`, `TAB`, `CTRL` sticky, `ALT` sticky, strzałki, `HOME`, `END`, `PGUP`, `PGDN`, `/`, `-`, `|`, `~`, `:`, `Ctrl+C`, `Ctrl+D`, Wklej, Snippety).
6. Szybkie akcje zasilania (`Uśpij`, `Restart`, `Wyłącz`) dostępne z karty hosta z obowiązkowym oknem potwierdzenia.
7. Przeglądarka plików SFTP (nawigacja po katalogach, pobieranie na telefon, wysyłanie z telefonu, tworzenie folderów, zmiana nazwy, usuwanie, podgląd/edycja małych plików tekstowych/konfiguracyjnych).
8. `ForegroundService` utrzymujący aktywne sesje SSH przy zminimalizowanej aplikacji lub zgaszonym ekranie.
9. Eksport i import konfiguracji hostów do pliku JSON (opcjonalnie zaszyfrowanego hasłem) jako lokalny backup.

### 3.3 Should-have features

1. Wbudowany generator kluczy SSH `Ed25519` z przyciskiem szybkiego kopiowania klucza publicznego (`~/.ssh/authorized_keys`).
2. System snippetów (zapisanych komend, np. `docker ps`, `htop`, restart usług) otwieranych z paska narzędzi terminala.
3. Weryfikacja odcisku klucza hosta (Known Hosts dialog) przy pierwszym połączeniu.
4. Opcjonalna blokada całej aplikacji biometrią (`BiometricPrompt`).

### 3.4 Later / out of scope

- Synchronizacja w chmurze / konta użytkowników.
- Protokół Mosh (możliwy do rozważenia w przyszłości).
- Port forwarding / tunele SSH z graficznym zarządzaniem.
- Wykresy obciążenia CPU/RAM na żywo na Dashboardzie (wystarczy status Online/Offline + opóźnienie TCP/ping).

### 3.5 Success definition

Użytkownik może otworzyć aplikację na telefonie poza domem (przez Tailscale), zobaczyć, że domowy serwer jest Offline, kliknąć „Obudź (WoL)” (wykonując relay przez Raspberry Pi), poczekać aż status zmieni się na Online, otworzyć dwie zakładki terminala (np. `htop` i `docker ps`), poprawić plik `docker-compose.yml` przez SFTP, a na koniec jednym kliknięciem (z potwierdzeniem) uśpić lub wyłączyć maszynę.

## 4. Users and workflows

Aplikacja jest przeznaczona dla jednego użytkownika (właściciela urządzenia). Wszystkie dane przechowywane są lokalnie na telefonie.

### Workflow 1: Wybudzenie wyłączonego serwera i połączenie SSH

- **Name:** Wake-on-LAN & Auto-Status Check
- **Starting point:** Dashboard — host `Debian Mini PC` ma status `OFFLINE` i `wolEnabled = true`.
- **User actions:** Użytkownik klika przycisk `Obudź (WoL)` na karcie hosta.
- **Application response:** Aplikacja wysyła Magic Packet (lokalny UDP broadcast lub przez skonfigurowany host Relay SSH). Przycisk zmienia stan na spinner („Budzenie…”), a aplikacja odpytuje port TCP 22 co 2 sekundy (max. 60 s).
- **Success result:** Status zmienia się na zielony `ONLINE`, pojawiają się przyciski `Terminal` i `Pliki (SFTP)`.
- **Error/empty/exception cases:** Jeśli host nie wstanie w ciągu 60 s, aplikacja przywraca przycisk `Obudź (WoL)` i wyświetla Snackbar z informacją o przekroczeniu czasu.

### Workflow 2: Praca w wielu sesjach terminala

- **Name:** Multi-session SSH Terminal
- **Starting point:** Dashboard — host jest `ONLINE`.
- **User actions:** Użytkownik klika `Terminal` na karcie pierwszego hosta, następnie w górnym pasku zakładek klika `+`, wybiera drugi host (lub ten sam), uruchamia komendy przy użyciu paska Extra Keys (`CTRL`, `TAB`, strzałki, `Snippety`).
- **Application response:** Aplikacja utrzymuje obie sesje w tle dzięki `ForegroundService`, umożliwia płynne przełączanie zakładek bez zrywania połączenia i nie przerywa pracy po zablokowaniu ekranu.
- **Success result:** Obie sesje pozostają aktywne do momentu ręcznego zamknięcia (`X`) lub błędu sieci.
- **Error/empty/exception cases:** W przypadku zerwania połączenia pojawia się banner z przyciskiem `Połącz ponownie`.

### Workflow 3: Szybka edycja konfiguracji przez SFTP

- **Name:** SFTP File Edit
- **Starting point:** Karta hosta -> `Pliki (SFTP)`.
- **User actions:** Użytkownik przechodzi do `/home/bartku/docker-compose/`, klika menu `⋮` przy pliku `docker-compose.yml`, wybiera `Edytuj`, wprowadza zmianę i klika `Zapisz`.
- **Application response:** Plik jest pobierany do pamięci/cache, otwierany w prostym edytorze tekstowym z czcionką monospace, a po zapisaniu wysyłany z powrotem na serwer.
- **Success result:** Toast potwierdzający zapis; plik na serwerze jest zaktualizowany.
- **Error/empty/exception cases:** Jeśli użytkownik nie ma uprawnień do zapisu, aplikacja wyświetla czytelny komunikat błędu SFTP (`Permission denied`) i nie nadpisuje lokalnej kopii.

### Workflow 4: Bezpieczne wyłączenie / uśpienie serwera

- **Name:** Power Control Action
- **Starting point:** Dashboard — host jest `ONLINE`.
- **User actions:** Użytkownik klika ikonę zasilania (`⏻`) na karcie hosta, wybiera `Uśpij` / `Restart` / `Wyłącz` i potwierdza w oknie dialogowym.
- **Application response:** Aplikacja wysyła skonfigurowaną komendę (np. `sudo systemctl suspend` lub `sudo poweroff`) przez krótkotrwałą sesję SSH exec i odświeża status hosta po kilku sekundach.
- **Success result:** Host przechodzi w stan `OFFLINE`.
- **Error/empty/exception cases:** Jeśli komenda zwróci błąd (np. brak uprawnień `sudo NOPASSWD`), aplikacja wyświetla treść `stderr` w komunikacie błędu.

## 5. Functional specification and application logic

### Module / feature: `HostManager & StatusMonitor`

- **Purpose:** Zarządzanie listą hostów, grupowanie oraz cykliczne sprawdzanie ich dostępności.
- **Inputs:** Konfiguracja hosta (`HostConfig`), żądanie ręcznego odświeżenia (pull-to-refresh).
- **Outputs:** Lista hostów ze statusem `ONLINE` / `OFFLINE` / `CHECKING` / `WAKING`, zmierzony czas odpowiedzi TCP (ms).
- **Rules and business logic:** Status sprawdzany jest przez otwarcie gniazda TCP na `port` (domyślnie 22; dla adresu zapasowego opcjonalny `fallbackPort`) z timeoutem z Ustawień (domyślnie `1500 ms`). Oba adresy są testowane równolegle z preferencją adresu głównego (LAN), a gdy jest niedostępny — adresu zapasowego (Tailscale). Wspólny selektor trasy zapamiętuje ostatnią działającą trasę na krótki czas i jest używany przez terminal, SFTP, akcje zasilania i relay; na karcie hosta ONLINE pokazywana jest pasywna plakietka `LAN` / `Tailscale`.
- **User interactions:** Wyszukiwanie, filtrowanie, dodawanie/edycja/usuwanie hosta, swipe-to-refresh.
- **State changes:** `OFFLINE` -> `WAKING` (po WoL) -> `ONLINE` (po udanym TCP probe).
- **Persistence requirements:** Tabela `hosts` w lokalnej bazie Room.
- **Validation:** Wymagane: nazwa, poprawny adres IP/hostname, port (1–65535), użytkownik; przy włączonym WoL wymagany poprawny format MAC (`XX:XX:XX:XX:XX:XX`).
- **Failure handling:** Timeouty i błędy DNS oznaczają host jako `OFFLINE` bez zawieszania UI.
- **Dependencies on other modules:** `SecretsStore`, `NetworkProbe`, `WakeOnLanService`.
- **Acceptance criteria:** Poprawne wykrywanie statusu po LAN oraz Tailscale w czasie poniżej 2 s.

### Module / feature: `WakeOnLanService`

- **Purpose:** Wysyłanie pakietu Magic Packet bezpośrednio w sieci LAN lub pośrednio (Relay) przez inny host SSH.
- **Inputs:** `macAddress`, `broadcastIp`, `wolPort` (domyślnie 9), opcjonalne `relayHostId`.
- **Outputs:** Wynik wysyłki (sukces/błąd).
- **Rules and business logic:** Bezpośrednie WoL buduje standardową ramkę UDP (6x `0xFF` + 16x MAC). Jeśli wybrano `relayHostId`, łączy się po SSH z hostem pośredniczącym i wykonuje komendę zdefiniowaną przez użytkownika, podstawiając `{mac}`, `{broadcast}` i `{port}` z konfiguracji hosta (domyślnie `wakeonlan -i {broadcast} -p {port} {mac}`).
- **User interactions:** Kliknięcie przycisku `Obudź (WoL)`.
- **State changes:** Uruchamia polling statusu hosta co 2 s przez max 60 s.
- **Persistence requirements:** Ustawienia WoL zapisywane w encji `HostConfig`.
- **Validation:** Walidacja formatu adresu MAC oraz IP broadcast.
- **Failure handling:** Komunikat błędu w przypadku braku połączenia z hostem Relay lub braku narzędzia `wakeonlan`.
- **Dependencies on other modules:** `SshClientManager`, `HostManager`.
- **Acceptance criteria:** Skuteczne wybudzenie maszyny w LAN oraz przez hosta Relay z sieci komórkowej (Tailscale).

### Module / feature: `SshTerminalService & SessionManager`

- **Purpose:** Zarządzanie wieloma równoległymi sesjami SSH w tle oraz ich renderowanie.
- **Inputs:** Wybrany `HostConfig`, dane logowania, wejście z klawiatury i paska Extra Keys.
- **Outputs:** Strumień wyjściowy PTY renderowany w `TerminalView`.
- **Rules and business logic:** Wykorzystuje `ForegroundService` z cichym powiadomieniem (`Aktywne sesje SSH: N`). Każda sesja ma unikalne ID, własny `TerminalSession` (z Termuxa) i kanał SSH `shell`. Keep-alive (`ServerAliveInterval`) wysyłany co 20 s.
- **User interactions:** Otwieranie nowej zakładki (`+`), przełączanie zakładek, zamykanie sesji (`X`), gesty pinch-to-zoom, zaznaczanie/kopiowanie/wklejanie, używanie paska Extra Keys i snippetów.
- **State changes:** `CONNECTING` -> `CONNECTED` -> `DISCONNECTED` / `ERROR`.
- **Persistence requirements:** Historia snippetów w Room; sesje nie są zapisywane po pełnym zamknięciu procesu (ale przeżywają minimalizację aplikacji i wygaszenie ekranu).
- **Validation:** Dialog weryfikacji odcisku klucza hosta (`KnownHosts`) przy pierwszym połączeniu.
- **Failure handling:** Czytelny komunikat przy błędzie autoryzacji lub zerwaniu sieci z przyciskiem `Połącz ponownie`.
- **Dependencies on other modules:** `SecretsStore`, `KnownHostsStore`, `SnippetRepository`.
- **Acceptance criteria:** Płynne działanie `htop`, `vim`, `mc`, `tmux` oraz stabilne działanie klawiszy `CTRL` (sticky) i `ALT` (sticky).

### Module / feature: `SftpFileManager`

- **Purpose:** Przeglądanie i modyfikacja plików na zdalnym hoście przez SFTP.
- **Inputs:** `HostConfig` (z opcjonalnym adresem zapasowym i portem zapasowym), ścieżka katalogu, wybrane akcje na pliku.
- **Outputs:** Lista plików i folderów (nazwa, typ, rozmiar, data modyfikacji, uprawnienia).
- **Rules and business logic:** Sortowanie katalogów na górze. Domyślnie ukryte pliki zaczynające się od kropki (`.env`, `.config`); MiniFAB `Ukryte pliki` w FAB-ie przełącza widoczność (stan w DataStore), a filtr obejmuje też wyszukiwanie rekurencyjne. Uprawnienia plików (`rw-r--r--` itp.) są wyświetlane w wierszu. Edycja plików tekstowych do limitu rozmiaru (np. 1 MB).
- **User interactions:** Nawigacja kliknięciem w foldery lub segmenty breadcrumbu (kliknięcie segmentu otwiera tę ścieżkę w aktywnej sesji SFTP), menu kontekstowe (`⋮`) dla pliku (`Pobierz`, `Edytuj`, `Zmień nazwę`, `Usuń`, `Kopiuj ścieżkę`), rozwijany FAB (`Wyślij plik`, `Nowy folder`, `Nowy plik`, `Szukaj`, `Ulubione`, `Ukryte pliki`); wyszukiwanie rekurencyjne w bieżącym folderze i podfolderach z limitem głębokości i liczby wyników; ulubione pliki i foldery w Room z widokiem `Ulubione` (lupa w nagłówku rozwija wyszukiwanie po nazwie i ścieżce; systemowy Wstecz zamyka wyszukiwanie, a następnie widok ulubionych).
- **State changes:** Aktualizacja listy po każdej operacji upload/delete/mkdir/rename.
- **Persistence requirements:** Brak trwałego cache plików zdalnych (czyszczenie plików tymczasowych po zamknięciu edytora).
- **Validation:** Potwierdzenie przed usunięciem pliku lub folderu.
- **Failure handling:** Obsługa błędów uprawnień (`Permission denied`) i zerwania połączenia.
- **Dependencies on other modules:** `SshClientManager`, Storage Access Framework (SAF) Androida.
- **Acceptance criteria:** Poprawne pobieranie, wysyłanie i edycja plików tekstowych (np. `docker-compose.yml`).

### 5.1 Global application behaviour

- **Startup behaviour:** Ładowanie listy hostów z Room i natychmiastowe rozpoczęcie równoległego sprawdzania statusów TCP.
- **First-run behaviour:** Ekran powitalny z pustym stanem i wyraźnym przyciskiem `Dodaj pierwszy serwer`.
- **Main window / main screen behaviour:** Dashboard z listą hostów i dolną nawigacją (`Dashboard`, `Sesje`, `Pliki`, `Klucze / Ustawienia`).
- **Android back navigation and state restoration:** W SFTP cofa do katalogu nadrzędnego, a w katalogu HOME lub na `/` wychodzi do listy hostów (sesje zostają w tle); w Terminalu wraca do Dashboardu bez zabijania sesji w tle.
- **Shutdown behaviour:** Opcja w powiadomieniu `ForegroundService` („Rozłącz wszystkie”) pozwala bezpiecznie zamknąć wszystkie sesje i wyłączyć serwis.
- **Background tasks:** `ForegroundService` (typ `specialUse` / `connectedDevice`) aktywny wyłącznie wtedy, gdy istnieje przynajmniej jedna otwarta sesja SSH.
- **Offline behaviour:** Aplikacja otwiera się normalnie i wyświetla zapisaną listę hostów ze statusem `OFFLINE`.
- **Notifications:** Jedno ciche, stałe powiadomienie z liczbą aktywnych sesji SSH i przyciskiem `Rozłącz`.
- **Recovery after failure:** Przywracanie listy hostów z bazy po crashu; w przypadku utraty sieci w terminalu — ręczne ponowienie połączenia jednym kliknięciem.

## 6. UI and visual specification

### 6.1 Overall direction

- **Visual identity/accent colour:** Ciemny motyw jako domyślny (Deep Navy/Slate `#0F172A` / `#1E293B`), akcent niebiesko-cyanowy (`#38BDF8`), status Online zielony (`#22C55E`), Offline czerwony (`#EF4444`), WoL pomarańczowo-złoty (`#F59E0B`).
- **Density:** compact (maksymalna czytelność kart hostów i listy plików na ekranie telefonu).
- **Reference screenshots/mock-ups:** Brak mock-upu (nie został dostarczony); układ UI opiera się na tym opisie, `Design.md` i dostarczonych zasobach marki `assets/brand/`.
- **Platform-specific direction:**
  - Android: Material 3, wyraźne obramowania kart (hairline borders), duże pola dotyku dla przycisków akcji (`Terminal`, `Pliki`, `Obudź`).

### 6.3 Android layout (MAUI/Kotlin only)

- **Navigation model:** Modalna szuflada nawigacyjna (`ModalNavigationDrawer`) otwierana hamburgerem w lewym górnym rogu. Pozycje: `Dashboard`, `Sesje`, `Pliki` u góry oraz `Ustawienia` na samym dole szuflady. Dolny pasek nawigacji został usunięty, aby odzyskać miejsce na treść. Przejścia między ekranami głównymi używają krótkiego fade dopasowanego do nawigacji szufladą.
- **Top app bar behaviour:** Na ekranach głównych po lewej stronie znajduje się hamburger, a obok nazwa widoku; po prawej akcje, np. odświeżanie. Na ekranach szczegółowych (formularz hosta) hamburger zastępuje strzałka powrotu. Logo Portside znajduje się w nagłówku szuflady.
- **FAB:** Na Dashboardzie w prawym dolnym rogu znajduje się przycisk `+` („Dodaj host”); jest widoczny również przy pustej liście i braku wyników wyszukiwania.
- **Edge-to-edge and system bar treatment:** Pełne edge-to-edge z poprawnym uwzględnieniem `WindowInsets` dla klawiatury ekranowej (`imePadding()`) w ekranie Terminala.
- **Supported screen sizes:** Smartfony Android (od 5.5" wzwyż, orientacja pionowa jako główna, pozioma obsługiwana w Terminalu).
- **Font-scale expectations:** Respektowanie skali systemowej w UI; niezależny rozmiar czcionki (pinch-to-zoom) w `TerminalView`.
- **Back-gesture behaviour:** Gest wstecz nie zabija aktywnej sesji SSH — przenosi użytkownika do poprzedniego ekranu.

### 6.4 Views and screens

#### View: `Dashboard` (Ekran Główny)

- **Purpose:** Przegląd statusu wszystkich komputerów i szybkie akcje.
- **How the user opens it:** Ekran startowy lub pozycja `Dashboard` w szufladzie nawigacyjnej.
- **Layout and regions:** Top bar z hamburgerem, nazwą oraz ikonami filtra i wyszukiwania; przewijalna lista kart pogrupowanych wg sieci (`HOMELAB & LAN`, `TAILSCALE`); odświeżanie gestem pull-to-refresh; FAB `+` (Dodaj host) w prawym dolnym rogu z uwzględnieniem systemowego paska nawigacji.
- **Visible controls:** Na karcie: kropka statusu, nazwa, IP + tag sieci, opóźnienie TCP (ping), plakietka trasy `LAN` / `Tailscale` dla statusu ONLINE, przyciski `Terminal`, `Pliki (SFTP)`, menu zasilania (`⏻ ▾`) lub żółty przycisk `Obudź (WoL)` dla maszyn Offline.
- **Control behaviour:** Kliknięcie `Obudź (WoL)` wysyła Magic Packet; `Terminal` otwiera nową sesję; `⏻` otwiera menu (`Uśpij`, `Restart`, `Wyłącz`).
- **Loading state:** Szara kropka statusu i tekst „Sprawdzanie…” przy pierwszym ładowaniu.
- **Empty state:** Komunikat „Brak dodanych serwerów” i przycisk `Dodaj pierwszy serwer`.
- **Error state:** Czerwony status `OFFLINE` przy braku odpowiedzi TCP.
- **Accessibility notes:** Opisy `contentDescription` dla ikon statusu, zasilania i przycisków akcji.
- **Acceptance criteria:** Przejrzyste rozróżnienie hostów Online i Offline na pierwszy rzut oka.

#### View: `Terminal` (Wielosesyjny Terminal SSH)

- **Purpose:** Interaktywna praca w powłoce zdalnego serwera.
- **How the user opens it:** Kliknięcie `Terminal` na karcie hosta lub pozycja `Sesje` w szufladzie nawigacyjnej.
- **Layout and regions:** Kompaktowy pasek nagłówka z hamburgerem, nazwą aktywnej sesji (albo `Sesje` na ekranie wyboru hosta) oraz akcjami: rozmiar czcionki, menedżer aktywnych sesji i dodanie nowej sesji; centralny obszar `TerminalView` z wewnętrznym marginesem; dwurzędowy pasek `Extra Keys` przypięty bezpośrednio nad klawiaturą systemową. Brak stale widocznego paska kart.
- **Menedżer sesji:** Ikona warstw w nagłówku otwiera arkusz w stylu task managera z listą aktywnych sesji (status, host, szczegóły, zamknięcie pojedynczej sesji, przełączanie, „Rozłącz wszystkie” oraz „Nowa sesja”). Ikona `+` w nagłówku otwiera wybór hosta i dodaje kolejną sesję, również gdy inna sesja jest już połączona.
- **Rozmiar czcionki:** Ikona `FormatSize` w nagłówku otwiera wybór rozmiaru (10–24 sp) z podglądem; ta sama wartość jest dostępna w Ustawieniach → Terminal i jest zapisywana w DataStore. Domyślny rozmiar jest przeliczany z `sp` na piksele wymagane przez `TerminalView`.
- **Visible controls:** Akcje nagłówka, `TerminalView`, pasek klawiszy bez poziomego przewijania:
  - Lewy blok, górny rząd: `ESC`, `TAB`, `CTRL` (sticky), `ALT` (sticky), `HOME`, `END`.
  - Lewy blok, dolny rząd: `/`, `-`, `|`, `~`, `:`, `Wklej`, `Snippety`; stałe odstępy 3 dp i elastyczne szerokości klawiszy wypełniają szerokość.
  - Prawy dwurzędowy klaster nawigacji: górny rząd `PGUP`, `↑`, `PGDN`; dolny rząd `←`, `↓`, `→` (strzałka w górę nad strzałką w dół).
  - `Ctrl+C` i `Ctrl+D` nie są na pasku — są dostępne w palecie kombinacji otwieranej długim przyciśnięciem `CTRL`.
  - Przyciski mają wysokość `27 dp` (o 30% mniej niż wcześniejsze `38 dp`) i są nieco węższe; nad nimi znajduje się uchwyt (pigułka + strzałka), który zwija pasek do samego uchwytu i pozwala go ponownie rozwinąć zarówno stuknięciem, jak i gestem przeciągnięcia w dół/w górę.
- **Klawiatura:** ukrycie klawiatury systemowej nie odbiera terminalowi możliwości jej ponownego otwarcia — tapnięcie w obszar terminala przywraca fokus i wysuwa IME.
- **Control behaviour:** Sticky `CTRL`/`ALT` pozostają podświetlone do momentu wciśnięcia kolejnego znaku na klawiaturze.
- **Wklejanie komend:** Wklejanie obsługuje polecenia jedno- i wielowierszowe. Końcowe znaki nowej linii są domyślnie usuwane, aby wklejenie nie uruchamiało komendy automatycznie. Terminal śledzi tryb bracketed paste; gdy zdalny program go nie obsługuje, wielowierszowy tekst z nowymi liniami wymaga podglądu i świadomego potwierdzenia. Wklejanie czyści niedozwolone znaki sterujące, obsługuje duże teksty porcjami i nie blokuje UI.
- **Ctrl+O / Ctrl+X i edytory:** Aplikacja nie przechwytuje tych kombinacji jako „zapisz/zamknij” — wysyła dokładne kody sterujące do zdalnego programu. Długie przyciśnięcie `CTRL` (lub akcja dostępności) otwiera paletę kombinacji, w tym `Ctrl+O` i `Ctrl+X`, obok istniejących `Ctrl+C`/`Ctrl+D`. Paleta nie zakłada edytora: `nano` interpretuje `Ctrl+O` jako zapis i `Ctrl+X` jako wyjście, a `vim`, `micro` i `mcedit` mają własne skróty.
- **Loading state:** Wskaźnik łączenia z hostem na czarnym tle terminala.
- **Empty state:** Jeśli brak aktywnych sesji — lista hostów do wyboru i przycisk powrotu do Dashboardu.
- **Error state:** Kompaktowy banner u góry z treścią błędu i przyciskiem `Połącz ponownie`.
- **Acceptance criteria:** Brak zasłaniania paska Extra Keys przez klawiaturę systemową Androida; tekst terminala jest domyślnie czytelny, można go powiększyć gestem lub z menu rozmiaru czcionki; można prowadzić dwie sesje równolegle i przełączać się między nimi.

#### View: `SFTP File Manager` (Menedżer Plików)

- **Purpose:** Zarządzanie plikami zdalnego hosta.
- **How the user opens it:** Przycisk `Pliki (SFTP)` na karcie hosta lub zakładka `Pliki`.
- **Layout and regions:** Top bar z nazwą hosta i przyciskiem powrotu; jednoliniowy, poziomo przewijany breadcrumb ścieżki (np. `/home/bartku/docker-compose/`) z klikalnymi segmentami prowadzącymi do katalogów nadrzędnych; lista plików i folderów w jednej kolumnie; FAB `+` z akcjami plików.
- **Visible controls:** Elementy katalogów (ikona, nazwa, rozmiar, data, menu `⋮` z opcjami `Pobierz`, `Edytuj`, `Zmień nazwę`, `Usuń`).
- **Loading state:** Cienki pasek postępu u góry listy.
- **Empty state:** Komunikat „Pusty katalog”.
- **Error state:** Komunikat z przyciskiem `Ponów`.
- **Acceptance criteria:** Intuicyjna nawigacja po drzewie katalogów i bezproblemowe pobieranie/wysyłanie plików.

### 6.5 Dialogs, menus and overlays

- **Dialog potwierdzenia zasilania (`Uśpij` / `Restart` / `Wyłącz`):** Pokazuje nazwę hosta i komendę, która zostanie wysłana. Wymaga świadomego kliknięcia `Potwierdź`.
- **Bottom Sheet `Snippety`:** Lista zapisanych komend użytkownika z możliwością wstawienia do terminala (z lub bez automatycznego `Enter`).
- **Dialog `Known Hosts`:** Pokazuje fingerprint `SHA256` serwera przy pierwszym połączeniu (`Zaufaj i połącz` / `Anuluj`).

### 6.6 UI interactions

- **Long-press w Terminalu:** Zaznaczanie tekstu / Kopiuj / Wklej.
- **Pinch-to-zoom w Terminalu:** Zmiana rozmiaru czcionki terminala.
- **Pull-to-refresh na Dashboardzie i w SFTP:** Ręczne odświeżenie statusu / listy plików.

### 6.7 Project-specific design exceptions

- **Nawigacja główna — szuflada zamiast dolnego paska:** świadome odstępstwo od `Design.md` (sekcja 6.4) na telefonie. Powód: odzyskanie około 80 dp wysokości na listę hostów i terminal. Zakres: wszystkie ekrany główne (`Dashboard`, `Sesje`, `Pliki`, `Ustawienia`). Decyzja stała, zatwierdzona przez właściciela.
- **Terminal — gest szuflady:** na ekranie Terminala gest otwierania szuflady od krawędzi będzie wyłączony, aby nie kolidował z zaznaczaniem tekstu i gestami terminala; hamburger pozostaje dostępny. Decyzja tymczasowa do weryfikacji na urządzeniu.

## 7. Data, storage and integrations

- **Data stored locally:** Konfiguracja hostów (`HostConfig`), snippety komend (`Snippet`), odciski kluczy serwerów (`KnownHost`), ustawienia aplikacji.
- **Storage technology:** Room (SQLite) dla metadanych; `Android Keystore` + szyfrowanie AES-256-GCM (klucz niewychodzący z Keystore, losowy IV, szyfrogram w prywatnym magazynie aplikacji) dla haseł i kluczy prywatnych SSH. Nie używamy przestarzałego `EncryptedSharedPreferences`.
- **Data location (Android):** Wewnętrzny magazyn aplikacji (`filesDir` / `databases`).
- **Import formats:** Plik JSON (backup hostów i snippetów), pliki kluczy prywatnych OpenSSH (`.pem`, `id_ed25519`, `id_rsa`) wczytywane z pliku przez SAF lub wklejone w formularzu hosta.
- **Export formats:** Plik JSON (opcjonalnie szyfrowany hasłem użytkownika).
- **Network/API integrations:** Bezpośrednie połączenia TCP (SSH port 22 lub niestandardowy), SFTP (subsystem SSH), UDP broadcast (Wake-on-LAN port 9/7).
- **External services:** Brak zewnętrznych chmur (działa w LAN i przez systemowego klienta Tailscale zainstalowanego na telefonie).
- **Authentication:** Hasło SSH lub klucz prywatny (Ed25519 / RSA).
- **Secrets/credentials handling:** Nigdy nie zapisywać haseł ani kluczy prywatnych w zwykłym tekście w bazie Room ani w logach.
- **Backup/restore requirements:** Ręczny eksport/import pliku JSON przez Android Storage Access Framework.
- **Data migration/versioning:** Schemat Room wersjonowany od `v1`.

## 8. Settings and localization

- **Required settings:** Język, motyw, domyślny timeout TCP, interwał odświeżania statusu, blokada biometryczna, rozmiar czcionki terminala, schemat kolorów terminala, eksport/import backupu.
- **Default settings:** Motyw: `Dark` (z opcją `Light` i `System`), język: zgodny z systemem (`Polish` / `English`), keep-alive: `20 s`.
- **Settings persistence:** Jetpack DataStore (Preferences).
- **Language behaviour:** Polish and English are the default standard.
- **Theme behaviour:** Light, Dark and System are the default standard.

## 9. About and creator information

- **Application version/build display:** Faza i Build ID przed RTM; wersja produkcyjna i Build ID po RTM. W Ustawieniach w sekcji `INFORMACJE` na dole panelu aplikacji znajduje się wyśrodkowana linia `Build <BuildID> · <Faza>` (po RTM `Build <BuildID> · <Wersja>`).
- **Sekcja informacyjna w Ustawieniach:** pojedynczy nagłówek `INFORMACJE` poza panelami; pod nim dwa panele bez nagłówków. Panel aplikacji: logo nad nazwą `Portside`, opis oraz wersja build na dole panelu (zamiast na dole Ustawień). Panel autora w stylu Txtly: nazwa `BARTKU.EU`, rząd pięciu okrągłych przycisków ikonowych 44 dp (globus → `https://bartku.eu`, Pinterest/Facebook/X jako placeholdery, GitHub → `https://github.bartku.eu`) oraz `Copyright 2026 by Bartku`; bez podpisu `Developer`.
- **Developer:** `BARTKU.EU`.
- **Strona internetowa:** aktywny link `https://bartku.eu`.
- **GitHub:** aktywny link `https://github.bartku.eu`.
- **Pinterest / Facebook / X:** nieaktywne placeholdery do czasu podania prawdziwych adresów profili; po kliknięciu komunikat „Link będzie dostępny wkrótce”.
- **Instagram / Donations:** Placeholder
- **Credits/third-party acknowledgements:** Termux (`terminal-emulator`, `terminal-view` — Apache 2.0), SSHJ / JSch.

## 10. Technology and architecture

- **Required language/framework:** Kotlin 2.x, Android SDK
- **UI framework:** Jetpack Compose (Material 3)
- **Target framework:** Android (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`)
- **Architecture/modules:** Clean Architecture + MVVM (StateFlow):
  - `:app` (UI Compose, nawigacja, ViewModels)
  - `:terminal-emulator` i `:terminal-view` (moduły wydzielone z Termuxa)
  - `:data` (Room, DataStore, Keystore, repozytoria)
  - `:ssh` (klient SSH/SFTP, `SessionManager`, `WakeOnLanService`, `ForegroundService`)
- **Required libraries/SDKs:** `androidx.compose.*`, `androidx.room.*`, `androidx.datastore.*`, `androidx.biometric`, `com.hierynomus:sshj` (lub `com.github.mwiede:jsch`), `kotlinx.coroutines`.
- **Prohibited dependencies/approaches:** Brak WebView jako silnika terminala (`xterm.js` wykluczony na rzecz natywnego `terminal-view`); brak wysyłania telemetrii lub danych hostów do zewnętrznych serwerów.
- **Security/privacy constraints:** Szyfrowanie sekretów przez Android Keystore, maskowanie haseł w logach, obowiązkowe potwierdzenie akcji zasilania.
- **Known technical risks:** Zarządzanie energią w Androidzie (Doze mode) ubijające sesje w tle — wymaga poprawnej konfiguracji `ForegroundService` + `WAKE_LOCK` i powiadomienia.

## 11. Platforms and deployment

- **Build host:** Linux container / PC lub Windows z Android Studio / Gradle
- **Owner verification host:** Android phone (Samsung Galaxy S22 Ultra)
- **Android package:** APK (debug i signed release)
- **Distribution channel:** Bezpośrednia instalacja APK / prywatny GitHub Release

## 12. Build and version metadata

- **Build ID source:** `build-state.json` via `tools/allocate_build_id.py`
- **Build ID format:** `YYMMDDNNN`
- **Current phase:** RC (etapy 3 i 4 w wersji kandydującej; decyzją właściciela z 2026-12-30 opublikowana jako publiczny pre-release na GitHubie)
- **Current Build ID:** Zarządzany przez `build-state.json`; ostatni zweryfikowany build RC: `261230007` (pierwszy Pre-Alpha: `261217001`)
- **Android `versionCode` source:** `build-state.json`
- **Android `versionName` pre-RTM:** `<Phase>-<BuildID>`
- **Android `versionName` RTM:** produkcyjna wersja (`1.0.0`)
- **Display locations:** Ekran O aplikacji, logi, nazwa pliku APK
- **Metadata injection:** Gradle `buildConfigField`

## 13. Supplied assets and references

| File/asset | What it contains | Intended use | Target location | Notes |
|---|---|---|---|---|
| `assets/brand/png/Portside-*.png` | Logo Portside w 9 rozmiarach (16–1024 px, RGBA) | Ikona aplikacji, logo w UI, README | `assets/brand/png/` (oryginały), `app/src/main/res/` (ikony) | Używane bez zmian; ikony launcherów generowane z wersji 1024 px |
| `assets/brand/ico/Portside*.ico` | Zestaw ikon ICO (16–256 px oraz wersja wielorozmiarowa) | Zasób marki dla przyszłych zastosowań desktopowych | `assets/brand/ico/` | Zachowane bez zmian; Android ich nie wykorzystuje |

Brak pliku `mockup_3views.jpg` — właściciel zdecydował o pominięciu mock-upu.

## 14. Development stages

| Stage | Phase | Goal | Deliverables | Acceptance criteria |
|---|---|---|---|---|
| 1 | Pre-Alpha | Szkielet aplikacji, Room, Dashboard i status TCP | Lista hostów, dodawanie/edycja, sprawdzanie Online/Offline, WoL UDP broadcast | Hosty zapisują się lokalnie, status aktualizuje się poprawnie, WoL budzi maszynę w LAN |
| 2 | Alpha | Terminal SSH + Extra Keys + ForegroundService | Moduły Termuxa, wiele równoległych sesji SSH, menedżer sesji w stylu task managera, pasek klawiszy `CTRL`/`ESC`/`TAB`/strzałki, zmiana rozmiaru czcionki, bezpieczne wklejanie | Stabilna sesja SSH, działający `htop` i `vim`, sesja nie pada po zablokowaniu ekranu, można dodać drugą sesję i przełączać się między hostami |
| 3 | Beta | WoL Relay, Snippety, SFTP, akcje zasilania | Akcje `sleep`/`poweroff`/`reboot`, przeglądarka SFTP + edytor, snippety | Pełna funkcjonalność z punktu 3.2 |
| 4 | Beta → RC | Bezpieczeństwo, Backup JSON, polerowanie UI | Known Hosts, generator kluczy Ed25519, biometria, eksport/import JSON — wdrożone w fazie Beta `261217052`; zmiana na RC po testach właściciela | Brak krytycznych błędów, testy na docelowym telefonie |
| 5 | RTM | Finalne wydanie | Podpisane APK release + dokumentacja | Zatwierdzenie przez właściciela |

## 15. Acceptance criteria

### Application-wide criteria

- [ ] Aplikacja działa w 100% lokalnie bez zewnętrznych kont i chmury.
- [ ] Obsługiwane języki: Polski i Angielski; motywy: Ciemny, Jasny, Systemowy.

### Functional criteria

- [ ] Poprawne wykrywanie statusu Online/Offline przez TCP probe w LAN i Tailscale.
- [ ] Działające wybudzanie WoL (bezpośrednie UDP oraz przez hosta Relay SSH).
- [ ] Wielosesyjny terminal (min. 2 równoległe zakładki) nie traci połączenia po zgaszeniu ekranu.
- [ ] Działający pasek Extra Keys ze sticky `CTRL` i `ALT`.
- [ ] Przeglądarka SFTP obsługuje nawigację, upload, download oraz edycję małych plików tekstowych.
- [ ] Akcje zasilania (`sleep`, `reboot`, `poweroff`) zawsze wymagają potwierdzenia w dialogu.

### Visual criteria

- [ ] Spójny ciemny motyw inspirowany dostarczonym mock-upem.
- [ ] Klawiatura ekranowa nie zasłania paska Extra Keys ani aktywnej linii terminala.

### Reliability, performance and security criteria

- [ ] Hasła i klucze prywatne są szyfrowane przez Android Keystore.
- [ ] Brak wycieków pamięci przy otwieraniu i zamykaniu wielu sesji terminala.

## 16. Known issues, assumptions and open decisions

| Item | Type | Impact | Proposed default or resolution | Owner decision |
|---|---|---|---|---|
| Biblioteka SSH (`SSHJ` vs `mwiede/jsch`) | decision | Kompatybilność z kluczami `Ed25519`/RSA i SFTP | `SSHJ` — kierunek zatwierdzony; zgodność z Androidem zostanie zweryfikowana na początku etapu 2 | Zatwierdzone: SSHJ |
| Repozytorium GitHub | decision | Backup i współpraca | Nowe prywatne repozytorium `bartku-eu/Portside-Mobile`, gałąź `main` | Zatwierdzone |
| Nazwa i identyfikator aplikacji | decision | Instalacja i przyszłe aktualizacje | Projekt Portside Mobile, etykieta `Portside`, `applicationId` `com.bartku.portsidemobile` | Zatwierdzone |
| `targetSdk` | decision | Zgodność z bieżącym baseline Androida | `targetSdk 36`, `compileSdk 37`, `minSdk 26` | Zatwierdzone |
| Brak mock-upu | decision | Brak referencji graficznej | UI oparte na specyfikacji, `Design.md` i logo Portside | Zatwierdzone: pominąć mock-up |
| Powiadomienie sesji | decision | Widoczność usługi pierwszoplanowej | Ciche, stałe powiadomienie tylko przy aktywnych sesjach, liczba sesji i „Rozłącz wszystkie” | Zatwierdzone |
| Weryfikacja klucza hosta | resolved | `PromiscuousVerifier` usunięty; pierwsze połączenie wymaga potwierdzenia odcisku SHA256, zmiana klucza pokazuje ostrzeżenie | Zaimplementowano Known Hosts (Room v3, migracja 2→3) wspólne dla terminala, SFTP, Relay i akcji zasilania; testy na telefonie po stronie właściciela | Wdrożone w Beta `261217052` |
| Terminal w Alpha | scope | Jedna aktywna sesja SSH | Wielosesyjne zakładki są zaplanowane na etap 3 (Beta); w Alpha działa jedna sesja z możliwością ponownego połączenia | Zgodne z planem |
| Nawigacja główna | decision | Miejsce na treść na telefonie | Szuflada otwierana hamburgerem zamiast dolnego paska; hamburger zastępuje logo w top barze | Zatwierdzone |
| Dodawanie hosta | decision | Dostępność akcji na Dashboardzie | FAB `+` w prawym dolnym rogu, widoczny także przy pustej liście i braku wyników | Zatwierdzone |
| Sekcja autora | decision | Spójność z pozostałymi aplikacjami | Nagłówek `INFORMACJE` poza panelami; panel aplikacji (logo obok nazwy, opis, build) i panel autora w stylu Txtly (`BARTKU.EU`, pięć okrągłych ikon: strona internetowa + placeholdery social + GitHub, copyright) | Zatwierdzone |
| Uprawnienia `sudo NOPASSWD` dla `poweroff`/`suspend` | assumption | Bez tego akcje zasilania wymagają hasła | Wymagane ustawienie po stronie serwera Linux lub podanie hasła | Dokumentacja w README |
| Publikacja RC / widoczność repo | decision | Wydanie RC jako publiczny pre-release | Decyzja właściciela z 2026-12-30: RC `261230007` opublikowany jako pre-release na GitHubie, repozytorium publiczne, nowy klucz wydawniczy poza repo (backup w OneDrive) | Zatwierdzone |

## 17. Project-specific rules and approvals

- **Approved deviations:** Nawigacja główna przez modalną szufladę zamiast dolnego paska (więcej miejsca na treść); gest otwierania szuflady wyłączony na ekranie Terminala w celu uniknięcia kolizji z gestami terminala.
- **Explicitly prohibited behaviour:** Używanie `WebView` + `xterm.js` jako głównego emulatora terminala; logowanie haseł i kluczy prywatnych; automatyczne wysyłanie wielowierszowego wklejenia bez ostrzeżenia, gdy zdalny program nie obsługuje bracketed paste.
- **Owner-approved technical choices:** Natywny Kotlin + Jetpack Compose + moduły terminala z Termuxa; Room, DataStore, Android Keystore (AES-GCM), SSHJ; repozytorium `Portside-Mobile`; `applicationId` `com.bartku.portsidemobile`; `targetSdk 36`; brak mock-upu; ciche powiadomienie sesji; szuflada nawigacyjna z hamburgerem; FAB dodawania hosta; sekcja autora w układzie BARTKU.EU.