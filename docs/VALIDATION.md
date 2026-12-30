# Validation record

## v0.1.0 RC1
- Source: b9a5d482a9a04af60623889dc271c263628ab8cc.
- Local Docker APK: successfully generated, reported by user.
- Rust: 9/9 passed, from user log.
- Phone acceptance: 12/12 passed, reported by user: install/start, permissions, photos/videos, thumbnails, albums, search, filters, sorting, image viewer, external video viewer, reopen, airplane mode.
- No issues reported for these checks. Device model, OS, ABI, partial/revoked permission behavior and large-library performance not independently recorded.

## v0.1.0 RC2
Cargo.lock published by user in commit 57cab82a1823fec70ac738b19492ea40c1e75f94. Other device scenarios remain pending. Verify:
1. Upgrade RC1 without uninstalling; open photos, albums and videos, search/sort/filter.
2. Full permissions, photo-only/video-only when available, selected media on Android 14+, deny and revoke through system settings, return to app; no previously unauthorized thumbnails.
3. Add a test photo outside app, return to Gallery RS; confirm catalog refresh. Delete a synthetic test photo externally and verify it disappears.
4. Same relative path on internal and removable volumes if SD available; distinct album counts and selection.
5. Empty library or empty search; distinguish from access denied. Rapid search/refresh, background/resume; no stale results or crash.
6. Cargo.lock committed; verify next build uses --locked.
7. Repeat offline and upgrade checks. Record untestable device-specific scenarios as pending, not passed.

## v0.1.0 RC2.1
- First launch on a fresh installation: system media permission dialog opens automatically, no button required.
- Allow full access: catalog appears. Android 14+: selected-only access shows only granted files.
- Deny: no repeated automatic dialog on reopening or rotation; manual Gestionar acceso remains available. If system blocks repeated requests, use Android Settings.
- Update an installed copy with existing access: no redundant prompt.
- User reported all 6 acceptance checks passed: fresh install auto-prompt, allow, deny, no automatic repeat, manual grant, prior features retained. Device-specific partial/SD scenarios remain unverified unless separately reported.

## v0.1.0 RC3 — Performance
RC3.1 user acceptance reported below. Timing measurements and large-library/SD-specific cases not independently verified.
- Upgrade RC2.1, verify permission flow and catalog.
- Scroll rapidly in both directions; verify no wrong/blank persistent thumbnails, then wait for visible thumbnails.
- Search quickly, change sort and album while scanning, verify only latest results.
- Return from background, revoke access, check no stale data or thumbnails.
- Open/close images repeatedly, use external video player, check offline mode.
- Optional Android adb logcat -s GalleryRSPerf: record scan_ms/query_ms, item count, device model/OS. Compare RC2.1 only if comparable timing exists; no measured speedup claimed. Test 1k/10k real library if available; synthetic Rust 10k test is not device benchmark.

## v0.1.0 RC3.1 — LUMEN Horizon
Official launcher icon chosen by user; 9/9 checks passed on user's phone: launcher icon, startup, thumbnails, fast scroll, search and filters, correct thumbnails, retained permissions, opening photos/videos, offline. No quantitative performance or themed launcher/SD/partial-access results reported.

## v0.1.0 RC4 — Stability
Pending local build (14 Rust and 7 Python tests expected). Verify upgrade, rotation with selected album/filter/search, background and return at same scroll position, denied/revoked permission, automatic refresh and offline. Confirm BUILD-INFO.txt and SHA256. Device matrix: user's phone (model/Android not yet supplied); Android 10/13/14+ and ARMv7 unverified unless reported; SD/large library and measured timing pending. No remote CI.

## v0.1.0 RC5 — LUMEN Interface Preview
User screenshot of RC4 landscape: 8,189 files; stacked controls occupy most vertical space and three wide columns crop the grid. RC4 merge found on main; not all RC4 acceptance tests reported. RC5 accepted by user on 2026-12-29: 12/12 checks (portrait, landscape, adaptive grid, photos/albums navigation, album covers, search/filters, light, dark, AMOLED, system theme, persisted theme and retained permissions/previous functions). The user did not submit separate build logs or all RC4 stability checks; exact automated counts, specific permission revocation, SD and timing scenarios remain unverified. 16 Rust and 7 Python tests are included in the source. No date grouping/favorites yet. Do not record quantitative performance as passed from screenshot.

## v0.1.0 — Gallery Core (internal closure)
RC5 source behavior retained; only version metadata and documentation changed. VersionName 0.1.0, versionCode 8. Pending local Docker build, 16 Rust and 7 Python checks, Gradle/lint/APK verifier, checksum and BUILD-INFO, upgrade from RC5 preserving theme and permissions, and smoke test in both orientations. No public release/signing or remote CI. Merge to main after confirming the final build. Remaining device-specific RC4/compatibility/performance checks are carried into later hardening.

## v0.2.0 RC1 — LUMEN Timeline Experience
Pending local Docker build (17 Rust + 7 Python tests expected) and phone validation. Photos tab: month/year headers, featured photo when recent/default and portrait, varied mosaic and regular tiles, no duplicate entries; pinch outward enlarges, inward shrinks, five persisted levels, manual density menu, scroll anchor retained approximately by media index. Verify rapid scroll with 8k+ items, portrait/landscape, no accidental opens during pinch, filters and alphabetical sort without date headers, missing date fallback, albums unchanged, opening photo/video, themes and permission changes. v0.1.0 closure merge observed on main at 85926862ded306f708ea67aa5723f27feae6a248; final build smoke-test result not separately reported. Branch inherits closure source. No CI.

### RC1 user result
11/12 passed. User clarified the pending smoothness item refers to pinch zoom in/out animation, not vertical scrolling. RC1 merged to main. Quantitative performance not measured.

## v0.2.0 RC1.1 — LUMEN Fluid Motion
Pending Docker and phone tests: live pinch response, smooth reflow both directions, small/cancelled gesture settling, limits, repeated pinches, approximate focal anchor, no accidental opens, themes and retained functions; test reduced motion, rotation/background/permission invalidation. No CI.

### RC1.1 user result
8/8 passed: smooth zoom in/out, live response, no abrupt jumps, approximate position retained, no excessive thumbnail flicker, landscape and previous features retained. Pinch animation issue closed. Device-specific stress tests remain unreported.

## v0.2.0 RC1.2 — LUMEN Photo Viewer
Pending local Docker build and phone acceptance. Verify photos open full-screen without distortion, controls toggle with tap, details show available original dimensions/size/name/album/date/MIME, back preserves gallery position and filters, portrait and landscape, loading/error states, repeated open/close, permissions and offline, external video fallback and timeline pinch regression. Rotation or background closes viewer deliberately in this RC; restoring photo and gestures are RC2. No file edits, no remote CI.

### RC1.2 user result
11/11 passed: full-screen, proportions, hide/show controls, metadata, landscape, gallery position, repeated photo open/close, timeline pinch animation, offline and previous functions. Device-specific errors and rotation restoration were not part of that acceptance.

## v0.2.0 RC2 — LUMEN Gesture Experience
Pending local Docker build and device acceptance. Verify focal pinch 1x–5x, double-tap 2.5x and reset, pan within bounds, no page navigation during zoom/pinch, swipe left/right at fit, previous/next controls and boundaries, photo-only navigation within selected album/filter/order, rapid swipes without stale images/metadata, rotate and reopen same authorized URI at fit, back preserves gallery position, offline and mosaic gesture regression. Background invalidation closes viewer; recreation only restores authorized items. No new permissions/dependencies or remote CI.

### RC2 user result
13/13 passed on main: focal zoom, double tap, pan, previous/next swipe, transitions, counter, album/filter navigation, same photo after rotation, no accidental page changes during zoom, mosaic position and regressions. User requested enhanced photo-switch animation and visible media filter before RC3.

## v0.2.0 RC2.1 — LUMEN Slide & Filter
Pending local Docker build and device acceptance on main. Verify outgoing and incoming image slide in correct direction, no blank flash while next image loads, buttons/swipes, boundaries, metadata and counter sync, rapid swipes during transition, zoom isolation, rotation and back, reduced motion, visible filter Todo/Solo imágenes/Solo videos in photo timeline and album contents, search/sort and previous functionality. Video playback remains delegated until RC3. No CI.

