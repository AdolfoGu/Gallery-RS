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

## 0.2 RC1 — LUMEN Timeline
Inspired by the user's Xperia Album reference, not copied resources. Photos uses a virtualized monthly timeline with varied tile sizes, featured photo at top in eligible portrait state, and pinch-adjustable density (five steps, persisted; menu alternative). Landscape omits the hero and adds columns. Date ordering uses capture timestamp when available; name sorting is ungrouped. Albums retain RC5 layout. RC1.1 Fluid Motion uses focal live scaling, 220 ms eased reflow of matched visible tiles, fade-in for new tiles and 180 ms settle. No screenshot capture. Respect disabled animations. User accepted RC1.1 (8/8). RC1.2 viewer uses immersive black background, overlaid back and info controls, tap to hide/show chrome, scrollable local metadata panel, bounded decode and read-only access. RC1.2 accepted 11/11. RC2 introduces focal pinch 1–5x, double-tap animated zoom 2.5x, bounded pan, previous/next photos at fit scale, 180 ms incoming image transition, accessible navigation buttons and counter; restore same authorized photo URI after recreation, reset zoom to fit. No timeline gesture changes. RC2 user accepted 13/13. RC2.1 uses a 260 ms eased full-width slide of outgoing/incoming decoded photos, retains current photo until next decode, and exposes a compact media type selector next to the count; no extra permanent toolbar row. Animations honor system settings. RC2.1 accepted 8/8. RC3 video player matches black immersive photo viewer, filename header, bottom timebar and 10-second skip/play/pause/mute controls, tap to toggle, no background service, preserve aspect and restore authorized video paused on rotation. RC3 accepted 13/13. RC4 integrates native looping GIF/WebP into the same photo viewer, conditional pause/play control, read-only animation label, zoom and slide; stop outgoing animation and release on dismissal, static fallback on decode failure. RC4 accepted 13/13 on the user's device. All seven v0.2 stages functionally accepted (RC1 animation corrected in RC1.1); final build and upgrade check pending. Preserve this baseline for v0.3 file management.

## 0.3 RC1 — LUMEN Selection & Share
Contextual top bar replaces normal toolbar during selection, with cancel, count, select all and share. Accent check and outline on selected tiles, neutral selection circles on other visible items. Recycled tiles rebound by URI. Use native Android chooser and temporary read-only content grants; no copies or edits. Select all current result; cap sharing at 100 items with explicit message. Clear on section/catalog change or background. Direct photo share in viewer. Video sharing from gallery. RC1.1 keeps only already rendered frames behind a translucent share chooser (no active loading), clears when stopped and revalidates on resume; restores an authorized photo from viewer share. Add-only one-finger sweep in selection mode, edge auto-scroll and standard three-node share glyph. No destructive operations. RC1.1 accepted 12/12.

## 0.3 RC2 — File Operations
Contextual overflow exposes rename for a single item and copy to named album for a selection. Preserve extension; confirmation and Android write consent before renaming. Copy uses a new pending MediaStore row, unique suffix and byte-count/SHA-256 verification before publishing; progress/cancellation and explicit partial result. Mixed media is split between Pictures and Movies. RC2 accepted 15/15. RC2.1 adds voluntary advanced media management settings and removes the redundant second app confirmation; system still controls write grants. Move is deferred to RC2.2. Test only disposable files initially.

## Delivery
LUMEN baseline accepted in RC5 (12/12 user checks). Future media features follow this design system; v0.5 remains the complete polish and accessibility milestone. Localized Spanish/English; no marketing text in media views. Dark/AMOLED modes must set system bar contrast. No external assets required. UI native Android bridge; Rust owns domain rules and indexing rather than duplicating them in UI.

## 0.3 RC2.2 — Album destinations and viewer file actions
Photo/video toolbar overflow shares rename/copy/move actions with selection. Destination dialog lists compatible existing MediaStore albums with full relative path, or create new. Mixed media new album under Pictures. Move uses same-volume MediaStore path update and batch system consent on API 30+, with cancellation and partial completion. No manual source deletion.

