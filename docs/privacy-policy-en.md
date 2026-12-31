# Szuflada privacy policy

Polska wersja: [privacy-policy](privacy-policy.md)

Last updated: 31 December 2026

## Who is responsible

Szuflada is developed by aneo21, contact: szuflada.app@gmail.com. The source code is public: https://github.com/aneo21/Szuflada

## In short

Szuflada does not collect or send any data about you to its developer. There are no ads, no analytics and no tracking. Everything the app stores stays on your phone.

## What data the app uses and why

**Music files on your phone.** With your permission ("Music and audio"), the app reads the list of audio files in the folders you choose and their tags (title, artist, album, cover) to build the library and play them. This data stays on the phone.

**OneDrive (optional).** If you sign in with a Microsoft account:
- sign-in is handled by Microsoft (the MSAL library); the app never sees your password,
- the app only asks to read files (`Files.Read`) and your account name (`User.Read`),
- the list of audio files in the chosen folders, their tags and cover thumbnails are fetched from Microsoft Graph and stored in the library on the phone,
- tracks are streamed directly from OneDrive, and files you download for offline listening are stored in the app's storage.

The connection is only between your phone and Microsoft. The developer has no access to your account or files. Microsoft's processing is described in the Microsoft privacy statement: https://privacy.microsoft.com/

Signing out in Settings removes that account's index and downloaded files from the phone.

**Bluetooth (optional).** If you choose a car in "Car mode when the car connects", the app uses the "Nearby devices" permission to list paired devices and to recognise the connection to the chosen car. It stores only the name and address of that device, on the phone.

**Settings and playback state.** The queue, playback positions, playlists and settings are stored on the phone.

**Notifications.** The notification permission is used to show the player and download progress.

## Sharing

The app does not sell or share data with third parties. The only outside service is Microsoft OneDrive, and only when you sign in yourself.

## Storage and deletion

Data is kept on the phone while the app is installed. You can delete it by clearing the app's data in the system settings or by uninstalling the app. Android backup may include the app's settings, depending on your phone's settings.

## Children

The app is not directed at children and does not knowingly collect children's data.

## Changes

Changes to this policy are announced by updating this page and the date at the top.

## Contact

szuflada.app@gmail.com
