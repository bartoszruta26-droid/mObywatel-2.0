# Tor Onion Reader

**Status: projekt samodzielnej aplikacji serwerowej, jeszcze bez implementacji i wdrożenia.**

Tor Onion Reader ma umożliwić prywatnej wtyczce ChatGPT odczyt krótkiego tekstu z wcześniej zatwierdzonych publicznych źródeł `.onion`. Docelowy host: odrębna usługa na Raspberry Pi. Umieszczenie projektu w tym repozytorium jest organizacyjne: aplikacja nie jest częścią mObywatela ani usługą publiczną. Nie używa kodu Android/iOS, dokumentów, danych użytkowników, tożsamości, podpisu, poświadczeń ani istniejących integracji repozytorium.

## Dlaczego ten wariant

| Element | Wybór | Uzasadnienie |
|---|---|---|
| Klient sieci | [C Tor z GitLaba Tor Project](https://gitlab.torproject.org/tpo/core/tor) | Prostsze utrzymanie na Debianie dzięki [pakietom ARM64 i ARMHF](https://packages.debian.org/trixie/tor). Pakiet dla konkretnego Raspberry Pi OS trzeba sprawdzić osobno. |
| Aplikacja | Mała usługa w Pythonie, [oficjalny SDK MCP](https://github.com/modelcontextprotocol/python-sdk) | Jedno narzędzie odczytu, bez przeglądarki, crawlera ani importowania cudzego kodu. |
| Połączenie z ChatGPT | [Secure MCP Tunnel](https://developers.openai.com/api/docs/guides/secure-mcp-tunnels), o ile dostępny dla docelowej wtyczki i konta | Serwer MCP nie musi być publiczny; [klient ma wydanie Linux ARM64](https://github.com/openai/tunnel-client/releases). Działanie w konkretnym Dots wymaga próby. |
| Apache2 | Bez zmian podczas pilota | Dopiero jeśli tunel okaże się niedostępny, można osobno ocenić uwierzytelniony HTTPS i [reverse proxy](https://httpd.apache.org/docs/2.4/howto/reverse_proxy.html) do jednej usługi MCP; nigdy publiczne proxy Tor. |

## Jak będzie wyglądać użycie

1. Operator przypisuje identyfikator do zweryfikowanego publicznego dokumentu. Rejestr jest prywatną konfiguracją, bez danych osobowych.
2. Użytkownik wybiera źródło. Narzędzie pobiera tylko zatwierdzony dokument, bez logowania, skryptów, pobierania plików, formularzy i automatycznego podążania za linkami.
3. Wtyczka zwraca oczyszczony fragment, tytuł, źródło i informację o przycięciu albo jednoznaczny komunikat o braku wyniku. Nie przełącza się na połączenie bez Tora.
4. Użytkownik dostaje link do źródła i wie, że treść zwrócona do rozmowy jest przetwarzana przez ChatGPT. Tor nie oznacza tu anonimowej rozmowy ani przeglądarki Tor Browser.

## Dokumentacja

- [Założenia i kryteria odbioru](ZALOZENIA.md)
- [Audyt projektu i ryzyka](AUDYT.md)

Nie ma skryptu instalacyjnego, działającego endpointu ani oficjalnego wydania. Pilot wymaga osobnego uzgodnienia dostępu do hosta i potwierdzenia konfiguracji. Nie umieszczaj adresów administracyjnych, kluczy ani danych z rzeczywistego serwera w tym publicznym repozytorium.
