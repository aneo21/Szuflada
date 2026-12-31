# Szuflada: plan projektu

Status: etapy 1–3 zrobione (razem z kolejką odtwarzania). Następny jest etap 4: OneDrive.

## Cel

Odtwarzacz MP3 na Androida, który gra:
- pliki z pamięci telefonu,
- pliki z OneDrive (konto osobiste), ze strumieniowaniem i trybem offline,
- ma własny tryb samochodowy, a później integrację z Android Auto.

Dystrybucja: Google Play. Wsparcie autora: Buy Me a Coffee, link tylko na stronie projektu (patrz sekcja "Prawo i zgodność").

## Decyzje

| Temat | Decyzja |
|---|---|
| Konto OneDrive | Osobiste (Microsoft). |
| Tryb samochodowy | Najpierw własny ekran w aplikacji, potem Android Auto. |
| Offline | Tak, pobieranie utworów z OneDrive do pamięci aplikacji. |
| Dystrybucja | Google Play. |
| Dodatki | Playlisty i inne funkcje poza podstawowymi: tak (etap 6). |
| minSdk | 34 na pierwszą wersję, do zmiany później. |
| Repozytorium | https://github.com/aneo21/Szuflada |
| applicationId i namespace | `io.github.aneo21.szuflada`. |
| DI | Hilt. |
| Licencja kodu | GPLv3 (plik `LICENSE` w repozytorium). |
| Tożsamość w gicie | Autor `aneo21` z adresem noreply GitHuba. |
| Buy Me a Coffee | Link tylko na stronie projektu. Nic w aplikacji, nic nie jest odblokowywane. |
| Rejestracja w Azure | Aplikacja `Szuflada`, client ID `b937e69d-9381-4d42-892c-8c0078ee52cc`, adres przekierowania `msauth://io.github.aneo21.szuflada/%2FV8xAyZktc%2FPMiTxHSZTVt4COE4%3D` (debug). Do wydania w Play potrzebny drugi adres z innym skrótem. Konfiguracja: `app/src/main/res/raw/msal_config.json`, skrót podpisu w `app/build.gradle.kts` (placeholder `msalSignatureHash`). |
| Dostęp do OneDrive | Microsoft Graph + MSAL. Własny offline. SAF jako opcjonalne źródło ogólne, dodane później. |
| Zmiana kolejności w kolejce | Biblioteka Reorderable (Apache 2.0). |
| Foldery biblioteki | Uwzględniane foldery. Na telefonie domyślnie tylko `Music/` (wybór folderów najwyższego poziomu). Na OneDrive domyślnie cały dysk albo wybrane foldery z podfolderami (osobna delta dla każdego folderu). Pliki grane z przeglądarki spoza wybranych folderów trafiają do biblioteki do następnego pełnego indeksu. |
| Ustawienia | Zakładki: Ogólne, Na telefonie, OneDrive. |
| Długie nagrania | Rozpoznawane po długości (domyślnie od 10 min, zmiana lub wyłączenie w Ustawieniach). Dostają pamięć pozycji dla każdego pliku, osobną prędkość, skoki 15/30 s i timer uśpienia. Ręczne oznaczanie folderu jako audiobook: później. |
| Okładki | Prostokątna okładka jak papierowa, bez animacji. Tło odtwarzacza to gradient z dominującego koloru okładki (Palette, Apache 2.0). Domyślnie włączone, wyłączane w Ustawieniach. |

## Stan etapów

