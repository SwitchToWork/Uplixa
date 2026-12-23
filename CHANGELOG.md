# Uplixa — changelog

Everything that has shipped in Uplixa. The app reads the same notes from
`app/src/main/assets/changelog/`, under Settings → App → Changelog and About → Changelog.

## 1.1.0 — 2026-12-23

The wallpaper's own colours.

- A **Dynamic** palette on Android 12+: the page, cards, panels and accent come from Android's own
  colour engine, derived from the wallpaper.
- Accent overrides are ignored while Dynamic is on — the wallpaper's accent is the point of it.
- Below Android 12 the option is not offered; a stored choice falls back to Sage.

## 1.0.0 — 2026-12-23

The first release.

### Uploading

- Twelve free hosts: GoFile, Buzzheavier, FileDitch, send.cm, Pixeldrain, temp.sh, filebin,
  VikingFile, Wormhole, file.io, tmpfiles and your own server.
- A share panel over whatever app you shared from: cookie-shaped tiles that spring in, cards whose
  shape and colour answer their state, and large buttons.
- Every host in the panel, one tap each, in a row you can reorder by dragging and flip to either end.
- A finished upload is re-sent when you change its host, because its link belongs to the host that
  produced it.

### Downloading

- Segmented downloads with per-part resume, a shared speed cap, Wi-Fi only and SHA-256.
- GoFile, Pixeldrain and tmpfiles links are resolved to the file itself; anything else is fetched
  directly.
- A queue that keeps going when the app is closed, with pause and cancel from the notification.

### Encryption and Drive

- Wormhole: RFC 8188 AES-128-GCM, encrypted on the device, with the key in the link's fragment so it
  never reaches the server.
- Google Drive through Android's own file picker: no sign-in, no token, no client id — the Drive app
  performs the write with the permission you grant.

### The app

- Light, dark and true black, eighteen palettes, six launcher icons, and every surface fading from
  one room to the next.
- One-handed pages: Upload, Download and Files keep their one action above the bar, and the
  navigation steps aside for any panel or page opened over it.
- Setup pages on first run, with a Developer page that reads the real Telegram channel and the real
  repository.
- Changelog in the app, one file per release, and What's New reading the file that shipped with the
  build.
- Signed with one key, so a new build installs over the installed app.
