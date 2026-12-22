# Uplixa

Upload to twelve free hosts, download straight from a link, and share from any app —
as a native Kotlin app, drawn in Pebble's design language.

**Package:** `com.uplixam3e` · **Version:** 1.8.0 · **Licence:** GPL-3.0

This is a full rewrite of [Uplixa](https://github.com/SwitchToWork/Uplixa) 3.6.1, which was a Java
app with a WebView for its interface. Every screen here is Compose, and every transfer engine is
Kotlin. Nothing is loaded from `assets/www` any more: there is no WebView, no JavaScript bridge and
no HTML.

## What it does

**Upload** — twelve hosts, grouped by size, from GoFile's "no fixed limit" to file.io's 2 GB.
Anonymous where the host allows it; Pixeldrain and send.cm take an API key, GoFile takes an optional
account token. A host that refuses a file type (FileDitch and an `.apk`, say) is retried on GoFile
rather than failed. The link is copied to the clipboard the moment it lands, and kept on the Links
page afterwards.

**Download** — paste a link, or open one from another app. GoFile, Pixeldrain and tmpfiles.org links
are resolved to the file behind them; anything else is fetched as it is. Up to sixteen connections
per file, five files at a time, pause and resume that keeps the bytes already fetched, a speed cap
shared across every part, Wi-Fi-only as a hard stop with a reason on the row, and SHA-256 of the
finished file. A host that answers `403` or `429` to parallel parts is remembered for the rest of
the run and falls back to one connection.

**Encrypted and personal hosts** — Wormhole, which encrypts on the device (RFC 8188) and puts the
key in the link's fragment so it never reaches the server, and Google Drive, written through
Android's own file picker: the Drive app does the write with the permission the user grants in one
dialog, so Uplixa holds no token and never calls Google's API. No OAuth client, no sign-in, and
nothing that can put an account at risk.

**Files** — the phone's own photos, videos and audio through MediaStore, one tap to upload.

**The share panel** — sharing a file from any app, or opening one of the hosts' links, opens a
sheet at the foot of the screen over whatever you were doing; the full app never comes up. It shows
each file's own progress, the link with Copy and Share the moment it lands, and Pause/Resume on a
download. "Open Uplixa" expands into the app. The window is transparent and undimmed, the sheet
drags down to dismiss, and the transfer keeps running when it does.

**Notifications** — one ongoing row while transfers run, one finished row per file with the link or
the saved file as its action.

## The look

Pebble's design language, carried over rather than imitated:

- **Palette roles, not colours.** A screen asks for a *card*, a *panel*, *ink*, *muted ink* and a
  *hairline*; the palette decides what those are. Eighteen palettes, each with a light, a dark and a
  true-black room, and an accent that tints the page a little rather than only the buttons.
- **Three radii and nothing else:** a card (28), an inset panel (22), a pill (fully round).
- **One type scale,** set in OneGit Sans, bundled: heavy headings with negative tracking, semibold
  captions, numbers as the largest thing on a page.
- **One floating glass bar** with five tabs, a wash under the tab in force, and content that scrolls
  under it.
- **One voice for popups:** a drag-to-dismiss sheet, a pill-button dialog, and a small bar for
  "Link copied". No Material snackbars, no stock bottom sheets.

Motion is the same three specs Pebble uses: a critically damped spring for a page, a 300 ms
fade-through for a tab, a 200 ms tween for a control changing state.

## Build

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

Needs JDK 17 and the Android SDK (compileSdk 37). CI builds a debug APK on every push — see
`.github/workflows/build-apk.yml`.

## Layout

```
app/src/main/java/com/uplixam3e/
  MainActivity.kt          the one activity, and the door files come in through
  UplixaApp.kt             process wiring: settings, engines, the service rule
  core/                    Prefs, Logs, LinkStore, Fmt (sizes, speeds, kinds)
  net/                     Providers, Http, Uploader, Downloader, Downloads,
                           Wormhole (+ crypto), Drive (+ loopback auth), Notifier
  engine/UploadEngine.kt   the upload queue
  service/TransferService  foreground service that keeps a transfer alive
  media/MediaLibrary.kt    MediaStore reads for the Files page
  ui/theme/                palettes, type scale, shapes, motion, the theme itself
  ui/pebble/               the components, the icons, the nav bar, sheet and dialog
  ui/screens/              Upload, Files, Links, Download, Settings
```

## Notes and limits

- The transfer engines are a straight port, so the hosts, their endpoints and their quirks are the
  same as 3.6.1. GoFile now restricts resolving other people's links (its listing API is
  Premium-only), which the app reports as it happens rather than hiding.
- Google Drive goes through the system picker (SAF) rather than OAuth: no client id, no token, no
  Play Services dependency, and no policy exposure for the account. The trade-off is that the app
  cannot list or manage Drive files — the Drive app owns that — and the file lands wherever the user
  points the picker.
- The activity log is kept in memory for the session, not written to disk.
