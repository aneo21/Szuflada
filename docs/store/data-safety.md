# Google Play: formularz „Bezpieczeństwo danych” (projekt odpowiedzi)

> Projekt na podstawie obecnego kodu. Przed wysłaniem porównaj z aktualnym formularzem w Play Console, bo pytania się zmieniają.

## Zbieranie i udostępnianie

- **Czy aplikacja zbiera lub udostępnia dane użytkownika?** Nie.
  - Wyjaśnienie: wszystkie dane (biblioteka, playlisty, ustawienia, pobrane pliki) zostają na urządzeniu. Według definicji Google „zbieranie” oznacza przesyłanie danych poza urządzenie do dewelopera lub stron trzecich. Połączenie z OneDrive odbywa się bezpośrednio między użytkownikiem a Microsoft na jego żądanie i służy dostępowi do jego własnych plików.
  - Do sprawdzenia: czy Google uznaje logowanie przez MSAL i odczyt plików z OneDrive za „zbieranie”. Jeśli tak, zaznaczyć:
    - Pliki i dokumenty → Pliki audio (czytane, nie udostępniane, potrzebne do funkcji aplikacji, opcjonalne),
    - Informacje osobiste → Adres e-mail (nazwa konta Microsoft wyświetlana w Ustawieniach, opcjonalne).
- **Czy dane są szyfrowane podczas przesyłania?** Tak (HTTPS do Microsoft Graph).
- **Czy użytkownik może poprosić o usunięcie danych?** Tak: wylogowanie usuwa dane OneDrive z telefonu; wyczyszczenie danych aplikacji usuwa wszystko.

## Uprawnienia do uzasadnienia

| Uprawnienie | Po co |
|---|---|
| `READ_MEDIA_AUDIO` | Odczyt plików muzycznych z wybranych folderów. |
| `POST_NOTIFICATIONS` | Powiadomienie odtwarzacza i postęp pobierania. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Odtwarzanie w tle. |
| `FOREGROUND_SERVICE_DATA_SYNC` | Pobieranie plików z OneDrive do słuchania offline. |
| `INTERNET` | OneDrive. |
| `BLUETOOTH_CONNECT` | Opcjonalne: rozpoznanie połączenia z wybranym autem. |
| `MODIFY_AUDIO_SETTINGS` | Korektor dźwięku. |

Typ usługi pierwszoplanowej `dataSync` może wymagać deklaracji w Play Console (formularz usług pierwszoplanowych) z opisem i ewentualnie nagraniem.

## Inne deklaracje

- Reklamy: brak.
- Grupa docelowa: 13+ lub 18+ (do decyzji), nie dla dzieci.
- Dostęp do aplikacji dla recenzentów: wszystkie funkcje poza OneDrive działają bez logowania; OneDrive wymaga konta Microsoft (recenzent może użyć własnego).
- Android Auto: aplikacja multimedialna, wymaga przeglądu jakości Android for Cars.