### RC2.1 user result
8/8 passed on main: forward/back slide, no black flashes, all/images/videos filters, album filter and prior features retained.

## v0.2.0 RC3 — LUMEN Video Player
Pending Docker build and phone acceptance. Verify MP4 playback with audio, pause/resume, scrub, 10-second skips, mute, controls show/hide, portrait/landscape, rotation restores same authorized video and position paused, return to same timeline/album, end/replay, unsupported file error, background release (no audio), airplane mode, revoked permissions, prior photo/filters. Media3 1.6.1, local ContentDataSource only; no INTERNET/ACCESS_NETWORK_STATE, app-private signature receiver permission allowed. Verify APK manifest and existing 17 Rust/7 Python tests. No CI. Device codec compatibility and performance unmeasured.

### RC3 user result
13/13 passed on main: integrated video, play/pause, audio, 10-second skips, seek, mute, controls, landscape, position after rotation, replay, no audio after close/minimize, offline and previous functions. Unsupported codecs and revocation cases not separately reported.

## v0.2.0 RC4 — LUMEN Animated Media
Pending Docker build and phone acceptance. Verify GIF and animated WebP repeat, pause/resume, static WebP/JPEG/PNG unchanged, zoom/pan/double tap, animated-to-static and static-to-animated slide, metadata, rotation, no animations after close/background, offline, invalid file error/static fallback, photo/video regressions. Decode animated preview dimensions at most 1280px and 1MP; native decoder total memory is not explicitly bounded. No new permissions/dependencies or CI. Test actual GIF/WebP fixtures on device; do not claim broad codec or memory validation.

### RC4 user result (2026-12-29)
13/13 passed: GIF and animated WebP playback, loop, pause/resume, zoom, static/animated slide, details, landscape, animation stops when viewer closes, JPEG/PNG/static WebP, video player, offline and previous functions. Invalid/corrupt media and broader resource measurements were not separately reported.

## v0.2.0 — Media Experience (internal closure)
Seven stages functionally accepted: RC1 11/12 (pinch-animation issue resolved and verified in RC1.1), RC1.1 8/8, RC1.2 11/11, RC2 13/13, RC2.1 8/8, RC3 13/13, RC4 13/13. Total 77 positive checks across 78 reported checks, with the single original issue corrected; not 77 distinct requirements. Acceptance is based on user's device results, not independent execution or broad device coverage. VersionName 0.2.0 / versionCode 16; only metadata and documentation changed from accepted RC4. Final local Docker build, 17 Rust and 7 Python test logs, Gradle/lint, signature/ABI/permissions, SHA256 and BUILD-INFO, installation over RC4, smoke test of photo/video/GIF and retained themes/permissions remain pending. Main is the sole active development and compilation branch. No remote CI or public release. Next: v0.3 RC1 native sharing and batch selection; destructive operations deliberately deferred.

## v0.3.0 RC1 — LUMEN Selection & Share
User requested proceeding after 0.2.0 closure preparation; final 0.2.0 versionCode 16 smoke test not separately reported. Pending Docker build and device acceptance on main. Verify long press selects exactly one tile without opening viewer, tap toggles, select all respects current results and album, back/cancel, selected states survive scrolling/recycling/density changes, select all then deselect, native share one image/video and mixed batch with temporary read URI grants, cancel chooser, direct photo share, 100-item send limit (no partial send), scope change and rescan clear selection, landscape, themes, filters and all prior multimedia features. No file mutation, no new permissions or dependencies, no CI. Rotation/background intentionally clear selection. Video sharing is available from the gallery selection, not player controls.

### RC1 user feedback
Selection works; screenshots show Android single/multiple share chooser previews (four files in batch). Background grid disappears because onPause invalidates media; user requests drag selection and corrected viewer share icon. Full RC1 checklist not reported.

## v0.3.0 RC1.1 — LUMEN Selection Experience
Pending Docker build and phone acceptance on main. Verify translucent chooser leaves existing gallery visible for single/multiple share, no new thumbnails loaded while paused, full-stop clearing, same authorized photo restored after viewer share, cancel chooser and revalidation, denied/revoked access. Verify long press then drag and drag after selection, horizontal/vertical/diagonal sweep, no duplicate toggles on crossing same URI, edge auto-scroll, tap deselection, pinch outside drag, normal scroll outside tiles, album grid, timeline, rotation/background cancellation, corrected share icon and RC1 regressions. No changes to original files, new permissions, dependencies or CI.

### RC1.1 user result
12/12 passed on main: chooser backdrop, single/multiple share, long press and drag, horizontal/vertical drag, edge auto-scroll, album drag, tap deselect, icon, return and prior features. Specific revocation stress cases not separately reported.

## v0.3.0 RC2 — LUMEN File Operations
Pending Docker and device acceptance on main. Use disposable synthetic files only. Check rename one image/video, preserved extension, invalid name and collision rejection, system write consent allow/deny, cancellation, same file after rename, copy one/mixed batch to named Pictures/Movies album, unique names, size and SHA-256 of bytes accessible through MediaStore, originals unchanged, cancel and partial result, no publication of failed pending copies, low storage, access changes and previous selection/share. Copy limited to 100 files per operation and primary storage, no move or delete source. EXIF redaction may affect readable source bytes; cleanup of unpublished row is best effort. No new permission or dependency, no CI. Android 10 consent branch and broader device/volume matrix need tests.

### RC2 user result
15/15 passed: rename image/video, extension, invalid and duplicate names, cancel Android consent, single/multiple copies, destination album, original preservation, copy display/cancellation, refresh and prior functionality. User requests fewer Android confirmation dialogs. No independent hash evidence or broader device matrix reported.

## v0.3.0 RC2.1 — LUMEN Media Access
Pending Docker and device validation. On Android 12+ use overflow > Gestión multimedia avanzada, explicitly allow media-location metadata and manage-media special access. Check renaming multiple distinct disposable files without repeated OS confirmation where supported, direct rename of app-owned copies, normal consent fallback after declining/revoking access, Android 10/11 fallback, invalid and duplicate names, copy/share regressions, offline. No automatic grant, no all-files or live-location permissions. Exact APK allowlist updated with two optional permissions; 9 Python tests included, not executed in connector. Move deferred to RC2.2.

## v0.3.0 RC2.2 — LUMEN File Management
User requests viewer rename and existing/new album picker for copy and move. RC2.1 advanced permission acceptance not yet reported. Pending local Docker and phone validation. Use disposable files. Verify image/video viewer rename, existing and new album copy/move, mixed selection into Pictures, correct volume/path, unchanged original on copy, same URI and content after move, no duplicate source, collision rejection, consent denial, batch cancellation/partial result, same-album and incompatible destination exclusion, Android 10 fallback (no move), advanced access regression, selection/share and media viewer. No cross-volume move, source deletion, or new permission/dependency. MediaStore may uniquify conflicts outside visible catalog. No CI.

### RC2.2 user result
16/16 passed, including advanced permission setup, rename without repeated confirmation, viewer actions, existing/new destination, moves and copies, cancellation, originals and regressions. No independent device matrix or hash evidence.

## v0.3.0 RC2.3 — LUMEN Vault (experimental copy-only stage)
Pending Docker and device acceptance. Use disposable fixtures only. Test PIN setup, mismatch/wrong PIN, persistent retry delay, correct PIN after restart, optional phone authentication API30+, cancel, lock on background, recents/screenshots, private encrypted record inspection, image/video preview, 24 MiB limit and interrupted copy, tampered record rejection, original remains visible and unchanged, prior features. No restore/export or hiding original yet; no critical files. No independent security audit. Android 10 PIN only. No CI.

### RC2.3.1 — Biometric correction
User reports compilation fixed by explicit API 30 guard, PIN works but fingerprint fails. Move authenticated decryption AAD after CryptoObject authorization, separate BIOMETRIC_STRONG and DEVICE_CREDENTIAL prompts, defer accepted result until resumed (wipe on stop), reject stale callbacks and show OS error code or exception type without secrets. Preserve master key, PIN and records. Pending local Docker and real phone verification. No security downgrades, no new permissions/dependencies or CI.