## 0.3 RC2.3 — LUMEN Vault
Private activity with secure window, separate lock screen, PIN plus optional system authentication and authenticated encrypted storage. First delivery copies only; no plaintext persistent previews, no source removal, no export until next stage. Dedicated list and preview, max 24 MiB/file. Device-bound keys and no backups.

## 0.3 RC2.4 — Private album & recovery
New media is app-private but not additionally encrypted, per user request. Authentication and secure window retained. Legacy encrypted entries stay readable. Stream 128 KiB transfers, long byte counts, SHA-256 verification, file-based video playback, recovery copy to compatible existing/new primary-storage album. Actual hiding by removing originals deferred to RC2.5 after acceptance. No public file provider or backup.

## RC2.5 — Private Experience
LUMEN-themed private mosaic with search and type filter, local thumbnail memory cache, density control. Reuse ZoomPhotoView and LumenVideoDialog with private-only local datasource and FLAG_SECURE. Verified source move via system delete request and verified public recovery before retiring private source. Session lock clears UI and previews. Legacy encrypted records supported.

## 0.3 RC2.5.1 — Vault UX Polish
Single delivery: centered scrollable access card with PIN feedback and alternative authentication, theme-aware header/lock/search/filter chips, square thumbnails with sparse labels and badges, separate persistent density, visible empty/error/loading states, photo immersion and private video controls with accent play. Retain authentication and data operations. Monthly timeline, drag multi-select and legacy video thumbnails remain separate work.

## RC2.5.2 — Vault UI Match
Use public gallery 52 dp chrome and compact summary, on-demand search, filter/order/density options, native theme, and shared LumenMosaic rules for square/hero/varied rows. Private date grouping uses incorporation timestamps, private density remains independent. Keep secure activity and lock lifecycle.

## RC3 — Selection & Delete
Shared add-only drag engine, separate private selection IDs cleared on lock; public reversible trash by OS and private irreversible deletion explicitly confirmed; atomic metadata rename and per-file verified recovery batch. No new permission.

## RC3.4 — Recycle Bin
Dedicated non-exported public TrashActivity, shared LumenSelectionDrag, compact LUMEN toolbar, expiry labels and accessible media previews where supported. Never show private records. Restore and permanent delete use Android consent, with explicit destructive confirmation and visible-snapshot validation.

## 0.4 RC1 Smart Index
MediaStore remains the only authorization source. Fresh per-volume URI/generation census, Rust plan of missing metadata, platform SQLite storage, bounded reads and transactional upsert/removal. Existing Rust catalog query and full-result LUMEN UI retained. Full-access Android 11+ only; full scan on partial/API29/error. Persistent metadata is app-private, no backup, no vault access, no network. No instant display of cached-only records.

## 0.4 RC2 Favorites & Startup
Public navigation Photos/Albums/Favorites; favorites via existing viewer and selection menus, album pin via long press. Bookmarks are local preferences, independent of the disposable authorized metadata index; no private media inclusion. Platform startup branding and in-app progress/empty/error, no mandatory splash duration.


## 0.5 RC1 — LUMEN Visual System
LumenPalette is the shared Java source of color and geometry tokens (including documented AMOLED foreground); LumenUi centralizes native headings, search, shapes, bounded ripples, icon buttons and selected navigation. Apply across MainActivity, VaultActivity, TrashActivity and LumenVideoDialog, preserving distinct security state and black immersive backgrounds. Favorites empty view uses an accent heart mark, title and guidance only when no unfiltered visible favorites; filtered empty results remain distinct. Both video players use the same accent primary playback button. Existing mosaic geometry and business logic unchanged. JVM checks theme resolution and 4.5:1 contrast of representative foreground, secondary, selected and primary action pairs. Full device accessibility, tablet customization and localization belong to later RCs.


## 0.5 RC2 — Customization
Appearance remains a native dialog (not central settings): theme, initial section, navigation auto/bottom, public density and eligible featured photo. Automatic navigation uses the rail in landscape or width >=600dp; bottom override never changes mosaic column policy. The public and private mosaics share the wide-window rule; private density remains independent. No hero in wide windows; public opt-out does not change private preferences. Restored Activity state has precedence over the initial-section preference. No security or media behavior changes.


