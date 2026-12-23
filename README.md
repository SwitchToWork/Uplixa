<div align="center">

<br/>

<img src="Logo.png" alt="Uplixa app icon" width="160" />

# Uplixa

### An upload client for Android, in the Pebble design language

<br/>

[![Latest release](https://img.shields.io/github/v/release/SwitchToWork/Uplixa?style=for-the-badge&labelColor=0d1117)](https://github.com/SwitchToWork/Uplixa/releases)
[![Downloads](https://img.shields.io/github/downloads/SwitchToWork/Uplixa/total?style=for-the-badge&labelColor=0d1117)](https://github.com/SwitchToWork/Uplixa/releases)
[![Stars](https://img.shields.io/github/stars/SwitchToWork/Uplixa?style=for-the-badge&labelColor=0d1117)](https://github.com/SwitchToWork/Uplixa/stargazers)
[![License](https://img.shields.io/github/license/SwitchToWork/Uplixa?style=for-the-badge&labelColor=0d1117)](https://github.com/SwitchToWork/Uplixa/blob/uplixa-m3e/LICENSE)

<br/>

[**About**](#about) · [**Features**](#features) · [**What's new**](#whats-new) · [**Install**](#install) · [**Build**](#build) · [**Credits**](#credits)

---

</div>

## About

**Uplixa** is a free, open-source upload client for Android, in the [Pebble](https://github.com/SwitchToWork/Auris)
design language. Send a file to twelve free hosts, download straight from a link, and share from any
app — no account, no tracking, no store listing.

It is a rewrite: Uplixa 3.6.1 was a Java app with a WebView for its interface, and every screen here
is Compose, with every transfer engine ported to Kotlin.

- **Author** — BonkerUnkil (Bonki), owned by MockUpToAlive · [Telegram](https://t.me/WorkFluentlySupport)
- **Original app** — Uplixa 3.6.1 · [SwitchToWork/Uplixa](https://github.com/SwitchToWork/Uplixa/tree/main)
- **Design language** — Pebble, by Convx Project · [SwitchToWork/Auris](https://github.com/SwitchToWork/Auris)
- **Licence** — GPL-3.0 · [LICENSE](LICENSE) and [NOTICE](NOTICE)

## Features

- **Twelve hosts, one list** — GoFile, Buzzheavier, FileDitch, send.cm, Pixeldrain, temp.sh, filebin,
  VikingFile, Wormhole, file.io, tmpfiles and your own server. Each says its size limit honestly.
- **A share panel, not a second app** — share a file from any app and it uploads as a sheet over what
  you were doing. The host row is every host, one tap each, reorderable by dragging.
- **Downloads that survive** — parts, resume, a speed cap, Wi-Fi only, SHA-256, and a queue that keeps
  going when the app is closed.
- **Wormhole, encrypted on the device** — RFC 8188 AES-128-GCM, with the key in the link's fragment so
  it never reaches the server.
- **Google Drive without a Google sign-in** — the file is written through Android's own picker, so the
  Drive app does it with the permission you grant, and Uplixa never holds a token.
- **Yours to look at** — light, dark and true black, eighteen palettes, six launcher icons, and every
  surface fading from one room to the next.

## What's new

| | |
|---|---|
| **New** | The share panel in Material 3's expressive register — cookie-shaped tiles that spring in, cards whose shape and colour answer their state, and large buttons |
| | Every host in the panel, in a scrolling row you can reorder by dragging and flip to either end |
| | Setup pages: a weighted progress rail, a hero with satellites, the real controls for each step, and a Developer page |
| | Changelog in the app — one file per release, under Settings → App → Changelog |
| **Better** | One-handed pages: Upload, Download and Files keep their one action above the bar |
| | The navigation is a flat slab that steps aside for any panel or page opened over it |
| | What's New reads the changelog file that shipped with the build, not a block of text compiled into it |
| | Real data where it belongs: Telegram's own preview for the channel, GitHub's API for the stars |
| **Fixed** | The panel's host row reorders on release, and a finished upload is re-sent when you change its host |
| | Pictures stay put: the About portraits and the Files thumbnails are kept in memory across scrolls |
| | The share panel's window is see-through again, instead of black behind the sheet |

## Install

**Android** — download the APK from the [releases page](https://github.com/SwitchToWork/Uplixa/releases)
and open it. Android will ask you to allow installs from this source the first time.

**Windows and Linux** — the desktop build is a Compose Multiplatform app in the same design
language. `.github/workflows/desktop.yml` builds every format on each push and attaches them to the
releases:

| | |
|---|---|
| **Windows, portable** | `Uplixa-<version>-windows-portable.zip` — unpack it anywhere and run `Uplixa\Uplixa.exe`. Its own runtime is inside the folder: nothing to install, no admin rights. |
| **Windows, installer** | `Uplixa-<version>-windows.exe` or `.msi` — installs per-user into `%LOCALAPPDATA%\Uplixa`, so Windows never asks for elevation. If it reports **2503**, Windows Installer is being denied a write: run it from a local folder (not OneDrive or a network path), or just use the portable zip. |
| **Linux, any distribution** | `Uplixa-<version>-linux-x86_64.AppImage` — one file, `chmod +x` and run. Built for arm64 too (`aarch64`). |
| **Linux, no FUSE** | `Uplixa-<version>-linux-x64-portable.tar.gz` — unpack and run `Uplixa/bin/Uplixa`. |
| **Debian, Ubuntu, Mint** | `Uplixa-<version>-linux-amd64.deb` (`arm64` too) — `sudo apt install ./<file>.deb` |
| **Fedora, RHEL, openSUSE** | `Uplixa-<version>-linux-x86_64.rpm` (`aarch64` too) — `sudo dnf install ./<file>.rpm` |

Desktop has nine hosts and your own server. Wormhole and Google Drive stay phone-only: Wormhole's
flow needs the encrypted chunk upload the phone carries, and Drive is written through Android's own
file picker.

Every release is signed with the same key, so a new version **installs over the old one** — no
uninstalling, no lost queue or settings. The one exception is the first build after a change of
signing key: that one needs a single uninstall, and every update after it installs in place.

## Build

JDK 17+, the Android SDK, then:

```sh
./gradlew :app:assembleRelease
```

The release build is signed from `keystore.properties` and `release.keystore`, both in the
repository so that a build from any machine installs over the last one. That is a deliberate
trade-off, and worth saying plainly: anyone holding those files can sign an APK that Android will
accept as Uplixa. If you fork this, generate your own key and keep it to yourself.

The workflow in `.github/workflows/build-apk.yml` builds both the debug and the signed release APK
on every push; `.github/workflows/release-apk.yml` publishes them when a `v*` tag is pushed.

## Credits

**Uplixa** — by **BonkerUnkil (Bonki)**, age 20. Prompt engineering, Android debugging, UI/UX design.
Owned by **MockUpToAlive**. Telegram: [@WorkFluentlySupport](https://t.me/WorkFluentlySupport).

**Pebble** — the design language, by **Convx Project**
([SwitchToWork/Auris](https://github.com/SwitchToWork/Auris)) and carried into this app from
**PebbleTube**. The palette roles, the type scale, the three radii, the component vocabulary and the
1,115-glyph icon set are theirs.

**Uplixa 3.6.1** — the Java app this rewrites. Every host endpoint, the segmented downloader,
Wormhole's encryption and the original panel come from it.

**OneGit Sans** — the typeface, bundled with PebbleTube.

**Material Symbols** — the icon set, by **Google LLC**
([material-design-icons](https://github.com/google/material-design-icons)).

All of it is free software; this is too. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
