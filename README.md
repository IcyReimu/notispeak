<p align="center">
  <img src="docs/icon.svg" width="92" alt="NotiSpeak" align="middle">
  &nbsp;&nbsp;&nbsp;
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/wordmark-dark-v1.png">
    <img src="docs/wordmark-light-v1.png" width="160" alt="NotiSpeak" align="middle">
  </picture>
</p>

<p align="center">
  Reads your notifications aloud, like Announce Notifications on iPhone, with any headphones.
</p>

<p align="center">
  <a href="https://github.com/icyreimu/notispeak/releases/latest"><b>Download the latest release</b></a>
</p>

<p align="center">
  <img src="docs/light.png" width="31%" alt="Settings screen in light mode">
  <img src="docs/options.png" width="31%" alt="Options for when to announce">
  <img src="docs/dark.png" width="31%" alt="App list in dark mode">
</p>

Example: a Discord message from Alex is read out as "From Alex on Discord. Are you free tonight?" If a second message arrives straight after, it begins "And from", so you know it's a new one.

## Features

- Choose which apps are announced
- Read the sender only, first sentence, first line or whole message
- Skips silent notifications, repeats, your own messages and anything during a call
- Optionally respect Do Not Disturb, or speak only when locked or with headphones on
- Lowers your music while talking and stops if your headphones disconnect
- Works with any offline voice, with adjustable speed, pitch and delay
- Quick Settings tile to pause and resume
- No internet permission, so nothing leaves your phone

## Install

Requires Android 8.1 or newer.

1. **[Download for Android](https://github.com/icyreimu/notispeak/releases/latest)**, then open `NotiSpeak.apk`.
2. Turn on notification access when asked.
3. Choose your apps.

If the access switch is greyed out, go to **Settings → Apps → NotiSpeak → ⋮ → Allow restricted settings** and try again.

## Build

With JDK 17 and the Android SDK:

```sh
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. It's signed with your debug key unless `SIGNING_KEYSTORE`, `SIGNING_PASSWORD` and `SIGNING_ALIAS` are set.

## Licence

[MIT](LICENSE)
