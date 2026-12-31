# Szuflada

Odtwarzacz MP3 na Androida: pliki z pamięci telefonu i z OneDrive (strumieniowanie i offline), z trybem samochodowym.

Repozytorium: https://github.com/aneo21/Szuflada

## Status

Aplikacja jest we wczesnej fazie rozwoju. Plan i stan prac: [docs/PLAN.md](docs/PLAN.md).

**Działa teraz**
- Biblioteka z plików na telefonie (`MediaStore`): utwory, albumy i wykonawcy, wyszukiwanie.
- Odtwarzanie w tle z powiadomieniem, ekranem blokady i przyciskami słuchawek.
- Ekran odtwarzania z suwakiem, losowym odtwarzaniem i powtarzaniem.
- Kolejka: podgląd, przeskakiwanie, usuwanie, zmiana kolejności przeciąganiem, "odtwórz jako następny" i "dodaj do kolejki".
- Miniodtwarzacz nad paskiem zakładek.
- Zapamiętywanie kolejki, pozycji i trybów odtwarzania po zamknięciu aplikacji.
- Interfejs po polsku i angielsku.

**Planowane**
- OneDrive (konto osobiste): przeglądanie, strumieniowanie i pobieranie offline.
- Własny tryb samochodowy, później Android Auto.
- Playlisty, timer uśpienia, equalizer.
- Publikacja w Google Play.

## Budowanie

Wymagania: Android Studio (aktualna stabilna wersja) i Android SDK 37. Aplikacja wymaga Androida 14 (API 34) lub nowszego.

1. Sklonuj repozytorium i otwórz katalog w Android Studio.
2. Poczekaj na synchronizację Gradle. Przy pierwszym uruchomieniu Gradle pobierze potrzebny JDK (toolchain 25).
3. Uruchom konfigurację `app` na telefonie lub emulatorze.

Z wiersza poleceń:

```
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Plik `local.properties` (ścieżka do SDK) jest tworzony przez Android Studio i nie trafia do repozytorium.

Ikony aplikacji powstają z `docs/ikona neon.png` skryptem `tools/make-icons.ps1` (uruchamiany z katalogu głównego repozytorium, `-Preview` pokazuje podgląd). Skrypt zapisuje też ikonę do Google Play w `docs/store/play-icon-512.png`.

## Technologie

Kotlin, Jetpack Compose (Material 3), Media3 (ExoPlayer i sesja multimedialna), Room, DataStore, Hilt.

## Licencja

Kod jest udostępniony na licencji [GNU General Public License v3.0](LICENSE) lub nowszej (GPL-3.0-or-later), z dodatkowym pozwoleniem z sekcji 7 opisanym niżej. Każdy plik źródłowy ma nagłówek licencyjny z tym pozwoleniem.

### Dodatkowe pozwolenie (sekcja 7 GPLv3)

> If you modify this Program, or any covered work, by linking or combining it with the Google Play services libraries (com.google.android.gms and com.google.android.libraries.identity.googleid) or the Microsoft Display Mask library (com.microsoft.device.display:display-mask), as used by the Microsoft Authentication Library (MSAL), or with modified versions of those libraries, containing parts covered by the terms of their respective licenses, the licensors of this Program grant you additional permission to convey the resulting work.

Po polsku, w skrócie: wolno rozpowszechniać Szufladę połączoną z tymi bibliotekami, choć nie są one wolnym oprogramowaniem. Wiążący jest tekst angielski powyżej. Pozwolenie dotyczy kodu autora; osoby, które dodadzą własne zmiany, mogą (ale nie muszą) objąć nim swój kod.

### Zależności niebędące wolnym oprogramowaniem

Logowanie do OneDrive korzysta z biblioteki Microsoft MSAL (licencja MIT), która dołącza biblioteki Google Play services (licencja Android SDK) i Microsoft Display Mask (bez podanej licencji). To wada: bez nich logowanie do OneDrive nie działa w obecnej wersji. Mile widziane są zmiany, które pozwolą z nich zrezygnować. Pozostałe biblioteki mają licencje Apache 2.0, MIT lub BSD; pełna lista jest w aplikacji: Ustawienia → Ogólne → Licencje open source.

### Nazwa i grafika

Nazwa "Szuflada" i grafika (ikony, logo) nie są objęte tą licencją.

Aplikacja nie jest powiązana z firmą Microsoft. OneDrive jest znakiem towarowym Microsoft.