| Etap | Zakres | Stan |
|---|---|---|
| 1 | Szkielet: nawigacja, motyw, Hilt, Room | Zrobiony |
| 2 | Odtwarzacz i usługa w tle, powiadomienie, zapis kolejki i pozycji | Zrobiony |
| 3 | Biblioteka lokalna: utwory, albumy, wykonawcy, wyszukiwanie | Zrobiony |
| – | Kolejka: podgląd, przeskok, usuwanie, przeciąganie, "jako następny", losowo, powtarzanie, miniodtwarzacz | Zrobione |
| 4 | OneDrive: logowanie, przeglądanie folderów, strumieniowanie, odświeżanie linków | Zrobiony: logowanie, przeglądarka folderów, strumieniowanie, indeks całego dysku (Graph delta, co 6 h i ręcznie), okładki osadzone w pliku i grafiki z folderu (cover, folder, front, album, a w razie braku pierwsza grafika). Graph nie zwraca tagów dla plików na tym koncie, więc tagi są zapisywane przy pierwszym odtworzeniu pliku. Do zrobienia: komunikaty o wygasłym logowaniu, okładki folderów offline |
| 5 | Offline z OneDrive i własny tryb samochodowy | Zrobiony: pobieranie offline (pliki i foldery), tryb samochodowy włączany ręcznie z ekranu Odtwarzanie. Automatyczne włączanie po połączeniu z wybranym autem przez Bluetooth (tylko gdy aplikacja jest otwarta) zrobione, do sprawdzenia w aucie |
| 6 | Playlisty, timer uśpienia, equalizer, audiobooki, okładki i ekran Ustawienia | Częściowo: okładki, Ustawienia, długie nagrania (pozycja dla każdego pliku, prędkość, skoki 15/30 s, timer uśpienia). Playlisty zrobione (zakładka, dodawanie z menu, zapis kolejki, usuwanie, zmiana nazwy). Zmiana kolejności w playliście przeciąganiem zrobiona. Korektor dźwięku zrobiony (Normalny, Mowa, Więcej basu, Więcej sopranów, Własny z suwakami; osobno dla muzyki i długich nagrań). Do zrobienia: ręczne oznaczanie audiobooków |
| 7 | Android Auto | Kod gotowy: drzewo przeglądania (Playlisty, Albumy, Wykonawcy, Utwory), wybór utworu gra cały folder, wyszukiwanie głosowe, polecenie Asystenta "odtwórz ... w Szufladzie". Do sprawdzenia w aucie lub w emulatorze DHU |
| 8 | Publikacja w Google Play | W toku: wersja release z R8 działa, ekran licencji open source, konfiguracja MSAL generowana przy starcie ze skrótu podanego przy budowaniu, podpis wydania z `keystore.properties` (instrukcja w `docs/RELEASE.md`), projekty polityki prywatności, Data Safety i opisu sklepu w `docs/`. Do zrobienia: klucz do przesyłania, pierwsze przesłanie, skrót klucza Google w Azure, publikacja polityki prywatności, grafiki sklepu |

## Co jest zrobione

- Biblioteka z `MediaStore` (uprawnienie `READ_MEDIA_AUDIO`), zakładki Utwory / Albumy / Wykonawcy, wyszukiwanie po tytule, wykonawcy i albumie, albumy według numeru ścieżki.
- `PlaybackService` (Media3, `MediaLibraryService`) z powiadomieniem, ekranem blokady i przyciskami Bluetooth.
- Ekran Odtwarzanie, miniodtwarzacz, kolejka (zwinięta domyślnie), losowo i powtarzanie.
- Zapis i przywracanie kolejki, pozycji, trybu losowego i powtarzania (DataStore), także po restarcie usługi.
- Baza Room w wersji 2 z migracją z wersji 1. Schematy w `app/schemas`.
- Interfejs po polsku i angielsku. Testy jednostkowe dla funkcji pomocniczych.

## Pomysły i drobne zadania

- **Okładki: zrobione dla plików lokalnych.** Okładka z `MediaStore` (miniatura systemowa), kolor dominujący z Palette, przełącznik w Ustawieniach. Okładka trafia też do powiadomienia i ekranu blokady (niezależnie od przełącznika). Do zrobienia: okładki z OneDrive (miniatury Graph), okładka w miniodtwarzaczu, własna ikona zastępcza.
- Ekran Ustawienia (obecnie pusty).
- Albumy są grupowane tylko po nazwie, więc dwa albumy o tej samej nazwie łączą się w jeden.
- Z włączonym losowym odtwarzaniem kolejka pokazuje kolejność z listy, nie wylosowaną.
- Testy interfejsu (obecnie sprawdzanie ręczne na telefonie).

