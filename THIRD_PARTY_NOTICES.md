# Third-party notices / Informacje o bibliotekach zewnętrznych

Portside Mobile korzysta z poniższych bibliotek open source. Pełne teksty licencji, tam gdzie jest to wymagane, znajdują się w `app/src/main/assets/licenses/`.

| Komponent | Zastosowanie | Licencja | Źródło |
|---|---|---|---|
| Termux `terminal-emulator`, `terminal-view` | Emulacja i renderowanie terminala | Apache License 2.0 (wyjątek dla modułów terminala w repozytorium Termux) | https://github.com/termux/termux-app |
| SSHJ | Klient SSH/SFTP | Apache License 2.0 | https://github.com/hierynomus/sshj |
| Bouncy Castle (`bcprov`, `bcpkix`) | Obsługa kryptografii i kluczy SSH | Bouncy Castle Licence (MIT-style) | https://www.bouncycastle.org/licence.html |
| Apache MINA SSHD | Wyłącznie testy integracyjne na JVM | Apache License 2.0 | https://mina.apache.org/sshd-project/ |
| AndroidX Biometric | Blokada biometryczna aplikacji (`BiometricPrompt`) | Apache License 2.0 | https://developer.android.com/jetpack/androidx/releases/biometric |

Informacje dodatkowe:

- `app/src/main/assets/licenses/APACHE-2.0.txt` — tekst licencji Apache 2.0;
- `app/src/main/assets/licenses/SSHJ-LICENSE.txt` — licencja SSHJ;
- `app/src/main/assets/licenses/TERMUX-NOTICE.txt` — notatka o wyjątku licencyjnym modułów terminala Termux.

Kod modułów `terminal-emulator` i `terminal-view` został skopiowany z projektu Termux i dostosowany do transportu SSH (między innymi przez dodanie konstruktora sesji zewnętrznej i metod pomocniczych w `TerminalSession`). Zmiany te pozostają na licencji Apache 2.0.