### RC2.3.1 user result
7/7 passed: PIN, fingerprint enrollment/unlock, phone credential, cancel, background lock, existing records. No large-file or independent security tests reported.

## RC2.4 — LUMEN Private Album & Recovery
User requests 2 GB files and access security only, no additional content encryption. New app-private unencrypted records, old encrypted format retained. Import and recovery 128 KiB streaming with long byte counters, SHA-256 readback, pending destination publication, no source removal. FileDataSource for new private videos. Test disposable 2+ GB media, seek, cancel, disk full, restart, original unchanged, legacy preview/recovery, PIN/phone auth and lock, private data not indexed by MediaStore, existing/new recovery album, destination collision and failed recovery. Debug APK/root can access app private files outside UI gate; no backup. Device build/acceptance pending. No CI. True move deferred to RC2.5.

### RC2.4 user result
13/13 passed, including 2 GB import, video playback/seek, recovery existing/new album, cancellation, legacy entries, authentication and lock. No independent byte hashes or crash stress logs.

## RC2.5 — LUMEN Private Experience
Pending Docker/device checks on disposable media. Test true move after byte-identical source/private readback and Android consent, denial keeps both, original metadata access denial, 2 GB move, recovery move after verified public readback, cancellation, insufficient space, duplicate names, legacy entries, grid thumbnails and themes/search/filter/density, private zoom/swipe/animation, shared video controls, secure windows, lock during transfer/viewer/dialog and previous features. No new permission or remote CI. No claim of atomicity with concurrent external modification; Android performs source deletion after consent. Monthly timeline and private multiselect not implemented in this RC.

RC2.5 follow-up: no import replay on recreation, cancel/clear queued thumbnails without retaining copied keys, release private video before wiping legacy bytes, guard stale dismissal callbacks, pinch density in private grid; restore interrupted retirements when payload still exists. Concurrent source changes remain a non-atomic boundary. Test cancellation and process interruption with fixtures.

## RC2.5.1 — LUMEN Vault UX Polish
User requested full visual polish after RC2.5; no completed RC2.5 checklist supplied. Verify full update without losing existing vault data, PIN and both system auth methods, inline failure/rate limit, keyboard and landscape, themes and system bars, search and filter states, thumbnails (legacy photos), density persistence, empty and loading states, image zoom/swipe/animated new images, immersive chrome and private shared video controls, 2 GB playback, copy/move both ways and cancellation, secure windows/background lock. No storage algorithm changes, no new dependencies or permissions, no remote CI. Pending Docker and phone acceptance.

RC2.5.1 hotfix: user reports crash entering vault after visual polish; no stack trace supplied. Isolate optional window appearance, simplify icon and PIN styling, measure lock layout with parent width, fall back to prior compatible authentication screen on synchronous UI construction error and fail closed on gallery construction error. Log class and limited stack frames locally with GalleryRSVault, no private details. Root cause unconfirmed; async layout failures still need crash buffer. Pending device validation.

## RC2.5.2 — Vault UI Match
User screenshots confirm entry and 12 private tiles after RC2.5.1 hotfix, not full acceptance. Integrated public-style header, conditional search, compact filter, private incorporation-date grouping and shared LumenMosaic row/geometry; equivalent focal pinch animation; native themes. Check public timeline regression, hero/varied tiles with no duplicates, small and empty sets, dates, search/filter/order, portrait/landscape density and persistence, existing PIN/biometric and fallback, move/copy both ways, large video, lock clears private rows and cache. No new permissions, no storage format change; only read mtime on listing. No remote CI; local build pending.

RC2.5.2 local host JVM geometry check: 25,800 combinations passed with exact shared source blob 92acc0bdf8ea297363127f1ddda8986367855cac. Counts 0–128, densities 2–6, both orientations, grouped/ungrouped, hero variants and five widths. All items included in order, positive in-bounds tiles and no overlaps within rows. This tests pure layout geometry only, not Android rendering, touch handling, Lint or storage operations. Reproduction: javac -d mosaic-test-out android/app/src/main/java/io/galleryrs/app/LumenMosaic.java scripts/tests/LumenMosaicTest.java; java -cp mosaic-test-out io.galleryrs.app.LumenMosaicTest.

## RC2.5.3 — Quick Unlock
User reports RC2.5.2 works after theme syntax fix, no full acceptance checklist received. Automatic single biometric prompt on fresh vault entry, only for configured vault/system-auth and available strong biometrics with foreground/focus. No auto retry after cancellation, error, manual lock, background resume or configuration recreation; explicit PIN/biometric/phone credential remain. Check fresh open, cancel and PIN fallback, fingerprint success, new vault without auto prompt, unavailable sensor, lock/background, import entry and retained data. Local Docker and device tests pending; no CI.

## RC3 — Selection & Delete
User reports RC2.5.3 working, no full checklist. Public single/batch trash through Android 11+ system request; private single/batch definitive deletion with explicit confirmation; private rename (including encrypted legacy) and batch recover/move to compatible album, shared drag gesture. Test disposable files only, denial/cancel, exact selection, auto-scroll, lock on background, duplicate name, extension, 2 GB rename/move, mixed types, partial results, legacy entries, public gallery and private quick unlock regression. No Android 10 public trash, no in-app restore yet. Local compilation/Lint/device pending. No CI.

RC3 follow-up: process-wide synchronization for AtomicFile metadata readers/writers (including legacy entries), exact entry revalidation at retirement, recover surviving interrupted payloads, guarded private menus and public trash result on resume. No Android compilation or device validation in this review.

## RC3.1 — Quick Delete
User reports RC3 in order and requests toolbar shortcuts. Shared delete vector, direct public trash action adjacent to share and private permanent delete action adjacent to select all. Both route through prior confirmation and limit; no new deletion path. Test one/many, cancel, over 100, Android 10 public button hidden, private lock and narrow portrait. Local Docker and phone validation pending. No CI.

## RC3.2 — Vault Thumbnail Cache
RC3.1 reported working. Compare initial cold load vs repeated scroll, return after lock/unlock, video thumbnails, density changes, fast scroll, mixed files, memory pressure and delete/move cache invalidation; confirm no thumbnails exposed to gallery or screenshots and no original mutation. Disk cache is encrypted and bounded, no permissions or dependencies. Legacy encrypted videos still use placeholder. Local build/Lint/device and timing measurements pending; no CI.

## RC3.3 — Video Gestures
RC3.2 reported working. Shared dialog implements right-half double tap +10s and hold temporary 2x. Test in public and vault: single tap, double tap and repeat, clamp near end, long press during playback, release/cancel, movement beyond slop, multi-touch, paused video (no autoplay), file menu/focus loss/background, playback end, timeline seek and controls, landscape, 2 GB. Existing private secure window unchanged. Local compile/Lint/device tests pending; no CI.

RC3.3: user acceptance 8/8 (advance, temporary speed, release, indicators, public, vault, landscape and prior controls). RC3.3.1 requested left-half activation and feedback placement; verify same positive seek and speed, right side does not activate them, portrait/landscape and both galleries. Local build and device acceptance pending. RC3.4 trash management deferred.

## RC3.4 — Recycle Bin Management
RC3.3.1 reported working. Public trash Android 11+: visible trashed rows only, mounted volume and existing grants, thumbnails when provider allows, expiry, individual/batch restore/delete and empty visible snapshot. Confirm exact row and scope before requesting system mutation; provider controls actual result and expiry. Test disposable photos/videos, cancellation, partial permissions, revoked access, changed/expired items, empty state, mixed volumes, 100/2000 limits, drag selection, themes/orientation, vault isolation, no regression. No direct resolver delete/update for trash. Local Docker/Lint/device validation pending; no CI.

RC3.4 build correction: user's local javac reported missing androidx.annotation.RequiresApi in TrashStore and TrashActivity. Use SDK-provided android.annotation.TargetApi(Build.VERSION_CODES.R) instead; existing MainActivity API 30 launch guard and TrashActivity early finish on API 29 remain. No dependency, permission or behavior changes. Local rebuild and Lint pending.

