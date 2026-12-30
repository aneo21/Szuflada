# Szuflada: plan projektu

Status: planowanie (kod to na razie szablon Compose z trzema pustymi zakładkami).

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
| applicationId i namespace | `io.github.aneo21.szuflada` (już zmienione w kodzie). |
| DI | Hilt. |
| Licencja kodu | GPLv3 (plik `LICENSE` w repozytorium). |
| Buy Me a Coffee | Link tylko na stronie projektu. Nic w aplikacji, nic nie jest odblokowywane. |
| Dostęp do OneDrive | Microsoft Graph + MSAL (decyzja). Własny offline. SAF jako opcjonalne źródło ogólne, dodane później. |

## Sposób dostępu do OneDrive (decyzja: A)

Aplikacja OneDrive zainstalowana w telefonie nie udostępnia swojego logowania innym aplikacjom. Są dwie drogi:

**A. Microsoft Graph + MSAL (zalecana)**
- Własna rejestracja aplikacji w Azure (darmowa), zakres `Files.Read`, konta osobiste.
- Pełna kontrola: przeglądanie folderów, metadane (pole `audio` w `driveItem`), strumieniowanie, pobieranie offline.
- Logowanie jest jednorazowe. Jeśli na telefonie jest Microsoft Authenticator, może pomóc w SSO.

**B. Storage Access Framework (prostsza, na start)**
- Aplikacja OneDrive jest na telefonie dostawcą dokumentów, więc plik można wybrać systemowym pickerem.
- Nie wymaga rejestracji w Azure.
- Wady: słabsze indeksowanie całych folderów, zależność od zachowania cudzej aplikacji, utrudnione offline i odświeżanie.

Plan: interfejs `MusicSource` pozwala zacząć od B albo od razu zrobić A. Rekomendacja: A, bo B nie da dobrej biblioteki ani kontroli nad offline.

Pliki offline z aplikacji OneDrive: leżą w jej prywatnym katalogu, więc nie można ich czytać bezpośrednio. Przez SAF aplikacja może dostać kopię lokalną (do sprawdzenia na telefonie), ale nie da się niezawodnie rozpoznać, które pliki są offline. Dlatego offline realizujemy własnym pobieraniem (Graph), a SAF dodajemy później jako źródło "Pliki z innych aplikacji".

## Architektura

- Odtwarzanie: Media3 ExoPlayer w `MediaLibraryService` (tło, powiadomienie, ekran blokady, Bluetooth, później Android Auto).
- Źródła: interfejs `MusicSource` z `LocalSource` (MediaStore, `READ_MEDIA_AUDIO`) i `OneDriveSource` (Graph).
- OneDrive: tymczasowy link `@microsoft.graph.downloadUrl` wygasa, więc trzeba go odświeżać. Własny `DataSource` do ExoPlayera.
- Offline: pobrane pliki w pamięci aplikacji, stan w Room.
- Dane: Room (biblioteka, kolejka, playlisty), DataStore (ustawienia).
- UI: Compose, MVVM, nawigacja Biblioteka / Odtwarzanie / Ustawienia.
- DI: Hilt.

## Tryb samochodowy

1. Własny ekran: duże przyciski, wysoki kontrast, minimum interakcji, brak pisania. Możliwe automatyczne uruchomienie po połączeniu z Bluetooth auta (ustawienie).
2. Android Auto: drzewo przeglądania w `MediaLibraryService`, zgodność z wytycznymi aplikacji Android for Cars. Etap późniejszy, bo wymaga osobnych testów i przeglądu w Play.

## Etapy

1. Szkielet: nawigacja, motyw, Hilt, Room.
2. Odtwarzacz i serwis w tle dla plików lokalnych, kolejka, powiadomienie.
3. Biblioteka lokalna: utwory, albumy, wykonawcy, wyszukiwanie.
4. OneDrive: logowanie, przeglądanie folderów, strumieniowanie, odświeżanie linków.
5. Offline z OneDrive i własny tryb samochodowy.
6. Playlisty, timer uśpienia, equalizer, zapamiętywanie pozycji (audiobooki).
7. Android Auto.
8. Publikacja w Google Play.

## Prawo i zgodność

Licencje zależności (wszystkie otwarte, zgodne z dystrybucją w Play):
- Media3, Compose, Room, Jetpack: Apache 2.0.
- MSAL dla Androida: MIT.
- Każdą nową bibliotekę sprawdzać przed dodaniem. Zależności muszą być zgodne z GPLv3 (Apache 2.0, MIT, BSD są w porządku). Unikać GPLv2-only i bibliotek zamkniętych.
- Licencja aplikacji: GPLv3. Zależności na Apache 2.0 i MIT są z nią zgodne. Nazwa "Szuflada" i grafika nie są objęte licencją (zanotować w README).
- Pliki local.properties, keystore i klucze podpisywania nie trafiają do repozytorium (sprawdzić .gitignore przed pierwszym commitem).
- Dodać ekran "Licencje open source" (np. plugin oss-licenses Google).

OneDrive:
- Wyłącznie oficjalne API Microsoft Graph, zgodnie z warunkami Microsoft. Bez scrapowania i nieoficjalnych endpointów.
- Nazwa i ikona aplikacji nie mogą sugerować powiązania z Microsoft. Nazwy "OneDrive" używać opisowo ("działa z OneDrive"), zgodnie z wytycznymi marki.
- Prosić tylko o minimalny zakres (`Files.Read`).

MP3 i treści:
- Format MP3 jest wolny od patentów (wygasły). Odtwarzamy tylko pliki użytkownika, bez pobierania ani dystrybucji cudzych treści.

Google Play:
- Polityka prywatności (wymagana, zwłaszcza przy logowaniu do konta Microsoft).
- Formularz Data Safety zgodny z faktycznym działaniem.
- Zgodność z wymaganiami targetSdk i polityką uprawnień (tylko `READ_MEDIA_AUDIO`, powiadomienia, usługa pierwszoplanowa typu mediaPlayback).
- Wytyczne Android for Cars przed wdrożeniem Android Auto.

Buy Me a Coffee:
- Polityka płatności Google Play ogranicza linkowanie do zewnętrznych płatności z poziomu aplikacji. Ryzyko jest największe, gdy wsparcie odblokowuje funkcje lub wygląda jak zakup cyfrowy.
- Decyzja: na razie link tylko na stronie projektu. Bez linku w aplikacji i bez wzmianki o płatnościach w opisie sklepu, dopóki nie sprawdzimy aktualnej polityki Play. Ewentualna alternatywa na później: napiwek przez Google Play Billing.
- Wsparcie nie może niczego odblokowywać. Przed publikacją przeczytać aktualną politykę Play.

## Otwarte pytania

- Nazwa: Szuflada (zmieniona z Szuflada po sprawdzeniu UPRP: brak znaku w klasie 9, w klasie 41 jest `Szuflada Wspomnień` Z.540568). Do sprawdzenia: EUIPO, Google Play, GitHub, domena.




