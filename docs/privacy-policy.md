# Polityka prywatności aplikacji Szuflada

> **Projekt do uzupełnienia przed publikacją.** Pola w nawiasach kwadratowych `[...]` trzeba wypełnić. Tekst opisuje aplikację w obecnej wersji; po zmianach w działaniu aplikacji trzeba go zaktualizować. Nie jest poradą prawną.

Ostatnia aktualizacja: [data publikacji]

## Kto odpowiada za aplikację

Szufladę rozwija [imię i nazwisko albo nazwa dewelopera z konta Google Play], kontakt: [adres e-mail kontaktowy]. Kod źródłowy jest publiczny: https://github.com/aneo21/Szuflada

## Krótko

Szuflada nie zbiera ani nie wysyła danych o tobie do autora aplikacji. Nie ma reklam, analityki ani śledzenia. Wszystko, co aplikacja zapisuje, zostaje na twoim telefonie.

## Jakie dane aplikacja przetwarza i po co

**Pliki muzyczne na telefonie.** Za twoją zgodą (uprawnienie „Muzyka i dźwięk”) aplikacja czyta listę plików audio z wybranych folderów i ich tagi (tytuł, wykonawca, album, okładka), żeby zbudować bibliotekę i je odtwarzać. Dane te zostają na telefonie.

**OneDrive (opcjonalnie).** Jeśli zalogujesz się kontem Microsoft:
- logowanie odbywa się przez Microsoft (biblioteka MSAL); aplikacja nie widzi twojego hasła,
- aplikacja prosi tylko o odczyt plików (`Files.Read`) i nazwę konta (`User.Read`),
- lista plików audio z wybranych folderów, ich tagi i miniatury okładek są pobierane z Microsoft Graph i zapisywane w bibliotece na telefonie,
- utwory są odtwarzane bezpośrednio z OneDrive, a pliki, które pobierzesz do słuchania offline, są zapisywane w pamięci aplikacji.

Połączenie odbywa się wyłącznie między twoim telefonem a Microsoft. Autor aplikacji nie ma dostępu do twojego konta ani plików. Przetwarzanie danych po stronie Microsoft opisuje oświadczenie o ochronie prywatności Microsoft: https://privacy.microsoft.com/

Wylogowanie w Ustawieniach usuwa z telefonu indeks i pobrane pliki tego konta.

**Bluetooth (opcjonalnie).** Jeśli wybierzesz auto w ustawieniu „Tryb samochodowy po połączeniu z autem”, aplikacja korzysta z uprawnienia „Urządzenia w pobliżu”, żeby pokazać listę sparowanych urządzeń i rozpoznać połączenie z wybranym autem. Zapisuje tylko nazwę i adres wybranego urządzenia, na telefonie.

**Ustawienia i stan odtwarzania.** Kolejka, pozycje odtwarzania, playlisty i ustawienia są zapisywane na telefonie.

**Powiadomienia.** Uprawnienie do powiadomień służy do pokazania odtwarzacza i postępu pobierania.

## Udostępnianie danych

Aplikacja nie sprzedaje ani nie udostępnia danych stronom trzecim. Jedyną zewnętrzną usługą jest Microsoft OneDrive, i tylko wtedy, gdy sam się zalogujesz.

## Przechowywanie i usuwanie

Dane są przechowywane na telefonie, dopóki aplikacja jest zainstalowana. Możesz je usunąć, czyszcząc dane aplikacji w ustawieniach systemu albo odinstalowując aplikację. Kopia zapasowa Androida może obejmować ustawienia aplikacji zgodnie z ustawieniami twojego telefonu.

## Dzieci

Aplikacja nie jest skierowana do dzieci i nie zbiera świadomie danych dzieci.

## Zmiany

O zmianach w tej polityce informujemy, aktualizując tę stronę i datę na górze.

## Kontakt

[adres e-mail kontaktowy]
