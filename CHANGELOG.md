# Uplixa — changelog

Everything that has shipped in Uplixa. The app reads the same notes from
`app/src/main/assets/changelog/`, under Settings → App → Changelog, and shows this build's notes once
in What's New.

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
- GoFile links resolve again: the website token is generated the way the browser generates it, so the
  app is not answered with a rate limit for guessing.
- GoFile, Pixeldrain and tmpfiles links are resolved to the file itself; anything else is fetched
  directly.
- A queue that keeps going when the app is closed, with pause and cancel from the notification.

### Build servers, over SSH

- A Build server page: paste the line a host hands out — `ssh user@host -p5156` — and connect. The
  user name is not asked for; the app works out the login itself and keeps the account that answers.
- It lists the zips under `out/target/product`, pulls one, and sends it to the host chosen in Upload,
  so a finished ROM build reaches a link without a terminal.
- **Send every finished build**: while the page is open it looks again every twenty seconds, and a
  zip whose size has stopped changing is pulled and uploaded on its own.

### Encryption and Drive

- Wormhole: RFC 8188 AES-128-GCM, encrypted on the device, with the key in the link's fragment so it
  never reaches the server.
- Google Drive through Android's own file picker: no sign-in, no token, no client id — the Drive app
  performs the write with the permission you grant.

### Look

- Light, dark and a black room for OLED screens, eighteen palettes, and a **Dynamic** palette that
  wears the colour Android derives from your wallpaper.
- A navigation bar with one highlight that travels between tabs, stretching on the way.
- Six launcher icons, and every surface fading from one room to the next.

### The app

- One-handed pages: Upload, Download and Files keep their one action above the bar, and the
  navigation steps aside for any panel or page opened over it.
- Setup pages on first run, with a Developer page that reads the developer's two Telegram rooms — the
  channel and the support group — and the real repository, star count included.
- Changelog in the app, one file per release, and What's New reading the file that shipped with the
  build.
- A host's failure is one sentence, not the JSON it replied with.
- Signed with one key, so a new build installs over the installed app.
