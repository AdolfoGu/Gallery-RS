# Gallery RS — Visual direction: LUMEN

Working design-system name, not a rename. Photos are the focus; the UI is quiet, native and accessible. Original design; no copied QuickPic assets.

## Official launcher icon — LUMEN Horizon
Approved by Adolfo: three overlapping photo cards, white frame, blue mountains and white sun on near-black. The Android resources are a vector adaptation of the selected concept, not the original raster. Adaptive foreground/background (108dp layers, centered artwork), monochrome layer for API 33+ themed launchers, and fallback icon. No external runtime assets. Verify launcher masks and themed icon on device.

## Design tokens
| Token | Light | Dark | AMOLED |
|---|---|---|---|
| Background | #F8F9FC | #111318 | #000000 |
| Surface | #FFFFFF | #1B1F27 | #101114 |
| Text | #171B23 | #EEF1F8 | #F2F4F8 |
| Secondary text | #515A69 | #B9C2D0 | #B9C2D0 |
| Accent | #345DA8 | #A9C7FF | #A9C7FF |
| Outline | #DCE1E9 | #353B46 | #30343D |
Use system typography (Roboto), 8dp spacing base, 48dp min tap target, 12-16dp surface radius, 2-4dp photo gutters. Verify contrast on real screens; support system font scaling and TalkBack. Accent is not used on photos. No decorative cards in the timeline.

## Navigation
Photos (default): top app bar, search and sorting, date groups, three-column adaptive grid with pinch/grid-density option later. Videos have duration overlay. Albums: two-column covers, title and count, pinned albums first. Favorites: same grid, empty state. Settings via top-right overflow; theme, grid density, sorting, permissions, cache, about and privacy. Viewer: full-screen black, tap to hide chrome, share/favorite/details/delete only after corresponding features pass. Use native back and preserve scroll.
## RC5 — early LUMEN rollout
Portrait: compact app bar, optional search row, status line, photo-first square grid and bottom navigation. Landscape: two-item side rail, adaptive columns and compact app bar. Albums use real newest-media covers calculated by Rust; open album and return via back. Themes System/Light/Dark/AMOLED persisted. Settings actions are functional via overflow. Favorites, timeline date sections, video duration and full localization are deferred; no placeholder buttons.

## Delivery
RC1 existing native widgets are a functional prototype, not final artwork. Establish navigation and tokens incrementally; polish in v0.5 after data and file safety. Localized Spanish/English; no marketing text in media views. Dark/AMOLED modes must set system bar contrast. No external assets required. UI native Android bridge; Rust owns domain rules and indexing rather than duplicating them in UI.