## RC3.4.1 — Optional Recycle Bin
RC3.4 reported working after SDK annotation fix (no full checklist received). New persistent public_trash_enabled setting defaults to true. Both public viewer menus and selection toolbar use existing askTrash/requestTrash pipeline; snapshot selected mode, reject changed preference, use distinct Android trash/delete request codes. Test single and batch in both modes, cancellation of setting and deletion, restart persistence, existing trash retained/restore, permission denial, Android 10 menu hidden, no vault changes. No remote CI; local compilation/Lint/device validation pending.

## RC3.4.2 — Recycle Bin Settings
RC3.4.1 reported working. Move the existing preference from MainActivity menu to TrashActivity native switch with explanatory text and disable confirmation. Cancel keeps persisted mode; previous preference and trash contents preserved. Test menu entry, switch in empty/nonempty trash and selection mode, cancellation, persistence, direct deletion and reactivation. Local build/device pending; no CI.

## RC4 — File Safety (source review, pending acceptance)
RC3.4.2 reported working. Reviewed MediaFileOps, VaultStore, VaultActivity, MainActivity and TrashStore. Findings: public mutation identity previously mostly name/MIME; ambiguous publication could trigger cleanup; private copy lacked directory fsync; setup did not count interrupted records. Hardened all four; no new destructive paths. TrashStore already checks generation, expiry and state. Add host MediaIdentityTest (13 assertions), existing LumenMosaicTest to local build, and Rust serde identity roundtrip. Not executed in this review; user Docker build is the gate. Test disposable fixtures: same-name source changed after selection; cancellation/permission denial; SHA-256 and 2GB copy/move both directions; no space; interrupt while copying; deny consent; trash on/off; restore/delete; background lock; legacy private data; themes/gestures. No claim of atomicity across MediaStore consent or fault-injection results. Pending publication rows may remain until platform expiry after ambiguous commit, intentionally prefer preservation. No remote CI.

## v0.3.0 — Internal closure
RC4 user responded `listo sigamos`; treated as general functional acceptance on user's tested phone, not as evidence of all 22 checks or measured performance. VersionName 0.3.0, versionCode 38; source baseline from RC4, no runtime behavior changes. Add existing locked serde_json to dev-dependencies for Linux host test (the prior manifest declared it only for Android). Lockfile unchanged, verify cargo test --locked in Docker. Final build, Lint, APK verifier and signed in-place update with existing vault, permissions, trash preference and viewer smoke test pending. Do not uninstall or clear data. Android/version/device coverage and failure injection remain open; no public release or remote CI. Next v0.4.0 RC1 Smart Index.

Final v0.3.0 build correction: local javac reported unavailable OsConstants.O_DIRECTORY. Open directory with public O_RDONLY, verify opened descriptor via Os.fstat/S_ISDIR, retain fsync and fail-closed handling. No format, dependency, permission or version change. Local build/Lint and device durability checks pending.

## 0.4 RC1 — Smart Index
User reports v0.3.0 ready after fsync SDK correction. New disposable public-only SQLite index plus Rust incremental missing-row planner. Five new Rust tests: matching generation, missing/removed rows, invalid/duplicate live key, mismatched kind/volume, cold and duplicate cache. Test cold/warm startup via GalleryRSPerf counts; add/remove/rename/move/trash/restore and rotate; grant full, downgrade to partial/single-kind/denied and change selected set; Android 10 baseline fallback; remove volume/timezone change; simulated cache corruption and ordinary full-scan fallback. Verify RC4 identity fields remain intact and vault unchanged. No true UI paging yet. No measured speedup or completed build claimed. Local Docker, device and performance tests pending; no CI.

RC1 follow-up source check: use single collection query when every live row needs refresh; validate all returned rows against the census. Execute secure_delete PRAGMA using a cursor, avoid repeated schema-version writes. Local verification pending.

## 0.4 RC2 — Favorites & Startup
RC1 reported working. Add private bookmark preference store independent of disposable index, Rust favorites filter against authorized current rows and date_added, pin/unpin visible albums, navigation/restoration, selection actions, launch theme and library-state overlay. Two Rust tests added for matching identity, visibility, rename/generation and filters. Test favorite photo/video, batch add/remove, rename/move/restore, copied file not automatically favorite, partial/revoked permissions, index rebuild and restart persistence, pin/unpin and album navigation, rotation, dark/light/AMOLED, empty/error/access screens, cold/warm startup and unchanged vault. No timing measurement or device tests executed here; first_frame_ready_ms only measures pre-draw from Activity.onCreate. No remote CI. Optional hidden albums deferred.

RC2 build correction: user Docker Rust test run reported 24 passed, 1 failed (favorites_only_visible_and_matching_added). The indexed fixture omitted album_id, while catalog intentionally normalizes missing album_id. Populate the fixture with the actual volume/path identity and relative_path as MainActivity does; retain full equality assertions, favorite identity tests, and production behavior. Re-run all 25 tests and APK build locally. No CI.


## 0.4 RC2.1 — Gallery Speed & Pin
RC2 user reports APK compiled and validated, local favorites independent of vault/system, pinning functional but marker incorrect, gallery images about 2 seconds to load. RC2.1 uses vector pin, bounded three-worker thumbnail pool, shared 240px keys within the same scan, and scan-local permission check coalescing with explicit fresh boundary checks; preserves full invalidation and partial-access fallback. Validate cold/warm start (compare `scan_ms`, `index_ms`, `query_ms`, `first_thumb_ready_ms`), rapid scroll, repeat pin/unpin with recycled album cells, all themes, restart, partial/revoked permission, background/resume, favorites and vault unchanged. First-thumb metric is bitmap delivery, not a measured screen draw. No local Docker or device tests performed by assistant; no CI.


## 0.4 RC2.2 — Gallery Resume
User video shows initial loading overlay for approximately four seconds and a repeated overlay on tab switching and reopening. Code previously discarded the catalog and bitmap cache on pause and ran Rust again on tab changes. RC2.2 revalidates an in-process snapshot by full current authorized census (URI and generation) and provider epoch; skips SQLite, JSON serialization and default catalog recomputation on a matching warm snapshot. Canonical Photos and Albums use the same read-only result; other filters/favorites remain independent. Public bitmap cache remains bounded and hidden on pause, only reused after the same verified snapshot is returned; different or limited access clears cache. Verify repeated home/resume and back/relaunch, unchanged tab switching, permission revocation/selected media, external additions/deletions/edits, manual refresh, theme/rotation, favorites/pins/vault. Compare `index_memory_hit`, `index_ms`, `scan_ms`, `query_ms`, `first_thumb_ready_ms` on cold and warm starts; cold process still scans. No device test or Docker compilation performed here. No remote CI.


## 0.4 RC3 — Advanced Search
RC2.2 accepted by user and fast-forwarded to main (5e955e403cf6c4c2b050527081f1e1875973a940); no device timings supplied. RC3 adds three Rust tests for inclusive lower/exclusive upper bounds, date fallback and unknown metadata, and combined filters with favorites and album. On device: verify each date preset and size band (including exact boundaries), combine text/type/album/favorites, clear filters, rotate, switch tabs, no results, permission revocation, warm reopening and vault unaffected. No remote CI. Compilation and device verification pending.


## 0.4 RC3.1 — Format Search
User confirmed RC3 date and size filters work; integrated into main. RC3.1 adds MIME-based format groups and tests for aliases, generic MIME, wrong filename extensions, combined favorites/date/size/name/album filters and unfiltered album totals. On phone verify JPEG/PNG and video formats available on the device, combined filters, clear, rotate, favorites, unchanged unfiltered views and vault. No local build/tests performed here; no CI. True UI pagination remains pending.


## 0.4 RC3.2 — Resume Stability
User requested RC3.1 merge and reported recurrence of reload seen in earlier video. Source comparison confirmed RC2.2 fast paths were not removed, but cache belonged to Activity, and warm snapshot matching included global provider generations even when all visible URI/generations matched. RC3.2 keeps a bounded cache on verified process snapshots, requires fresh authorized census before attachment, retries transient races without wiping SQLite, and memoizes bounded filtered queries. Verify repeated Home/resume, Back/reopen (Activity recreation), cold force-stop/reopen separately, Fotos/Álbumes/Favoritos with filters, external add/delete/rename, permission revocation and partial access, theme/rotation, vault unchanged. Capture `adb logcat -s GalleryRSPerf:D` for scan_reason, index_memory_hit, index_retry, thumb_cache_bytes, scan_ms, query_ms, first_thumb_ready_ms. No device timings or new APK generated here. No CI.