## Sposób dostępu do OneDrive (decyzja: A)

Aplikacja OneDrive zainstalowana w telefonie nie udostępnia swojego logowania innym aplikacjom. Są dwie drogi:

**A. Microsoft Graph + MSAL (wybrana)**
- Własna rejestracja aplikacji w Azure (darmowa), zakres `Files.Read`, konta osobiste.
- Pełna kontrola: przeglądanie folderów, metadane (pole `audio` w `driveItem`), strumieniowanie, pobieranie offline.
- Logowanie jest jednorazowe. Jeśli na telefonie jest Microsoft Authenticator, może pomóc w SSO.

**B. Storage Access Framework (prostsza, odłożona)**
- Aplikacja OneDrive jest na telefonie dostawcą dokumentów, więc plik można wybrać systemowym pickerem.
- Nie wymaga rejestracji w Azure.
- Wady: słabsze indeksowanie całych folderów, zależność od zachowania cudzej aplikacji, utrudnione offline i odświeżanie.

Interfejs `MusicSource` pozwala dodać oba źródła. Rekomendacja: A, bo B nie da dobrej biblioteki ani kontroli nad offline.

Pliki offline z aplikacji OneDrive leżą w jej prywatnym katalogu, więc nie można ich czytać bezpośrednio. Przez SAF aplikacja może dostać kopię lokalną (do sprawdzenia na telefonie), ale nie da się niezawodnie rozpoznać, które pliki są offline. Dlatego offline realizujemy własnym pobieraniem (Graph), a SAF dodajemy później jako źródło "Pliki z innych aplikacji".

### Kroki rejestracji w Azure (do zrobienia przez właściciela konta)

1. (Skrót podpisu debug, SHA-1 `FD:5F:31:03:26:64:B5:CF:CF:32:24:F1:1D:26:53:56:DE:02:38:4E`, w base64: `/V8xAyZktc/PMiTxHSZTVt4COE4=`. Zależy od klucza debug na danym komputerze. Dla wydania w Play trzeba osobnego skrótu, patrz niżej.)
1. Portal Azure → Microsoft Entra ID → Rejestracje aplikacji → Nowa rejestracja.
2. Typ kont: tylko osobiste konta Microsoft.
3. Platforma: Android, pakiet `io.github.aneo21.szuflada` i skrót podpisu (osobny dla debug i release).
4. Uprawnienie delegowane Microsoft Graph: `Files.Read` (oraz `User.Read` domyślnie).
5. Zapisać identyfikator aplikacji (client ID) w konfiguracji kodu. Nie jest sekretem, a aplikacja publiczna nie ma sekretu klienta.

## Architektura

- Odtwarzanie: Media3 ExoPlayer w `MediaLibraryService` (tło, powiadomienie, ekran blokady, Bluetooth, później Android Auto).
- Źródła: interfejs `MusicSource` z `LocalSource` (MediaStore) i później `OneDriveSource` (Graph).
- OneDrive: tymczasowy link `@microsoft.graph.downloadUrl` wygasa, więc trzeba go odświeżać. Własny `DataSource` do ExoPlayera.
- Offline: pobrane pliki w pamięci aplikacji, stan w Room.
- Dane: Room (biblioteka, później playlisty), DataStore (stan odtwarzania, później ustawienia).
- UI: Compose, MVVM, nawigacja Biblioteka / Odtwarzanie / Ustawienia, miniodtwarzacz.
- DI: Hilt.
- Kolejka: identyfikator multimedialny elementu to identyfikator utworu w bazie. Każdy element ma też unikalny identyfikator w kolejce (ten sam utwór może być w niej wielokrotnie).

