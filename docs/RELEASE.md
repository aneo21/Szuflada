# Wydanie w Google Play

Instrukcja krok po kroku. Klucze i hasła nigdy nie trafiają do repozytorium (`*.jks`, `*.keystore` i `keystore.properties` są w `.gitignore`).

## 1. Klucz do przesyłania (upload key), jednorazowo

Google Play podpisuje aplikację własnym kluczem (Play App Signing). Ty podpisujesz tylko pliki, które przesyłasz, kluczem do przesyłania.

```
"C:\Users\<ty>\AppData\Local\Programs\Android Studio\jbr\bin\keytool.exe" -genkeypair -v ^
  -keystore D:\klucze\szuflada-upload.jks -alias szuflada -keyalg RSA -keysize 4096 -validity 10000
```

- Trzymaj plik `.jks` poza katalogiem projektu i zrób jego kopię zapasową (np. w menedżerze haseł). Utrata klucza do przesyłania da się naprawić przez Play Console, ale wymaga kontaktu z Google.
- Hasła zapisz w menedżerze haseł.

## 2. Plik `keystore.properties`

W katalogu głównym projektu (obok `settings.gradle.kts`) utwórz `keystore.properties`:

```
storeFile=D:/klucze/szuflada-upload.jks
storePassword=...
keyAlias=szuflada
keyPassword=...
# Uzupełnij po kroku 4 (skrót klucza podpisywania aplikacji z Play Console, w base64):
msalSignatureHash=
```

Bez tego pliku wersja release się buduje, ale nie jest podpisana, a logowanie do OneDrive w niej nie zadziała.

## 3. Pierwsze przesłanie (test wewnętrzny)

1. Podnieś `versionCode` (i w razie potrzeby `versionName`) w `app/build.gradle.kts`.
2. `gradlew :app:bundleRelease` → plik `app/build/outputs/bundle/release/app-release.aab`.
3. Play Console → aplikacja → Testowanie → Test wewnętrzny → nowa wersja → prześlij `.aab`.

## 4. Skrót klucza dla MSAL (OneDrive)

Aplikacja zainstalowana ze sklepu jest podpisana kluczem Google, a nie twoim kluczem do przesyłania, więc logowanie do OneDrive potrzebuje skrótu klucza Google:

1. Play Console → Testowanie i wydania → Konfiguracja → Integralność aplikacji → Podpisywanie aplikacji → **Certyfikat klucza podpisywania aplikacji → odcisk SHA-1**.
2. Zamień go na base64:
   `powershell -ExecutionPolicy Bypass -File tools\sha1-to-base64.ps1 <SHA-1 z Play Console>`
3. Portal Entra → rejestracja **Szuflada** → Uwierzytelnianie → platforma Android → **Dodaj** drugi skrót podpisu (ten z kroku 2) dla pakietu `io.github.aneo21.szuflada`. Skrót klucza debug zostaw, żeby działały wersje testowe.
4. Wpisz wynik do `msalSignatureHash` w `keystore.properties`, zbuduj ponownie (`bundleRelease`) z wyższym `versionCode` i prześlij.

## 5. Przed publikacją

- Polityka prywatności: `docs/privacy-policy.md` (PL) i `docs/privacy-policy-en.md` (EN). Po włączeniu GitHub Pages (repozytorium → Settings → Pages → Deploy from a branch → `main`, folder `/docs`) adresy to:
  `https://aneo21.github.io/Szuflada/privacy-policy` i `https://aneo21.github.io/Szuflada/privacy-policy-en`. Adres wpisz w Play Console. Adres kontaktowy: szuflada.app@gmail.com.
- Bezpieczeństwo danych: odpowiedzi w `docs/store/data-safety.md`.
- Opis i grafiki: `docs/store/listing.md`, ikona `docs/store/play-icon-512.png`.
- Deklaracja usługi pierwszoplanowej typu `dataSync` (pobieranie offline).
- Android Auto: przegląd jakości aplikacji multimedialnych.

## Test wersji release bez klucza wydania

`gradlew :app:assembleRelease -PreleaseWithDebugKey` buduje zoptymalizowaną wersję podpisaną kluczem debug (instaluje się na miejsce wersji z Android Studio, OneDrive działa):
`adb install -r app\build\outputs\apk\release\app-release.apk`