## 0.4 RC4 — Catalog Pagination
RC3.2 merged to main by user request. RC4 Rust query sessions expose compact header and bounded pages; Java caches four 128-row pages per result, preloads first page off UI, uses global URI index for select all/find and photo-only navigation. Three added Rust tests cover exact page bounds, empty catalog and filtered header/global album totals. Device: scroll across page boundaries and back; fast scroll to oldest; pinch, rotate, tab switches, filtered/favorite/album counts; select all includes offscreen files, preserve max operation limits; viewer first/last/next/previous and cross-page; permission revocation/partial; external add/delete/rename; warm reopen; vault unchanged. Log `catalog_page`, `cached_pages`, `scan_ms`, `query_ms`, `first_thumb_ready_ms`. No local build or measurements executed here. JNI page serialization is demand-driven, SQL query and Rust result still full; no CI.


## v0.4.0 — Internal closure
User reported RC4 ready and authorized integration into main at c6bb357406055a1c3605d1a18bde2c445c0572c6. This is functional acceptance by report, not an independently verified full checklist. Final metadata 0.4.0 / 47. Before accepting final: run local Docker from clean release commit; verify Rust tests (33 declared), JVM and Python tests, Gradle build/lint, APK signature, alignment, ABI and permissions; install as update with same signing key without uninstalling or clearing data; verify public catalog, favorites, pins, all search filters, pagination and gallery reopen, viewer, file operations and vault with disposable media. Compare available logs; performance, SQL-side paging, cross-device compatibility and permission regression coverage remain open. No public tag/release and no remote CI.


## v0.5.0 RC1 — Visual System
Based on prepared v0.4.0 closure; user elected to proceed, no separate final 0.4.0 build evidence. Verify local Docker including LumenPaletteTest, 33 declared Rust tests, APK signature/ABI/permissions, same-signature upgrade without data loss. In all four theme modes inspect gallery, albums, favorites (including empty/unfiltered and no results), vault lock/auth and content, trash/settings, search/selection, public/private photo/video viewer, navigation/rotation; check existing scroll, filters, gestures and file operations on disposable media. No visual screenshots or local build from this change yet. Contrast test covers selected token pairs, not full accessibility certification. No remote CI.


## 0.5 RC2 — Customization
RC1 user reported ready and requested next stage; merged to main. No separate complete logs. RC2: run Docker including LumenCustomizationTest; update without clearing data, open appearance dialog, test cancel/apply, all themes, each initial tab on fresh Activity, current tab on recreation, density/gesture persistence, hero enabled/disabled and filters, auto/bottom navigation in portrait/landscape and >=600dp tablet or emulator, independent vault density and secure lock, existing filters/pagination/favorites/operations. Tablet layout and APK not yet visually verified. No remote CI.


## 0.5 RC3 — Accessibility
RC2 user marked 8/8. Verify local Docker including LumenLanguageTest and existing palette tests; same-signature update, switch ES/EN/device and restart, verify navigation/filters/date labels/favorites/vault/trash/viewers, preserve filename/album identity and filter results. Check TalkBack labels, keyboard focus, font scale 1.0/1.3/2.0 in portrait/landscape, contrast and all destructive flows with disposable media. First delivery only: remaining Spanish operations/errors and details require review; no full accessibility or translation claim. No CI.


## 0.5 RC3.1 — Viewer Favorites
Verify Docker, then add/remove photo and video by heart, repeat from overflow, swipe across favorite/non-favorite photos, remove from Favorites without closing viewer, return and check count/tiles, reopen app, check playback continuity, animated images, rotation, revoked/partial permissions, unknown identity, ES/EN labels and vault has no public favorite button. No full build/device evidence yet. RC3 localization and accessibility checks remain open; no remote CI.


## 0.6 RC1 — Photo Transform
User authorized merging RC3/RC3.1 and moving to v0.6. Main verified at 356300d; separate v0.5 final build, full localization/accessibility verification not provided. Run Docker including PhotoTransformTest; update without clearing data. Test static JPEG/PNG portrait/landscape, four rotations, inverse rotations, both flips, combined transforms, reset, close/reopen unchanged; animated GIF/WebP/video and vault unaffected; swipe viewer, favorite, permission change/background/rotation close editor. Check original bytes unchanged on disposable sample. RC1 preview only; no save. No build/device validation executed here.


## 0.6 RC2 — Photo Crop
RC1 user reported working and merged. Run local Docker including PhotoCropTest; update APK. Test free crop by all corners, move at bounds, all ratios on portrait/landscape, rotate/flip with a non-centered crop, preview and adjust, reset, landscape scroll controls, closing/background/permissions, original unchanged, English labels, vault/video unchanged. Touch and accessibility checks pending (custom frame needs further assistive controls). No local APK or device testing here.


## 0.6 RC3 — EXIF Manager
RC2 integrated after user confirmation to proceed. Run Docker including PhotoMetadataPolicyTest; verify JPEG with EXIF, PNG/no EXIF, inaccessible or corrupt metadata, camera fields, GPS visibility wording, ES/EN labels, both policy choices, reset/close/background/permission changes and no file mutation. Policy intent only; no saved output yet, actual metadata verification belongs to RC4. No local APK/device validation executed here.


## 0.6 RC3.1 — Metadata Recovery
Run local Docker including WhatsAppMediaNameTest and RC3 tests. Test genuine WhatsApp JPEG/MP4, document/original EXIF, business path, renamed files, invalid filename date, exported filename, ordinary camera photo, no EXIF, video without date or frame rate, corrupt/unsupported, partial/revoked permissions, rotation/background and ES/EN. Compare visible source dates with independent metadata tool; distinguish inferred filename date from capture. Confirm source bytes unchanged and no automatic timeline changes. No actual sample files or Android build tested here. RC3 EXIF validation also pending; no remote CI.


## 0.6 RC4 — Save Edited Copy
Run local Docker including PhotoExportPlanTest and earlier RC3/RC3.1 tests. Test JPEG/PNG, EXIF orientation 1–8, crop edges, rotation/flip, transparency, source SHA-256 unchanged, exact output dimensions and visually decoded output, GPS absent with both policies, allowed JPEG tags, no unsupported tags, name uniqueness, multiple copies, low memory, cancellation, background, permission loss, low storage, provider failures and pending row cleanup. Check Android 10+ and selected access, observer refresh and Gallery RS Edited album. No APK/device tests executed here; actual export metadata and full pixel verification pending. No CI.


### RC4 compile fix
User's local Docker build reached compileDebugJavaWithJavac and failed on the incorrect android.app.DialogInterface namespace in LumenPhotoEditor. Corrected to android.content.DialogInterface.BUTTON_NEGATIVE. AndroidX annotation and deprecation warnings were nonfatal in the supplied log; no dependency changes. Rebuild locally required; no APK published by the failed build.


## 0.6 RC4.1 — Photo editor polish
RC4 reported working by user after compile fix; no detailed checklist supplied. Rebuild locally and check editor sections, save in JPEG/PNG, privacy choices, reset, portrait/landscape, large text, small display, English, cancellation and gallery refresh. Export engine unchanged. No APK compiled here.


## 0.6 RC4.2 — Photo Color
Rebuild locally including PhotoColorTest. Check each preset, strength 0/100, seven sliders, manual reset preserving preset, global reset, before/after color comparison, crop/rotation/flip combination, JPEG/PNG output colors and alpha, portrait/landscape, EN/ES, cancellation and original unchanged. Compare exported image visually to preview on SDR test files. No Android build or device test run here; global color matrix only.


## 0.6 RC4.3 — Advanced Photo Studio
RC4.2 approved and merged. Run Docker including PhotoAdvancedTest. Verify independent tonal regions on gray ramp; whites/blacks endpoints, all curve channels and neutral/reset, fixed point dragging/slider labels, RGB histogram changes with crop and edits, luminance noise smoothing on noisy images, sharpening and texture/clarity on edges, vignette at crop center/edges, alpha PNG and white JPEG background, combination with existing filters, compare without effects, cancellation, rotate/flip, EXIF orientations, permissions and background. Preview uses bounded SDR sample and spatial effects are approximate versus full-size. Check actual export, original SHA unchanged, device memory and latency on large images. No APK/device validation performed here; no remote CI.


