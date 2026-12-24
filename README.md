<div align="center">

<img src="docs/icon.svg" width="96" alt="">

# NotiSpeak

**Hear your notifications through your headphones.**<br>
Announce Notifications from iPhone and AirPods, for any Android phone and any headphones.

[![Build](https://github.com/icyreimu/notispeak/actions/workflows/build.yml/badge.svg)](https://github.com/icyreimu/notispeak/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/icyreimu/notispeak)](https://github.com/icyreimu/notispeak/releases/latest)
![Android 8.1+](https://img.shields.io/badge/Android-8.1%2B-3ddc84)
![No internet permission](https://img.shields.io/badge/internet%20permission-none-0b57d0)

[**Download the latest APK**](https://github.com/icyreimu/notispeak/releases/latest)

<img src="docs/light.png" width="260" alt="Settings screen in light mode">&nbsp;&nbsp;
<img src="docs/options.png" width="260" alt="Options for when to announce">&nbsp;&nbsp;
<img src="docs/dark.png" width="260" alt="App list in dark mode">

</div>

## What it sounds like

| Notification | What you hear |
|---|---|
| A message | "From Alex on Discord. Are you free tonight?" |
| A group chat | "From Alex in Book club on WhatsApp. See you at 7." |
| Any other app | "From Calendar. Dentist at 3 pm" |
| Two in a row | "From Alex on Discord. Hello. **And from** Sam on WhatsApp. Running late." |

## Features

- **Pick your apps.** Chat, social and email apps are listed first, and everything else is searchable.
- **Read as much as you like:** just who it's from, the first sentence, the first line or the whole message.
- **Quiet when it should be.** Skips silent notifications, repeats, your own messages and anything during a call. It can also respect Do Not Disturb, wait until the phone is locked, or only speak with headphones on.
- **Plays nicely with audio.** Lowers your music while it talks, lets the notification sound play first, and stops the moment your headphones disconnect.
- **Your choice of voice.** Works with any offline voice on your phone, with speed and pitch controls.
- **Quick Settings tile** to pause and resume.

## Private and light

- **Nothing leaves your phone.** The app has no internet permission. Speech comes from your phone's own text-to-speech engine.
- **Idle until needed.** Android wakes it when a notification arrives, so there's no polling. The speech engine loads when there's something to say and is released after a minute of quiet.
- **Small.** The APK is about 1 MB.

## Install

1. Download `NotiSpeak.apk` from the [latest release](https://github.com/icyreimu/notispeak/releases/latest) and open it on your phone.
2. Open NotiSpeak and turn on notification access when it asks.
3. Choose the apps you want to hear.

> [!TIP]
> **Is the notification access switch greyed out?** Android restricts apps installed from outside the Play Store. Go to **Settings → Apps → NotiSpeak → ⋮ → Allow restricted settings**, then try again.

## Build it yourself

You need JDK 17 and the Android SDK (Android Studio includes both).

```sh
git clone https://github.com/icyreimu/notispeak.git
cd notispeak
./gradlew assembleRelease
```

The APK ends up in `app/build/outputs/apk/release/`. It's signed with your debug key unless you set `SIGNING_KEYSTORE`, `SIGNING_PASSWORD` and `SIGNING_ALIAS`.

<details>
<summary><b>How the code is laid out</b></summary>

| File | What it does |
|---|---|
| `AnnounceService.kt` | Receives notifications and decides which to announce |
| `Formatter.kt` | Turns a notification into a sentence |
| `Announcer.kt` | Queues and speaks announcements, and manages the speech engine |
| `MainActivity.kt`, `Components.kt` | The settings screen, in Jetpack Compose and Material 3 |
| `RecommendedApps.kt` | The apps listed first |
| `Prefs.kt` | Saved settings |
| `ToggleTile.kt` | The Quick Settings tile |

</details>

## Licence

[MIT](LICENSE)