## Tryb samochodowy

1. Własny ekran: duże przyciski, wysoki kontrast, minimum interakcji, brak pisania. Możliwe automatyczne uruchomienie po połączeniu z Bluetooth auta (ustawienie).
2. Android Auto: drzewo przeglądania w `MediaLibraryService`, zgodność z wytycznymi aplikacji Android for Cars. Etap późniejszy, bo wymaga osobnych testów i przeglądu w Play.

## Prawo i zgodność

Licencje zależności (wszystkie otwarte, zgodne z dystrybucją w Play):
- Media3, Compose, Room, DataStore, Hilt, Jetpack, Reorderable: Apache 2.0.
- MSAL dla Androida: MIT.
- Każdą nową bibliotekę sprawdzać przed dodaniem. Zależności muszą być zgodne z GPLv3 (Apache 2.0, MIT, BSD są w porządku). Unikać GPLv2-only i bibliotek zamkniętych.
- Licencja aplikacji: GPLv3. Nazwa "Szuflada" i grafika nie są objęte licencją (zanotowane w README).
- Pliki `local.properties`, keystore i klucze podpisywania nie trafiają do repozytorium (wpisane w `.gitignore`).
- Dodać ekran "Licencje open source" (np. plugin oss-licenses Google).

OneDrive:
- Wyłącznie oficjalne API Microsoft Graph, zgodnie z warunkami Microsoft. Bez scrapowania i nieoficjalnych endpointów.
- Nazwa i ikona aplikacji nie mogą sugerować powiązania z Microsoft. Nazwy "OneDrive" używać opisowo ("działa z OneDrive"), zgodnie z wytycznymi marki.
- Prosić tylko o minimalny zakres (`Files.Read`).

MP3 i treści:
- Format MP3 jest wolny od patentów (wygasły). Odtwarzamy tylko pliki użytkownika, bez pobierania ani dystrybucji cudzych treści.

Koszty OneDrive i Azure (stan wg dokumentacji i odpowiedzi Microsoftu, do ponownego sprawdzenia przed publikacją):
- Wywołania Microsoft Graph do plików (lista, metadane, link do pobrania) są darmowe. Płatne są tylko wybrane interfejsy z listy "metered APIs".
- Rejestracja aplikacji w Entra ID jest darmowa i działa po okresie próbnym Azure, dopóki katalog jest aktywny.
- Ryzyko: katalog założony z darmowego konta Azure bez płatnego zakupu może zostać zawieszony lub usunięty. Wtedy znika rejestracja i trzeba zmienić identyfikator klienta w aplikacji. Zalogować się do portalu co jakiś czas i przeczytać warunki przed publikacją.
- Użytkownicy płacą tylko za własny plan OneDrive. Limity zapytań (throttling) są ograniczeniem, nie opłatą.
- Przed Google Play sprawdzić, czy wymagana jest weryfikacja wydawcy w Entra dla kont osobistych.

Google Play:
- Uprawnienie `BLUETOOTH_CONNECT` służy tylko do rozpoznania wybranego auta. Opisać w polityce prywatności i Data Safety.
- Wylogowanie z OneDrive usuwa indeks i pobrane pliki tego konta.
- Polityka prywatności (wymagana, zwłaszcza przy logowaniu do konta Microsoft).
- Formularz Data Safety zgodny z faktycznym działaniem.
- Zgodność z wymaganiami targetSdk i polityką uprawnień (tylko `READ_MEDIA_AUDIO`, powiadomienia, usługa pierwszoplanowa typu mediaPlayback).
- Wytyczne Android for Cars przed wdrożeniem Android Auto.