## 0.5 RC3 — Accessibility
Language is a local appearance preference, resolved as es/en/device using Activity context overrides. Bilingual Android resources cover core fixed labels; technical identifiers and user metadata remain untouched. Semantic headings, labeled spinners, focusable icons and flexible navigation heights form the initial accessibility pass. Remaining translations and actual assistive technology/large-font checks required before final.


## 0.5 RC3.1 — Viewer Favorites
48dp heart action, white outline and filled media accent state. Photo bottom bar preserves crowded top toolbar; public video header before overflow. Menu and direct toggle share action. Local favorite identity only, refresh on viewer close rather than rescanning the library, no private viewer control. ES/EN action descriptions distinguish add/remove.


## 0.6 RC1 — Photo Transform
Public photo viewer bottom pencil opens a separate secure, dark preview-only editor with labeled left/right, horizontal/vertical flip, reset and close controls. Existing bounded bitmap is reused; exact signed orthogonal axes and centered fit matrix compose edits without altering source. No save or private media support in RC1; discard preview at dismissal or invalidation. No animation flattening.


## 0.6 RC2 — Photo Crop
Canvas preview uses bounded bitmap and orthogonal matrix, normalized crop region in oriented image, thirds overlay, four corner handles and interior drag. Fixed ratio selection fits inside the current frame; rotate maps the region and switches reciprocal presets, flips preserve corresponding mirrored region. Preview toggles cropped framing only, no output. Landscape control rail and scrollable controls; source still unchanged. Custom crop gestures need further accessibility validation.


## 0.6 RC3 — EXIF Manager
Information icon in editor header opens read-only metadata dialog, asynchronous platform EXIF reader with authorized normal stream. Do not display GPS coordinates or request original location access. Missing/redacted fields explicitly unavailable. Copy policy per editing session, default strip source tags, opt-in safe camera/date allowlist; never preserve original orientation, raw metadata blocks or GPS. Actual saving and verification deferred to RC4.


## 0.6 RC3.1 — Metadata Recovery
Information icon in public photo/video viewer opens secure-lifecycle read-only inspector. Source sections: current MediaStore row, WhatsApp filename/folder evidence, image header and EXIF or video container and track formats. Date-only filename evidence never becomes exact capture/message timestamp. Missing data omitted or flagged; GPS presence only. No filesystem traversal, chats, raw location, writes, or automatic timeline changes. Existing editor's RC3 copy policy remains independent.


## 0.6 RC4 — Save Edited Copy
Explicit export in editor with format confirmation. JPEG 95 or PNG lossless, new MediaStore pending row, full source-resolution decode within conservative memory guard, normalized crop converted to integer pixel bounds and exact orthogonal transform, no overwrite. JPEG allowlist re-encoded only, PNG strips source metadata. Verify dimensions/MIME/selected JPEG tag presence and source identity before publish; no automatic date correction.


## 0.6 RC4.1 — Editor polish
Dark LUMEN media workspace with black canvas, compact title and original-safe subtitle, separate three-tool navigation, scrolled tool panel, fixed prominent save action and condensed export confirmation. Reuse LumenUi shapes/ripples and palette, native accessible controls with labels and 48dp minimum, no external libraries. No change to image processing.


## 0.6 RC4.2 — Photo Color
Five tool tabs via horizontal scroll. Filter strip with source thumbnails and strength, manual adjustment list with value labels and compare. Crop overlay only in crop tool; other tools show cropped result. One immutable matrix snapshot passed to export; filter applied to pixels only, never overlay. No extra full-size bitmap. Global color math is approximate sRGB, not selective tonal or spatial processing.


