# Uplixa — changelog

Everything that has shipped. The app carries the same notes in `app/src/main/assets/changelog/`,
one file per release, under **Settings → App → Changelog** (and **About → Changelog**).

## 1.1.1 — 2026-12-23

Real notes, and a calmer change of tab.

- What's New reads the changelog file that shipped with the build; no notes are compiled into the app.
- The Got it button sits at the foot of the page, and no longer toasts that the notes were read.
- A tab change is a fade-through, not a cross-fade.

## 1.1.0 — 2026-12-23

Rounded at both ends, and a reorder that sticks.

- Every header and every footer is a rounded card.
- The panel's host row reorders on release, against the order on screen, instead of mutating the
  list mid-gesture and snapping back.

## 1.0.9 — 2026-12-23

Labels that fit.

- The Links card's four actions share the width, so Forget reads as a word instead of a squeezed glyph.
- An upload's finished row gets the same treatment.
- Pills centre their label when given a width, and their icons are 18dp.

## 1.0.8 — 2026-12-23

Two buttons, one line.

- The setup pages put Back and Continue on one row, Back as a narrow pill.
- The navigation bar loses its shadow: a flat slab with a hairline.

## 1.0.7 — 2026-12-23

The bar stays, and setup tells the truth.

- The navigation bar no longer hides while you scroll; it is always there, and only a panel or a page
  over it takes it away.
- Setup's Developer step reads the real Telegram channel and the real repository — picture, name,
  member count, stars and forks.
- The centre of the stage on that step is the developer's portrait.

## 1.0.6 — 2026-12-23

The panel's window.

- The share panel is see-through again: its window was being painted with the palette's background,
  so the app underneath was hidden and the sheet floated on a solid rectangle.
- The theme paints a window background only where a window should have one; the panel asks for none.

## 1.0.5 — 2026-12-23

The changelog.

- One file per release under `assets/changelog/`, parsed by `core/Changelog.kt` and sorted by version
  numbers, with a searchable page at Settings → App → Changelog and About → Changelog.

## 1.0.4 — 2026-12-23

Setup, finished.

### Setup

- The setup pages clear the status bar: the progress rail and the hero's satellites start below the
  clock, and the button sits above the navigation bar.
- A Developer page, as Pebble's setup has: the portrait, the name, the role, the two doors — channel
  and GitHub — and who owns it.
- Two large cookies turn slowly behind the setup page, drawn in the palette's soft colour.
- The hero's cookie fills out as the pages go by: a circle at the first step, the full nine lobes at
  the last.

## 1.0.3 — 2026-12-22

The bar.

- The navigation bar is a solid slab: card colour, a hairline, a soft shadow. The glass gradient and
  its translucency are gone.
- Every component over the tabs registers as an overlay, so the bar steps aside for Settings
  sections, About, Developer, What's New, Update and Setup.

## 1.0.2 — 2026-12-22

The panel's hosts.

- The chosen host is the one the app will use, not the host of the first job.
- Picking a host re-sends a finished upload, because its link belongs to the host that produced it.
- Long-press a host chip and drag it past its neighbour to rearrange the row; the order is stored.
- The toast's success tone is the room's own accent, not a fixed green.
- The six launcher icons are drawn as they appear on the home screen.

## 1.0.1 — 2026-12-22

First run, and pictures that stay.

- Setup pages, built like Pebble's: weighted progress, a hero with satellites, the real controls for
  each step, one large button at the foot.
- Telegram pictures and Files thumbnails live in an LRU of decoded bitmaps, so a row that scrolls
  back into view draws on its first frame.

## 1.0.0 — 2026-12-22

Uplixa.

- The app is Uplixa, not Uplixa M3e, everywhere it is named.
- The design language is credited as Pebble; the Notices still name PebbleTube as its source.
- The public version restarts at 1.0.0; the internal version code keeps climbing so builds install
  over each other.

### Before that

A native Kotlin rewrite of Uplixa 3.6.1: twelve upload hosts, segmented downloads with resume and a
speed cap, Wormhole's RFC 8188 encryption, Drive through Android's picker, the share panel, What's
New and Update.
