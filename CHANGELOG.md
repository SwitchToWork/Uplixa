# Uplixa — changelog

Everything that has shipped in Uplixa. The app reads the same notes from
`app/src/main/assets/changelog/`, under Settings → App → Changelog and About → Changelog.

## 1.0.7 — 2026-12-23

Only an address and a password.

- The user name is gone from the Build server page; the app works out the login itself and keeps
  whichever account answers.

## 1.0.6 — 2026-12-23

Address and password are enough.

- The user name is optional on the Build server page: with it empty the app tries `root`, `ubuntu`,
  `user`, `admin` and `debian`, and keeps the account that answers.

## 1.0.5 — 2026-12-23

Paste the server line.

- The Build server page reads `ssh user@host -p5156` and fills the address, port and user — and the
  same for an `ssh://` URL, a bare `host:port`, or a block with `Username:` and `Password:` lines.

## 1.0.4 — 2026-12-23

Build servers, over SSH.

- A **Build server** page under Settings: host, port, user, password, and the folder the build writes
  into. It connects over SFTP and lists the zips it finds under `out/target/product`.
- **Pull & upload** sends a build to the host chosen in Upload; **Send every finished build** watches
  the folder and uploads a zip whose size has stopped changing.
- The password lives in the app's private storage on the phone; host keys are accepted on first use.

## 1.0.3 — 2026-12-23

GoFile downloads work again.

- The website token is generated the way the browser generates it — `sha256(userAgent::language::
  accountToken::window::salt)` over a four-hour bucket — instead of the static value in `config.js`,
  which GoFile now treats as a decoy.
- One account, one token, one request, with a back-off on 429 and a retry one bucket back for clock
  skew. Guessing tokens in a row was what earned the rate limit in the first place.
- A failure reads as a sentence, and Retry really retries.

## 1.0.2 — 2026-12-23

The highlight stays inside the bar.

- The travelling highlight was drawn at the row's full height and read as bigger than the
  navigation. It is inset by 6dp and rounds to its own height.

## 1.0.1 — 2026-12-23

A bar that moves.

- The navigation has one highlight that travels between slots, stretching on the way — the
  leading edge on the fast spatial spring, the trailing edge on the default one.
- A tab's glyph still springs larger when it is in front, and its label settles with it.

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

### Look

- Light, dark and a black room for OLED screens, eighteen palettes, and a **Dynamic** palette that
  wears the colour Android derives from your wallpaper.
- Six launcher icons, and every surface fading from one room to the next.

### The app

- One-handed pages: Upload, Download and Files keep their one action above the bar, and the
  navigation steps aside for any panel or page opened over it.
- Setup pages on first run, with a Developer page that reads the real Telegram channel and the real
  repository.
- Changelog in the app, one file per release, and What's New reading the file that shipped with the
  build.
- Signed with one key, so a new build installs over the installed app.
