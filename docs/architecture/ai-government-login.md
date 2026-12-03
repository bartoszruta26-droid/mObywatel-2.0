<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Lokalne potwierdzenie logowania do usług publicznych

`GovernmentLoginGate` przechowuje w pamięci rodzaj usługi, oczekującą próbę i czas aktywności. Ekran powinien pokazać wybraną usługę i uzyskać potwierdzenie biometryczne przed każdym logowaniem. Wynik może odebrać tylko kod interfejsu obsługujący tę samą próbę. Rozpoczęcie następnej próby, blokada lub ponowne utworzenie obiektu unieważnia poprzednią. Po 15 minutach bezczynności bramka odrzuca operację również na samej granicy czasu. W Androidzie dostawca czasu powinien korzystać z `SystemClock.elapsedRealtime()`. Sprawdzenie stanu przez agenta nie przedłuża sesji. Cofnięcie zegara zamyka okno zgody.

Jest to polityka lokalna z testami JVM. Przyłączenie do portalu, systemowy monit biometryczny i wylogowanie po stronie dostawcy wymagają oddzielnych adapterów. Aktywna sesja lokalna nie zaświadcza o tożsamości użytkownika w portalu. Podpis, wysyłka konkretnej treści i płatność wymagają osobnych zgód.

## Zakres integracji

| Usługa | Potwierdzony punkt wejścia lub dokumentacja | Granica integracji |
|---|---|---|
| login.gov.pl | [Dokumentacja Węzła Krajowego](https://www.gov.pl/web/cyfryzacja/wezel-krajowy---dokumentacja-dotyczaca-integracji-z-wezlem-krajowym) | Przyłączenie dostawcy usługi wymaga procedury integracyjnej. |
| ePUAP | [Informacja urzędu o korzystaniu z ePUAP](https://www.gum.gov.pl/pl/dla-biznesu/uslugi/epuap/3643,dok.html) | Portal pod domeną epuap.gov.pl. Kanał i dopuszczalny sposób wniesienia pisma trzeba ustalić dla konkretnej procedury. |
| mObywatel | [Instrukcja korzystania ze skrzynki](https://www.gov.pl/attachment/78fdeeb6-c685-438b-baf4-55c1d2d09044) i [opis potwierdzania tożsamości aplikacją](https://podatki.gov.pl/poradniki-i-informatory/logowanie-do-e-urzedu-skarbowego-przy-uzyciu-aplikacji-mobywatel) | Serwis mObywatel.gov.pl i potwierdzanie tożsamości oficjalną aplikacją to osobne czynności. |
| e-Urząd Skarbowy | [Logowanie od podatki.gov.pl](https://podatki.gov.pl/poradniki-i-informatory/logowanie-do-e-urzedu-skarbowego-przy-uzyciu-bankowosci-elektronicznej) | Użytkownik wybiera metodę w login.gov.pl i potwierdza ją u dostawcy. |
| eZUS | [Uwierzytelnianie w ZUS](https://www.zus.pl/portal/pomoc/rejestracja_i_uwierzytelnianie.html) | Wejście z zus.pl, wśród metod profil zaufany/login.gov.pl. |
| IKP | [Metody logowania](https://pacjent.gov.pl/internetowe-konto-pacjenta/pytania-i-odpowiedzi) | Wejście z pacjent.gov.pl. Dane zdrowotne pozostają poza zdarzeniami uwierzytelnienia. |
| e-Doręczenia | [Skrzynka](https://www.gov.pl/web/e-doreczenia/jak-zalozyc-adres-i-skrzynke-do-e-doreczen) i [interfejsy API](https://www.gov.pl/web/e-doreczenia/interfejsy-api) | Portal edoreczenia.gov.pl. SE API wyszukuje adresy, UA API obsługuje korespondencję autoryzowanych integracji. |

## Poświadczenia i potwierdzenia

- Preferowany menedżer to [Nextcloud Passwords](https://apps.nextcloud.com/apps/passwords/). Użytkownik wybiera poświadczenie w interfejsie dostawcy. Opcjonalny [Android Credential Manager](https://developer.android.com/identity/sign-in/credential-provider) musi respektować pochodzenie żądania i wybór dostawcy przez użytkownika.
- Portal przejmuje logowanie w przeglądarce systemowej. Hasło, token, plik cookie, treść SMS i kod OTP pozostają poza argumentami narzędzi LLM, wyjątkami, historią i telemetrią. Dozwolony schemat historii obejmuje rodzaj usługi, rodzaj zdarzenia i czas.
- [SMS Retriever](https://developers.google.com/identity/sms-retriever/overview) wymaga wiadomości przeznaczonej dla danej aplikacji. Dla portali zewnętrznych kod podaje się w interfejsie dostawcy, z możliwością ręcznego wpisania. Bramka nie ma dostępu do skrzynki SMS.
- Testy wykorzystują zegar fikcyjny, identyfikatory usług i lokalne obiekty prób. Kolejny etap wymaga testów systemowego potwierdzenia, anulowania, zmiany ekranu i utraty procesu przed udostępnieniem logowania użytkownikowi.

### Historia lokalna

Bramka zachowuje w pamięci 64 ostatnie zmiany stanu. Wpis zawiera wyłącznie rodzaj usługi, rodzaj zdarzenia i czas monotoniczny. Potwierdzenie oznacza zgodę lokalnego interfejsu. Sam odczyt stanu nie tworzy wpisu, a wygaśnięcie zostaje odnotowane raz przy jego wykryciu. Ponowne utworzenie bramki rozpoczyna pustą historię.