## v0.6.0 — LUMEN Photo Tools internal closure
- RC1 reported working, RC2 authorized to proceed, RC4 reported working after compile fix, RC4.2 user authorized main merge, RC4.3 user authorized main merge and closure on 2026-12-29. No complete RC4.3 checklist/logs supplied; do not infer individual test outcomes from authorization.
- Final build 0.6.0 (versionCode 60) pending local Docker. Retain same signing key, install as update, verify media access, favorites, vault, trash, photo editor, WhatsApp metadata, JPEG/PNG export and original unchanged. Record BUILD-INFO and SHA256.
- Outstanding: detailed tonal/spatial/export verification, memory and latency on representative files, accessibility/TalkBack, partial and revoked access, Android/ABI matrix, no automatic date repair. No remote CI or independent device testing.


## v0.7.0 RC1 — Gallery Cleaner unified
Build Docker including CleanerRulesTest. Test identical files with distinct names/paths, same-size different bytes, unknown/changed sizes, revoked access, zero groups, photo/video duplicates, threshold sorting, selected count/bytes across tabs, no initial selection, keep-one rule, 100 limit, cancellation/back/background, changed file before cleanup, retained sibling changed, Android trash on/off and consent cancellation, Android 10 read-only, partial permissions, favorites and vault intact. Validate large collections and total hash duration on representative device. Accessible provider byte hashes may omit redacted metadata. Final APK/device validation pending; no remote CI.

Unified RC1 review refinement: final confirmation lists selected names, sizes and paths across both tabs. Rechecks retained identities after hash verification; system consent still has a non-atomic external-change window. Verify row/checkbox interactions and cancellation with mixed selections.


## v0.7.0 RC1.1 — Bulk selection
User reported remaining RC1 functionality validated, no detailed checklist provided. Test groups with/without favorites, all-favorite groups, more than 200 eligible copies, earliest catalog addition retention, count and selection across groups, existing mixed selection replacement cancellation, manual adjustment and keep-one guard, confirm/cancel Android cleanup, fresh rescan and next batch, Android 10 read-only. CleanerRulesTest includes 214 eligible with first 100 selected. No local build/device test executed here.


## v0.7.0 — LUMEN Gallery Cleaner internal closure
- User reported RC1 functionality validated, then authorized RC1.1 merge and closure on 2026-12-29. No full individual checklist, Docker output or device benchmarks supplied; do not infer each test passed.
- Final 0.7.0 (versionCode 63) build pending local Docker. Install as update using same signing key; verify catalog, media permissions, favorites, vault, trash, photo tools, duplicate groups, large-file thresholds, bulk selection and explicit cleanup/consent. Record BUILD-INFO and SHA256.
- Outstanding: large-library timing, retained-file external-change window during consent, partial/revoked permissions, accessibility, Android/ABI matrix and device regression. No remote CI or independent device testing.


## v0.8.0 RC1 — Local Experience unified
Build Docker including LocalPreferenceRulesTest. Check all visual settings, language/theme recreation on returning to gallery, vault density preference, trash disable confirmation/cancel, Android permission screen, stats full/partial/denied/unknown size/SD/observer refresh, internal volume availability, index/cache clear and regeneration without original/favorite/vault changes. Export saved preferences via local document picker, inspect JSON allowlist, import valid file and review/cancel/apply, reject invalid schema/types/unknown keys/oversize/trailing content, cancel picker, background/rotation, storage/provider failure, EN/ES and Android 10+. No APK/device validation performed here; no remote CI.


### RC1 lint correction
User local Docker build reached lintDebug; WrongConstant in LocalSettingsActivity header (Typeface.create style literal 0). Replaced with Typeface.NORMAL. No lint suppression, baseline or dependency changes. Report had 92 warnings; full warning report not supplied. Rebuild required; no new APK published by failed build.


## v0.8.0 — LUMEN Local Experience internal closure
User authorized closure after local lint fix. No complete device checklist or final build log supplied. Build final version 0.8.0 (versionCode 65), install update with same key, smoke test settings, gallery, vault, trash, cleaner, editor, cache, preference export/import. Review full Lint report in v0.9.0; previous failed build had 92 warnings, not assumed current count. Quantitative benchmarks and broader device/permission tests pending. No remote CI.


## v0.9.0 RC1 — Performance Baseline
New Rust tests: 1k/10k mixed fixtures, global album counts, order, complete pagination, search, video filter, changed/revoked index keys. Explicit ignored release benchmark invoked by local Docker (1 warmup, 7 samples; median/max). CSV parser fails missing/duplicate phases; raw output retained. Host RSS process high-water mark is not Android RAM. Device logs and dumpsys protocol in PERFORMANCE.md; no results supplied yet. Lint remains enforced, report copied on successful build if available. RC1 pending local execution.


## v0.9.0 RC2 — Performance Optimization
RC1 user-supplied CSV and Lint report: 0 errors, 92 warnings; host baseline documented in PERFORMANCE.md. RC2 compile and compare CSV using same toolchain and workload. Run all existing Rust index/catalog and Java transform/crop tests, verify rotations, crop, histogram and advanced effects separately and combined (vignette only, noise, sharp, texture, clarity). Check export/preview and original unchanged, especially edges and transparent PNG. Four DrawAllocation findings addressed at source, remaining count not known until Lint rerun. No actual RC2 measurements or device validation here.


## v0.9.0 RC3 — Privacy & Security
RC2 BUILD-INFO matches commit 958ff0a; reports 0 errors/88 warnings. Build RC3 locally, verify APK permission allowlist, no network permission, install update same signature without uninstall. Verify old `.vlt` and current `.private` read unchanged; PIN failure/delay/reset, biometric enrollment/invalidation/fallback on supported API, lock on background, no private data in backups. Check secure-window behavior for inspector/editor/cleaner dialogs. Test export JPEG with strip and camera-only, PNG, malformed images, GPS absent, source unchanged. Import valid preferences and reject duplicate root/preference keys, unknown fields, wrong types, nested objects/arrays, trailing data, invalid UTF-8 and >16 KiB; confirm/cancel. Review backup rules in merged manifest; Android device-transfer behavior remains device/vendor-dependent. Re-run performance and lint; no new results claimed here. No remote CI.


## v0.9.0 RC4 — Dependency & License Audit
Run local Docker with -AuditOnline for OSV evidence (public coordinates only). Keep BUILD-INFO, DEPENDENCIES.json, GRADLE-INVENTORY.json, LICENSES.csv, VULNERABILITIES.json, TOOLCHAIN-PACKAGES.tsv, LINT-REPORT and performance CSV. Check resolved scopes and artifacts, missing/inherited licenses, advisory IDs and applicability. No OSV response is not a clean scan; status incomplete/not_run blocks audit closure, not debug APK creation. Unit tests use fake OSV responses. No actual Gradle graph/OSV scan or license notices verified in this environment. RC3 user authorized proceeding; detailed results not supplied.


## v0.9.0 RC5 — Compatibility & Accessibility
Owner authorized continuation after RC4, declined vault per-file encryption. No RC4 audit output supplied. Run local Docker with -AuditOnline; review reports. Crop test cases cover repeated center scale, aspect, bounds and movement. Validate visible crop buttons, TalkBack announcements, curves sliders, 200% font scale, ES/EN date and labels, portrait/landscape, Android 10/11/12/13/14/15 and ARM64/ARMv7 where devices available. Same-signature upgrade without uninstall; test vault legacy/current files, permissions, export/cleaner, backup/import. Record untested cells and full lint output. No local execution or device results here.


## RC6 — Final fixes and dependency remediation
RC5 supplied Lint 0 errors/77 warnings, OSV complete, 192 components / 14 affected coordinates / 53 distinct advisory IDs; 36 license declarations need review. RC6 targeted dependency version updates, resolved-version checks and plural/RTL/API/bundle locale changes. Run local Docker -AuditOnline, confirm actual resolved graph and compare advisory IDs, review licenses and notice obligations; do not assume all findings fixed. Test video playback, photo export, cleaner singular/plural dialogs (0/1/many), Android 10 MediaStore branches, language switch, same-signature update, vault and permission regression. No new local compilation or device results supplied. Vault stays app-private without individual encryption per owner decision; no migration.