Buy Me a Coffee:
- Polityka płatności Google Play ogranicza linkowanie do zewnętrznych płatności z poziomu aplikacji. Ryzyko jest największe, gdy wsparcie odblokowuje funkcje lub wygląda jak zakup cyfrowy.
- Decyzja: na razie link tylko na stronie projektu. Bez linku w aplikacji i bez wzmianki o płatnościach w opisie sklepu, dopóki nie sprawdzimy aktualnej polityki Play. Ewentualna alternatywa na później: napiwek przez Google Play Billing.
- Wsparcie nie może niczego odblokowywać. Przed publikacją przeczytać aktualną politykę Play.

## Otwarte pytania

- Nazwa: Szuflada (zmieniona z Parro Player po sprawdzeniu UPRP: brak znaku w klasie 9, w klasie 41 jest `Szuflada Wspomnień` Z.540568). Do sprawdzenia: EUIPO, Google Play, GitHub, domena.
- Adres strony projektu, na której będzie link do Buy Me a Coffee.
- Czy zostawić `minSdk 34`.

## Na następną sesję

Stan na koniec sesji 31.12.2026: wszystko wypchnięte na GitHub (`main`), na telefonie zainstalowana wersja debug.

**Zrobione w tej sesji:** zakładki Biblioteki jako ikony (wszystkie mieszczą się na ekranie, nazwa zakładki w polu wyszukiwania), przeciąganie utworów w playliście, ikony play i "dodaj do kolejki" w widokach albumu, wykonawcy i playlisty, korektor dźwięku.

**Do decyzji**
- Włączyć GitHub Pages (Settings → Pages → `main`, `/docs`), żeby opublikować politykę prywatności.
- Opcjonalnie: sprawdzić na emulatorze, czy logowanie MSAL działa bez `display-mask` (jedyna zależność bez znanej licencji).

**Ustalone:** adres kontaktowy szuflada.app@gmail.com (polityka prywatności PL i EN gotowe w `docs/`). Licencja GPL-3.0-or-later z dodatkowym pozwoleniem z sekcji 7 na łączenie z Google Play services i Microsoft Display Mask (dla MSAL), w nagłówkach plików i w README, według wzoru z FAQ FSF.

**Następne zadania (proponowana kolejność)**
1. Test Android Auto w aucie lub w emulatorze DHU (właściciel: tryb dewelopera i "Nieznane źródła" w Android Auto).
2. Dokończenie przygotowania do Google Play: klucz wydania poza repozytorium, `msal_config.json` i skrót podpisu dla wydania w `src/release`, drugi adres przekierowania w Azure, polityka prywatności, Data Safety, ekran licencji open source, zrzuty ekranu i baner 1024 x 500, sprawdzenie nazwy w EUIPO i Google Play, licencja `display-mask`.

**Drobiazgi**
- Wstecz w zakładkach Albumy, Wykonawcy, Playlisty i OneDrive mógłby najpierw wracać do Utworów.
- Komunikat, gdy logowanie do OneDrive wygaśnie.
- Okładki folderów OneDrive bez sieci (pobrane pliki).
- Zgoda na powiadomienia jest pytana przy każdym starcie, dopóki nie zostanie udzielona.
- Albumy o tej samej nazwie od różnych wykonawców łączą się w jeden.
- Źle zakodowane polskie znaki w starych tagach ID3 (np. "czê.æ") - ewentualna automatyczna poprawka, do decyzji.
- Ręczne oznaczanie folderu jako audiobook.

**Do sprawdzenia przez właściciela**
- Tryb samochodowy po połączeniu z autem (Bluetooth) - test w aucie.
- Dodanie i usunięcie folderu OneDrive w Ustawieniach z ponownym indeksem.
- Wygląd ikony aplikacji na ekranie głównym.

**Przydatne polecenia**
- Test wersji release z kluczem debug: `gradlew :app:assembleRelease -PreleaseWithDebugKey`, potem `adb install -r app\build\outputs\apk\release\app-release.apk`.
- Ikony z logo: `powershell -ExecutionPolicy Bypass -File tools\make-icons.ps1` (z `-Preview` podgląd).