## 0.6 RC4.3 — Advanced Photo Studio
Seven horizontally scrollable tool tabs. Advanced sliders and curves/histogram section. Global color matrix, geometry, nonlinear tone/LUT then spatial luminance effects and crop-relative vignette. Fixed five curve knots per channel, adjustable y, piecewise linear, master then individual. Bounded software preview with debounce and generation/cancellation; histogram computed from edited sampled crop, 256 bins/channel. Export shares same algorithms, row ring bounds allocations; no additional full-resolution effect bitmap. Spatial approximation varies with scale; no raw/HDR or AI. Preserve privacy and pending publication checks.


## v0.6.0 — internal development closure
Consolidate existing editor and inspector (RC1–RC4.3); no visual or algorithmic change in closure. Advanced SDR/sRGB with bounded sample and approximate spatial effects, separate read-only metadata evidence, explicit non-destructive export. Date repair deferred. Next Gallery Cleaner: evidence-driven duplicate grouping and large-file review with explicit user consent before deletion; never auto-delete or traverse private vault. Validation remains documented in VALIDATION.md.


## v0.7.0 RC1 — Gallery Cleaner
Native full-screen LUMEN dialog via main menu, scan only on explicit action; tabs for grouped readable-byte duplicates and large files, virtualized list with bounded thumbnail worker, count/byte summary and persistent manual cleanup. Authorized full catalog snapshot, size grouping, streaming SHA-256, identity checks, memory-only results; discard on permission/lifecycle/observer changes. Keep-one guard across tabs and selection cap; explicit review, reverify chosen and retained siblings, then existing MediaStore consent result path. No background deletion or direct file mutations. Android 10 analysis only.


## v0.7.0 RC1.1
Explicit bulk selection in duplicates tab only. Deterministic group order; preserve favorites (all), otherwise oldest date_added, not asserted original. At most 100 per consent, visible eligible and remaining counts. Confirm replacement of existing selection. Manual review and revalidation unchanged. No automatic queue; fresh scan between batches.


## v0.7.0 — internal development closure
Consolidate the unified cleaner and explicit bulk selection. No change to scan, selection, or deletion algorithms in closure. Full authorized public catalog; SHA-256 of readable bytes; keep-one rule for detected groups; bulk preserves favorites; no automatic deletion or persistent queue. Next Local Experience: central settings, local storage and cache management, portable preferences. Validation remains documented in VALIDATION.md.


## v0.8.0 RC1 — Local Experience
Non-exported native settings activity, themed scrollable sections and explicit save. Existing lumen_ui preferences retained, gallery recreation when appearance changes. Public storage census uses current permission scope and fresh MediaStore reads, cancellable on background/observer; totals known sizes only and separate internal StatFs. Cache clears only regenerable SmartIndex DB/sidecars and warm public thumbnails, no generic directory traversal. Versioned JSON via Android document picker with local-only hint, allowlist seven visual preferences, size/type validation, confirmation before save. Trash setting is managed separately and not portable; permissions, favorites and vault data are excluded.


## v0.8.0 — internal development closure
Consolidate Local Experience without changing implementation in closure. Preserve existing local preference keys, explicit save and import confirmation, authorized statistics, narrowly scoped public cache cleanup. Next v0.9.0 audit and measurement before distribution. Detailed acceptance and limitations recorded in VALIDATION.md.


## v0.9.0 RC3
Explicit app backup exclusions for old and new Android rules; no implicit migration of private records. Secure windows for media details and review; strict streaming JSON import limited to existing portable preference schema. Vault authentication state uses durable checked writes. AndroidX EXIF reader/writer pinned to 1.4.2; existing allowlist and source-preserving export remain. Current `.private` files are app-private, not individually encrypted; legacy `.vlt` encrypted. See SECURITY.md for limits and testing requirements.


## v0.9.0 internal closure and pre-1.0 UX/UI review
Performance/privacy/dependency work consolidated; preserve native Java Android interface, Rust engine, MediaStore permission boundaries, offline behavior, original-preserving photo editing, explicit cleanup consent, private vault format and authentication. MagicPath review is initially design/audit and prototype only: no changes to main or production code until owner approves. Validate both languages, themes, large text, adaptive navigation, edge-to-edge and small phones in Android. See VALIDATION.md for distribution gates.