## RC6.1
RC6 user supplied matching dependency/license/OSV reports. One build-only advisory remains (Commons Lang 3.14.0). Pin 3.18.0 and verify resolved graph. Run Docker -AuditOnline, retain LINT-REPORT, BUILD-INFO and VULNERABILITIES; confirm no new advisories. No RC6 lint report, no RC6.1 execution or device test independently performed. License notices and final release gates still pending.


## RC6.1 accepted audit evidence / RC6.2 notice collection
OSV complete, 192 coordinates and zero matches; Lint 0 errors/57 warnings (35 SetTextI18n, 6 UnusedResources, 4 InlinedApi, 3 UseRequiresApi, 2 ObsoleteSdkInt, 2 ViewConstructor, 2 ClickableViewAccessibility, 1 AppBundleLocaleChanges, 1 UsableSpace, 1 MonochromeLauncherIcon). Biometric API warnings, SmartIndex/Trash API annotations, gesture accessibility and Android 10/11 device behavior remain verification items; do not hide or remove guards. Other warnings are UI/maintenance or conservative disk-space policy, not observed runtime failures. RC6.2 local license collector/test and evidence artifacts added; rerun Docker -AuditOnline, inspect LICENSE-EVIDENCE.json/zip and review actual notice coverage. No new dependency or functional changes. Device tests, notices and public release gates remain open. Owner decision retains unencrypted individual vault records. No remote CI.


## RC6.2 license evidence validation
Owner supplied JSON/ZIP for d2cb0c9; all 157 hashes and embedded index verified, ZIP CRC passed. Collection succeeds; source notice completeness remains pending. See LICENSE-REVIEW.md. Documentation-only review commit, no versionCode change or independent APK/device test; no merge until authorized.


## v0.9.0 — internal development closure
RC6.1 reports 192 audited coordinates / zero OSV matches, Lint 0 errors/57 warnings. RC6.2 supplied license evidence verified (157/157 hashes); no complete notice clearance. Final versionCode 74 and versionName 0.9.0; final local build and same-signature update not executed here. Device matrix, accessibility/biometric API warnings, final distribution signature and license obligations remain open. Prior to v1.0.0 conduct UX/UI audit and approved prototype, then native implementation and regression checks. No new media storage or permission changes, no remote CI.


## LUMEN RC0 — compact filter preference
Owner rejected permanent filter chips after seeing the Android UI. Restore original compact media-type selector next to status, including inside albums and Favorites; album overview remains unchanged. Preserve upper filter menu (sort, density, advanced filters, reset) and existing filtering logic. Verify portrait/landscape, ES/EN, all themes, type changes and independent advanced filters. No dependency, version or permission change. Local build/device confirmation pending.


## LUMEN RC1 — visual system
Owner authorized continuation after compact-filter preference; comparative RC0 reports not supplied. Add semantic controlOutline, visible focus and selected states, icon tooltips, adaptive compact filter and navigation sizing. Pure LumenPaletteTest extends contrast checks for foreground/secondary/accent/destructive text and interactive outlines across surfaces; run local Docker. Device checks: four theme modes, ES/EN, font scales 100/150/200%, narrow/landscape and tablet, touch targets, keyboard focus and TalkBack. No claim of full WCAG compliance or 9.5 rating. No dependency/version/permission or vault storage changes. No remote CI.


## LUMEN RC2 — gallery organization (device validation pending)
- Open Albums, select All/Pinned/Other, pin and unpin in each view; confirm counts, empty groups and first visible anchor. Search albums, open one, return, rotate and verify restored group/search/scroll.
- Open Filters > Jump to month on date-sorted timeline; verify first/latest/oldest months, featured photo, and no duplicate media. Name sort must hide the shortcut.
- Combine date, size, format, type and text; remove each active criterion from the filter menu independently, compare result counts and confirm the compact selector remains unchanged structurally.
- Test all density settings 2–6, favorites, last item of pages with 1,000/10,000 records, no duplicates, partial access/permission changes and Spanish/English. Verify no stale inaccessible media is shown.
- Build and run tests/Lint using local Docker; do not trigger remote CI. RC1 owner functional approval recorded on 2026-12-30; RC2 remains pending APK validation. No release or merge until approval.


## LUMEN RC3 — viewer, video and wallpaper (pending device validation)
RC2 accepted by owner on 2026-12-30 (14/14 checklist) and integrated via fast-forward. Test photo open/close and return to prior scroll, swipe next/previous, pinch and double-tap zoom, upward info swipe at base zoom and info button, orientation, Android back, GIF/WebP, reduced motion, insets. Test video play/pause, seek +/-10 s, existing double-tap/hold gestures, mute, rotation preserving position and playback intent, swipe-up information vs button, audio release on close/background. Wallpaper: public JPEG/PNG, static WebP, portrait/landscape and large image, preview/cancel, explicit choice of home/lock/both, actual result on launcher and lock, original unchanged, no option in vault/video/animated image; denied wallpaper policy and access revocation, background during preview, ES/EN and four themes. Crop is centered and approximate; OEM can adjust. Verify manifest SET_WALLPAPER only new permission and exact APK allowlist. Build local Docker, record evidence; no remote CI. Device results not available yet.


## LUMEN RC3.1 — manual wallpaper framing (pending device acceptance)
Check full-screen layout, LUMEN light/dark/AMOLED/system, portrait/landscape/tablet, narrow and 200% text, ES/EN. Confirm destination selection, apply disabled before selection, pinch and drag in both axes, 100–500% slider and +/- buttons, directional nudges, reset, edge clamps (no empty pixels), preview vs installed wallpaper, three destinations, cancellation and unchanged source. Verify large and tiny images, failed decode, permission revocation, background/rotation discards unconfirmed framing, system policy rejection, no private/animated media. Run WallpaperCropTest in local Docker build (center crop, focal zoom, bounds, invalid inputs, extreme aspect and 500 cases). OEM may adapt the displayed crop. No new permission/dependency/version or remote CI.

## LUMEN RC3.2 — touch-first wallpaper framing
Supersedes visible zoom slider and directional button checks in RC3.1. Test one-finger drag, pinch zoom in/out, moving both fingers while pinching, lifting one finger then continuing drag without jumps, boundaries, reset, preview size and applied crop for all three destinations. No visible zoom or arrow controls. Check TalkBack custom framing actions, narrow/large text, landscape, original intact and cancel. Local Docker only; device checks pending.

## LUMEN RC4 — photo editor and navigation gesture (pending device validation)
Owner reports RC3.2 working after fix 64a6694; main fast-forward. RC4: swipe up on photo must not launch inspector; tap info still works, Android gesture navigation and horizontal/pinch gestures unchanged. Video gesture unchanged. Test expanded canvas toggle without losing edits, responsive panel portrait/landscape/tablet, long tools scroll, crop/rotate/flip/presets/adjustments/curves, histogram, compare full original then return to edited result including crop, advanced render and values, JPEG/PNG export as copy, cancellation/error/OOM with original unchanged; 100/150/200% fonts and ES/EN. History undo/redo not implemented. Local Docker only, no independent device results.


## LUMEN RC4.1 — single RC4 + neural enhancement deliverable
Run existing local Docker command; model digest checked, host NeuralModelSmoke must pass, exact native/model/permission APK verifier. On ARM64 test Resolution tab; center sample compare/pinch/pan, enable/disable/reset, preserve edits, export JPEG/PNG 800x600 -> 1600x1200, source hash unchanged, airplane mode, cancel, failure/alpha/large/low RAM, seams and odd dimensions. Compare output to equal-size conventional interpolation on real/licensed downsampled references; record visual quality, latency and peak RAM. ARM32 gallery still intended to work, neural action disabled; both require device validation. Existing RC4 gesture and editor checklist also applies. Host smoke is not proof of quality or Android performance. No CI or public release; weights rights pending. Tests not executed in assistant environment.


