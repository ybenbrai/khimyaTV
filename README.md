<p align="center">
  <img src="docs/banner.png" width="480" alt="Khimya TV">
</p>

<h1 align="center">Khimya TV</h1>

<p align="center">
  A free, legal live‑TV app for <b>Google TV / Android TV</b>.<br>
  Thousands of free channels, sorted into categories and countries, in a fast black‑and‑red interface built for the remote.<br>
  <b>No TV at hand?</b> <a href="https://ybenbrai.github.io/khimyaTV/">Watch in your browser →</a>
</p>

<p align="center">
  <img src="docs/screenshots/home.jpg" width="900" alt="Home screen">
</p>

---

## Contents

- [Features](#features)
- [Screenshots](#screenshots)
- [Where the channels come from](#where-the-channels-come-from)
- [Installation](#installation)
  - [1. Prepare the TV](#1-prepare-the-tv-one-time)
  - [2. Build the app](#2-build-the-app)
  - [3. Install it on the TV](#3-install-it-on-the-tv)
- [Browser version](#browser-version)
- [Usage](#usage)
  - [Navigating](#navigating)
  - [Watching](#watching)
  - [Settings reference](#settings-reference)
  - [Adding your own playlist](#adding-your-own-playlist)
- [Troubleshooting](#troubleshooting)
- [Project structure](#project-structure)
- [Legal](#legal)

---

## Features

- **Thousands of free channels** from public, legal M3U playlists, merged and de‑duplicated.
- **Language filter:** keep only the languages you want (default: Arabic, French, English, Russian). Other languages aren't downloaded at all, so the app stays fast.
- **Browse by category** (News, Sports, Movies, Kids, Music, Documentary…), **by country** (with flags) or **by source**.
- **Home screen** with *Continue watching*, *Favorites*, *Popular in my country* and category rows.
- **Search** across channel names, categories and countries.
- **Favorites** (hold OK) and **recently watched**.
- **TV guide:** *Now* (with a progress bar) and *Next* in the player, and the current programme under each channel in the ◀ list. Uses free XMLTV guides ([epgshare01](https://epgshare01.online), [epg.pw](https://epg.pw)) matched by channel name. Covers the major channels of France, Belgium, the UK, Switzerland, Ireland, the US, Canada, Russia, Al Jazeera / beIN and more. Can be switched off in Settings.
- **Player:** zap with ▲/▼, a channel list on ◀, type a channel number, a LIVE status badge (red = live, amber = connecting, grey = offline).
- **Video quality:** *Best available* (up to 4K), *Auto* or *Data saver* (720p), plus an in‑player ▶ menu listing the resolutions each stream offers.
- **Offline channel scanner:** tests every stream and hides the dead ones. Broken channels can be skipped automatically while zapping.
- **4 app languages:** English, Français, العربية and Moroccan Darija (الدارجة), with a full right‑to‑left layout for Arabic.
- **7 themes**, interface size, card size, scrolling style, clock, flags, numbers, start screen, sleep timer and more.
- **Animated splash screen** with the Khimya logo and an optional startup sound.
- **Fast:** cached library, about 1 second to start on a typical Google TV.

## Screenshots

| | |
|---|---|
| ![Splash](docs/screenshots/splash.jpg) | ![Home](docs/screenshots/home.jpg) |
| Animated loading screen | Home: continue watching, popular in your country, categories |
| ![Categories](docs/screenshots/categories.jpg) | ![Countries](docs/screenshots/countries.jpg) |
| Categories | Countries |
| ![Settings](docs/screenshots/settings.jpg) | ![Appearance](docs/screenshots/settings_appearance.jpg) |
| Settings: languages | Settings: appearance & home screen |
| ![Playback](docs/screenshots/settings_playback.jpg) | ![Arabic](docs/screenshots/home_arabic.jpg) |
| Settings: playback & content | Arabic interface (right‑to‑left) |
| ![TV guide](docs/screenshots/guide.jpg) | |
| TV guide: now / next in the player and the channel list | |

## Where the channels come from

Khimya TV contains **no channels itself**. It reads public playlists that link to streams their broadcasters make freely available:

| Source | What it is |
|---|---|
| [iptv-org](https://github.com/iptv-org/iptv) | Community‑maintained list of publicly available channels (downloaded per language) |
| [Free-TV](https://github.com/Free-TV/IPTV) | Curated free‑to‑air channels by country |
| Xumo Play, LG Channels, Vizio WatchFree+, TCL tv+, DistroTV | Free, ad‑supported streaming (FAST) services, via public M3U lists |

Each source can be switched on or off in **Settings → Playlists**. Streams come and go: a channel that works today may disappear tomorrow. Use the **offline scanner** now and then.

---

## Installation

You need a computer (macOS, Linux or Windows) on the **same network** as the TV.

> **Quickest way:** skip building. Download **KhimyaTV.apk** from the
> [latest release](https://github.com/ybenbrai/khimyaTV/releases/latest), do step 1 below,
> then run `adb connect <TV_IP>:5555` and `adb install -r KhimyaTV.apk`.

### 1. Prepare the TV (one time)

1. On the TV: **Settings → System → About**, then click **Android TV OS build** 7 times until it says *"You are now a developer"*.
2. **Settings → System → Developer options** → turn on **USB debugging**.
   On some newer Google TV models, also turn on **Wireless debugging**.
3. Note the TV's IP address: **Settings → Network & Internet →** your Wi‑Fi network.

### 2. Build the app

Requirements:

| Tool | Version |
|---|---|
| JDK | 17 |
| Android SDK | platform `android-35`, build-tools `35.0.0` |
| `adb` | Android platform-tools |

Gradle comes with the project (`./gradlew`), so you don't need to install it.

```sh
git clone https://github.com/ybenbrai/khimyaTV.git
cd khimyaTV

# Tell Gradle where the Android SDK is (or set ANDROID_HOME)
echo "sdk.dir=/path/to/android/sdk" > local.properties

./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`.

<details>
<summary>Installing the requirements on macOS</summary>

```sh
brew install --cask temurin@17
brew install --cask android-commandlinetools android-platform-tools
sdkmanager "platforms;android-35" "build-tools;35.0.0"
yes | sdkmanager --licenses
```
</details>

> The release build is signed with the Android **debug key**, which is fine for installing on your own TV. To publish it anywhere, configure your own signing key in `app/build.gradle.kts`.

### 3. Install it on the TV

```sh
adb connect <TV_IP>:5555
# The first time, the TV asks "Allow USB debugging?" → tick "Always allow" → OK

adb install -r app/build/outputs/apk/release/app-release.apk
```

If your TV shows a pairing code under *Wireless debugging*, pair first:

```sh
adb pair <TV_IP>:<pairing_port>     # enter the 6‑digit code
adb connect <TV_IP>:<port>
```

Khimya TV now appears in **Apps** on the TV. To pin it to the home screen, highlight it, hold **OK** and choose **Add to favourites**.

Launch it from the computer:

```sh
adb shell am start -n com.prism.tv/.MainActivity
```

To update, rebuild and run the same `adb install -r` command. Your favorites and settings are kept.

---

## Browser version

Khimya TV also runs in any modern browser, on a computer, a phone or a TV browser:
**https://ybenbrai.github.io/khimyaTV/**

<p align="center">
  <img src="docs/screenshots/web.jpg" width="800" alt="Khimya TV in a browser">
</p>

- Same channels, categories, countries, favorites, recents, channel numbers and **0 = previous channel**.
- English, French, Arabic and Darija interface, with right‑to‑left layout.
- Works with the mouse, the keyboard (arrows, Enter, Esc) or a TV remote.
- Almost the same settings as the TV app: video quality (adapts to your connection), buffer, scaling, auto‑skip,
  sleep timer, 7 themes, interface and card size, home rows, start screen, your own M3U playlists,
  hiding geo‑restricted / part‑time / offline channels, and a scan that tests every stream in your browser.
- Your favorites and history stay in your browser. Nothing is sent anywhere.

| Key | In the player |
|-----|---------------|
| ▲ / ▼ | Previous / next channel |
| ◀ or Enter | Channel list |
| ▶ | Quality menu |
| 0‑9 | Type a channel number (`0` alone = previous channel) |
| S | Add or remove a favorite (also right‑click a card) |
| F | Full screen |
| M | Mute |
| Esc | Close the list or the player |

**Limits compared with the Android TV app:**
- Browsers block plain `http://` streams on a secure page, so those channels are hidden. Settings shows how many.
- Some streams refuse web browsers, so a few channels that play on the TV won't play here.
- No TV guide: the guide providers don't allow browser access.
- No startup sound: browsers don't allow sound before you click.
- Your own playlists only load if their server allows web browsers.

The browser version is plain HTML, CSS and JavaScript in [`docs/`](docs), with [hls.js](https://github.com/video-dev/hls.js) for HLS playback. There's no build step. To run it locally:

```bash
cd docs && python3 -m http.server 8080   # then open http://localhost:8080
```

## Usage

The first start downloads the playlists, which takes about 10 seconds. After that the app starts from its cache in about a second and refreshes the lists in the background according to **Settings → Auto‑refresh**.

### Navigating

| Key | Action |
|---|---|
| ◀ ▶ ▲ ▼ | Move around |
| **OK** | Open the highlighted section / play the highlighted channel |
| **Hold OK** | Add or remove a favorite |
| **Back** | Go back |

The side menu and the category/country lists **only open when you press OK**, so you can scroll through them freely. When you come back from watching a channel, you return to the same category or country.

### Watching

| Key | Action |
|---|---|
| ▲ / ▼, CH+ / CH− | Previous / next channel (can be inverted in Settings) |
| ◀ | Channel list (▶ or Back closes it) |
| ▶ | Video quality menu (Auto, 4K, 1080p, 720p… depending on the stream) |
| OK | Show channel info |
| Hold OK / Menu | Add or remove a favorite |
| 0–9 | Type a channel number to jump to it |
| 0 (alone) | Back to the previous channel |
| Back | Hide the info bar, then leave the player |

In Arabic and Darija the layout is mirrored, so ◀ and ▶ swap roles.

The info bar shows the channel, its country and category, the resolution being played and a **LIVE** badge:
🔴 red = playing live · 🟠 amber = connecting · ⚪ grey = offline.

### Settings reference

| Section | Options |
|---|---|
| **App language** | English, Français, العربية, الدارجة المغربية |
| **Channel languages** | Which channel languages to keep (Arabic, French, English, Russian, Spanish, Portuguese, German, Italian, Turkish, Persian, Hindi, Chinese, Dutch, Ukrainian) or *All languages*. Changing this reloads the playlists. |
| **Appearance** | Theme (Khimya black & red, Blood moon, Midnight blue, Emerald, Royal purple, Sunset orange, Rose), interface size, scrolling style (*Classic*: the list stays still until you reach the edge; *Follow focus*), card size, channel numbers, country flags, clock |
| **Home screen** | Show/hide the *Continue watching*, *Favorites* and *Popular in my country* rows; preferred country |
| **Startup** | Open on (Home, Favorites, All channels, Last watched channel), loading animation (full, short, off), startup sound |
| **Playback** | Video quality (Best available / Auto / Data saver), buffer (low latency ↔ stable), video scaling (fit, stretch, zoom/crop), sleep timer (15–120 min), skip offline channels automatically, invert ▲/▼, info bar display time |
| **Content** | Hide adult, geo‑restricted, part‑time and offline channels; **Scan for offline channels**; restore channels marked offline |
| **Playlists** | Enable/disable each source, add your own M3U, refresh now, auto‑refresh interval |
| **Data** | Clear history, clear favorites |

### Adding your own playlist

**Settings → Playlists → Add your own M3U playlist**, then enter a name and the URL of any `.m3u` / `.m3u8` playlist. To remove it, hold **OK** on it.

> Only add playlists you have the right to use.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| `adb connect` says *unauthorized* | Look at the TV: accept the *Allow debugging?* prompt. If it doesn't appear, run `adb disconnect` then `adb connect` again. |
| `adb connect` times out | Check the TV and the computer are on the same network, and that USB/Wireless debugging is on. |
| A channel shows *unavailable* | The stream is down or blocked in your country. Free streams change often. Run **Scan for offline channels**. |
| A channel works but is low quality | Press ▶ in the player and pick a higher resolution. Many free streams top out at 720p or 1080p. |
| A channel or country I want is missing | Turn on its language in **Settings → Channel languages**, or turn off *Hide geo‑restricted / part‑time*. |
| The app name or icon didn't update on the home screen | Open **Apps**, or restart the TV. The launcher caches icons. |

## Project structure

```
app/src/main/java/com/prism/tv/
├── MainActivity.kt        Entry point: theme, language, scaling, splash, startup sound
├── AppModel.kt            App state (library, favorites, player session, scanner, sleep timer)
├── data/
│   ├── Models.kt          Channel / Source models and the built-in sources
│   ├── M3uParser.kt       Fast M3U parser, category/country/language detection
│   ├── Repository.kt      Downloads, caching, language filtering, stream scanner
│   └── Prefs.kt           Settings and their options
└── ui/
    ├── HomeScreen.kt      Side menu, home rows, categories/countries/sources browser, search
    ├── PlayerScreen.kt    ExoPlayer, info bar, channel list, quality menu
    ├── SettingsScreen.kt  All settings
    ├── Splash.kt          Animated loading screen
    ├── Components.kt      Cards, rows, themes, scrolling behaviour
    └── I18n.kt            Translations (EN, FR, AR, Darija)
```

Built with Kotlin, Jetpack Compose for TV, Media3 ExoPlayer (HLS/DASH), OkHttp and Coil.

```
docs/                      Browser version (served by GitHub Pages)
├── index.html
├── app.js                 Playlist loading, M3U parser, views, player, keyboard navigation, translations
├── app.css
└── vendor/hls.min.js      hls.js 1.7.5
```

## Legal

Khimya TV is a player. It does **not** host, sell or redistribute any content, and it ships with links only to public playlists of streams that their owners make freely available. It contains no paid, pirated or subscription channels. If you are a rights holder and a stream should not be listed, please contact the maintainers of the upstream playlist (for example [iptv-org](https://github.com/iptv-org/iptv)).
