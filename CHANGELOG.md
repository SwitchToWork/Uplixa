# Uplixa — changelog

Everything that has shipped in Uplixa. The app reads the same notes from
`app/src/main/assets/changelog/`, under Settings → App → Changelog and About → Changelog.

## 1.1.0 — 2026-12-23

Signed once, so updates install in place.

### Signing

- Every release is signed with the same key from `release.keystore`, the way PebbleTube signs its
  builds: a new APK installs over the installed one, with no uninstall and no lost settings.
- `keystore.properties` is in the repository with the key, because the build has no secrets manager
  and a debug-signed release cannot update anything. The trade-off is stated in the README.

### The app

- The panel's host row reorders on release, against the order on screen, instead of mutating the
  list mid-gesture and snapping back.
- What's New reads the changelog file that shipped with the build; `BuiltInNotes` is gone, so it and
  the Changelog page read the same real files.
- The Got it button sits at the foot of the page, and no longer announces that the notes were read.
- A tab change is a fade-through: out in 120ms, in over 280ms from 97% scale.

## 1.0.9 — 2026-12-23

Labels that fit.

- The Links card's four actions share the width, so Forget reads as a word instead of a squeezed
  glyph at the end of the row.
- An upload's finished row gets the same treatment.
- Pills centre their label when given a width, and their icons are 18dp.

## 1.0.8 — 2026-12-23

Two buttons, one line.

- The setup pages put Back and Continue on one row, Back as a narrow pill.
- The navigation bar loses its shadow: a flat slab with a hairline.

## 1.0.7 — 2026-12-23

The bar stays, and setup tells the truth.

- The navigation bar no longer hides while you scroll.
- Setup's Developer step reads the real Telegram channel and the real repository — picture, name,
  member count, stars and forks.
- The centre of the stage on that step is the developer's portrait.

## 1.0.6 — 2026-12-23

The panel's window.

- The share panel is see-through again: its window was being painted with the palette's background,
  so the app underneath was hidden.

## 1.0.5 — 2026-12-23

The changelog.

- One file per release under `assets/changelog/`, parsed by `core/Changelog.kt` and sorted by version
  numbers, with a searchable page at Settings → App → Changelog.

## 1.0.4 — 2026-12-23

Setup, finished.

- The setup pages clear the status bar.
- A Developer page: portrait, name, role, channel and GitHub.
- Two large cookies turn slowly behind the page; the hero's cookie fills out as the steps go by.

## 1.0.3 — 2026-12-22

The bar.

- The navigation bar is a solid slab; the glass gradient is gone.
- Every component over the tabs registers as an overlay, so the bar steps aside for all of them.

## 1.0.2 — 2026-12-22

The panel's hosts.

- The chosen host is the one the app will use, not the host of the first job.
- Picking a host re-sends a finished upload, because its link belongs to the host that produced it.
- Long-press a host chip and drag it past its neighbour.
- The toast's success tone is the room's own accent.
- The six launcher icons are drawn as they appear on the home screen.

## 1.0.1 — 2026-12-22

First run, and pictures that stay.

- Setup pages, built like Pebble's.
- Telegram pictures and Files thumbnails live in an LRU of decoded bitmaps.

## 1.0.0 — 2026-12-22

Uplixa.

- The app is Uplixa, not Uplixa M3e, everywhere it is named.
- The design language is credited as Pebble; the Notices still name PebbleTube as its source.
- The public version restarts at 1.0.0; the internal version code keeps climbing.

### Before that

A native Kotlin rewrite of Uplixa 3.6.1: twelve upload hosts, segmented downloads with resume and a
speed cap, Wormhole's RFC 8188 encryption, Drive through Android's picker, the share panel, What's
New and Update.