## RC4.2 — crop and large-image super-resolution
Verify no crop move/scale buttons; move crop frame by drag and resize by corners, ratios and preview intact; TalkBack custom actions. Open Resolution for a full-size 4000×3000 photo without recropping; test actual sample, rotation/EXIF, edited crop/color/spatial adjustments. Save PNG 8000×6000 (48 MP), no hidden resize, verify visual tile boundaries and original hash; test JPEG <=8 MP, JPEG large-image guidance, 24 MP/8192 source cap, actual OOM, cancellation, low storage and no pending visible copies. PNG host test passed with 64 MB Java heap including synthetic 48 MP stream (not real model inference). Android/Docker build and device tests pending; measure latency and RAM before considering larger limits.


## RC4.3 — Crop zoom and background export
Crop: pinch 1x–5x and two-finger pan, lift one finger, drag handles at high zoom, zoom out and compare exact saved crop, portrait/landscape and TalkBack. Exact repository CropViewport.java and CropViewportTest.java hashes matched local javac test (passed). Export: launch 2x PNG, lock screen at mid-progress for several minutes, unlock, minimize and return, rotate/recreate, open another app; verify progress continues and original remains unchanged, exact dimensions, one copy. Repeat normal JPEG/PNG, grant/deny notifications, inspect gallery menu and cancel, cancel via notification, prevent second simultaneous export, revoke source access/change source, low storage/RAM, timeout, screen-off on OEM with battery restrictions. Notification must not reveal filenames/images. Test Android 10/13/14/15+, inspect foreground-service type and release wakelock after completion/cancel. Force stop, reboot or process kill not resumable; pending unpublished rows may remain until MediaStore expiration. Verify strict permission allowlist; no network. Local Docker/device tests pending.


## RC4.4 — Fluid Experience
All six requested behaviors included in one branch. Test cold/warm start and first thumbnail, 1k/10k catalog, mosaic scroll and thumbnail retry, opening/closing visible tiles in portrait/landscape, offscreen return fade, fast/slow horizontal swipes, interrupted swipe, boundaries, consecutive pages, pinch/double tap, GIF/WebP and reduced motion. Prefetch capped at four neighbor previews and adaptive LRU; no guarantee of zero blank frames if a source cannot decode. Test confirmed trash/deletion in viewer (next/previous/last), cancelled system consent, gallery position, favorites and filtered albums, MediaStore mutation/permission revocation, no stale/deleted thumbnails. Restore after consent is a validated recensus/reopen, not an uninterrupted animation; existing catalog refresh may still temporarily show loading. Measure frame pacing/jank, first thumbnail, input-to-motion and memory on same device before/after; no FPS or startup claims until measured. FluidPaging.java and FluidPagingTest.java exact repository blobs matched local javac test (passed: threshold, direction, velocity, resistance, settle). Added to Docker. Full APK build, device animation and performance tests pending. Existing RC4.3 editor/background export regression tests still apply.


## RC4.5 — private Fluid Experience
Owner confirmed RC4.4 functional. Test PIN/biometric unlock and cold/warm private thumbnails, fast scrolling, entry/back from visible tile and offscreen fade, slow/fast/cancelled swipes, first/last, zoom/double tap, GIF/WebP, private videos and legacy encrypted images. Confirm single deletion inside private viewer, next/previous/last, cancelled confirmation, failed delete (remain on original only if verified live), counter and anchored mosaic under search/filter/sort. Multi-select delete/recover/rename remain unchanged. Lock/minimize during prefetch, full decode, entrance/exit and delete; no delayed publication after epoch change, no thumbnails in public cache, FLAG_SECURE remains active. Verify worker/bitmap cache disposal, no background private export and no new permissions. Pure Java VaultPagingTest executed on local JVM with exact repository blobs (11 assertions, passed): successor, previous, empty, missing/failed delete, stable anchor. Added to local Docker pipeline. Actual Android compilation and device/frame pacing tests pending; RC4.4 approval is functional only, not measured FPS certification.


## RC5 — vault, trash and cleaner
Owner confirmed RC4.5 functional and authorized merge; main exact 81388b4. Test PIN on Android 10, fingerprint/device credential where supported, immediate lock from toolbar, background/lock during pending decode and file transfer, cancellation and no private leakage. Select/drag/select-all 201 private items: max 100, confirm actual count/size before irreversible deletion; cancel confirmation and verify unchanged. Trash: storage summary, expiry order and anchored refresh; 201 trashed items with separate explicit 100/100/1 requests, cancellation of each app/Android confirmation and no implicit continuation. Cleaner: use 201 actual identical copies on disposable test data, favorite protections, retain one verified readable-byte sibling per group, max 100 selected, manual deselection, group text counts, file size changes, stale metadata, cancel scan and verify then restart, no late consent on cancel, scroll on large lists. StorageBatch.java, StorageBatchTest.java and CleanerRules.java exact repository blob hashes matched local JVM; 14 assertions passed on 201 synthetic IDs including 100 cap, favorites and successive batches. This is selection logic only, not actual MediaStore/Android or 201 file hashing validation. Added to existing local Docker pipeline. Android compilation, screenshots, accessibility and real data regression pending; do not test irreversible operations on valuable originals.


## RC6 — settings and personalization
Owner approved RC5; main exact 30c428c. Check all four themes and ES/EN/system language, start section, auto/bottom navigation, independent public/vault density 2–6 and featured toggle. Abstract preview: phone/wide simulation, selected layout, public/vault separate; no media displayed. Verify unsaved state, explicit discard, back/cancel and recreation, save and restart, no draft silently applied, no unconfirmed import changes. Wide settings layout at 720dp / fontScale <=1.3; check portrait, landscape, tablet and larger text. Export saved (not draft), valid import review with localized old/new values, no changes case, draft replacement warning, reject unknown/duplicate/missing keys, malformed/oversized JSON, wrong types and invalid values; actual Android parser tests pending. Cache: evict shared public RAM thumbnails without deleting DB; rebuild public index independently, verify photos/videos, private files, favorites and preferences remain unchanged; public previews may reload and index regenerate. Privacy toggle remains independently confirmed. LocalPreferenceRules.java (4aee2419), test (547c2ab9), LumenCustomization.java (017e2f54) and LumenLanguage.java (dfe153a2) exact Git blob hashes verified against local JVM sources; javac + LocalPreferenceRulesTest passed including deterministic diff and excluded destructive preference. Full Android/Docker build and device validation pending.


## RC7 — inclusive experience
Owner confirmed RC6; main exact f3952dc. Test public/private viewers with TalkBack custom actions, neighbor boundaries, zoom and reset, control visibility, animation-disabled system setting, keyboard Page Up/Page Down/+/-/0 while viewer focused and D-pad/Tab focus across buttons. Ensure lock cancels private viewer and no stale data. Test portrait/landscape phone/tablet, 100/150/200% fonts, gallery summary, selection, vault header, video title, editor tools and settings; no inaccessible or clipped actions, sufficient touch targets and scroll. ES/EN including new destructive review and accessibility labels; audit remaining legacy hardcoded strings. Check actual screen contrast/focus in all themes, including photos and video overlays. AccessibleLayout.java blob 41f430f418e263f0203d2e6dff68cae08d13af78 and AccessibleLayoutTest.java blob deadbc7382376ce98e5410c88b283d461470ef9c matched local sources; javac and Java passed 12 assertions for font scales, headings/tabs, editor panel size and wide settings rule. This is a logic test, not a rendered layout or assistive technology certification. New resource references verified in both locales and test wired into local Docker. Android build and device validation pending; no certification score assigned.


## RC8 — final candidate acceptance
Owner approved RC7; main exact 989fba7. Follow [RC8-FINAL-CANDIDATE.md](RC8-FINAL-CANDIDATE.md) for the actual device, participant and evidence protocol. New Docker unit test test_rc8_evidence.py passed 9/9 locally on exact repo blobs (synthetic, not device proof). Build exports candidate provenance, APK SHA-256, signature, alignment, permissions, verification and blank ledger; failure preserves available Gradle/Lint diagnostics without replacing successful APK. No score or release claim until actual evidence is reviewed. Keep all reports private/anonymized. Existing release guard remains.
