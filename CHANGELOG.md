# Changelog

## v1.0.0 — LUMEN Official Release (candidata)

- RC8.3 integrada en main por aprobación del propietario; Rust reutiliza instantáneas, claves de búsqueda y ordenamientos; benchmark avanzado separado.
- Versión 1.0.0 / 75. Modo público firmado sin pesos neuronales pendientes de licencia, con aviso explícito en editor; compilación debug privada conserva el modelo.
- Candidata de distribución local con auditoría OSV, Lint release, firma persistente, verificación de permisos/ABI/modelo ausente y SHA-256. No se ha generado ni publicado el APK firmado todavía.
- Pendientes revisión de historial/avisos de terceros, validación del APK firmado y publicación manual. No se declara calificación 9.5 certificada.


## 0.9.0 — Performance & Security (internal closure)

- Consolidate RC1–RC6.2, versionCode 74. RC6.1 supplied OSV scan: 192 coordinates, zero matches; Lint 0 errors/57 warnings. RC6.2 license evidence reviewed, distribution notices not yet cleared.
- Preserve app-private vault storage without per-file encryption, per owner decision. No migration.
- Internal closure, final Docker build/upgrade and device matrix pending. UX/UI audit and prototype before 1.0.0, followed by approved native implementation, distribution signing and third-party notices. No public release/tag or remote CI.

## 0.9.0 RC6.2 — License Evidence (pending local build)

- Record verified RC6.1 audit: 192 components, zero OSV matches, Lint 0 errors and 57 warnings.
- Collect upstream license/notice texts from exact resolved artifacts and Cargo source trees, with evidence index and explicit review status. No dependency or runtime behavior changes; no remote CI.

## 0.9.0 RC6.1 — Dependency Follow-up (pending local validation)

- RC6 reports confirm previous advisory matches removed; one new build-only Commons Lang advisory remains. Pin Commons Lang 3.18.0 and check resolved version.
- 192 components audited; 36 missing explicit license declarations still require notice review. No RC6 Lint report supplied. No application permission or vault format changes.

## 0.9.0 RC6 — Final Fixes & Dependency Remediation (pending local validation)

- Review RC5 OSV, dependency and license reports: 192 components, 14 affected versions, 53 unique advisory IDs, 36 absent explicit license declarations; Lint 0 errors/77 warnings.
- Upgrade Guava runtime/build and targeted Gradle build-only dependency families; verify actual selected versions. Re-scan required; no claim of zero advisories yet.
- Fix Cleaner plural grammar and neutral multi-count labels, RTL margin, API branch and bundle language split configuration. No vault format changes or remote CI.

## 0.9.0 RC5 — Compatibility & Accessibility (pending local validation)

- Add non-gesture crop movement and centered scaling with accessibility announcements, geometry regression cases and accessible wrapping headings.
- Localize selected gallery/vault labels and date formatting; retain stored paths and preferences. Touch completion for crop/curve controls.
- Owner explicitly opted against per-file vault encryption or migration; retain existing protections and disclose limits. RC4 reports still pending review. No permissions/dependency changes or remote CI.

## 0.9.0 RC4 — Dependency & License Audit (pending local inventory)

- Add resolved Gradle runtime/build component inventory, artifact SHA-256, POM license evidence, Cargo metadata inventory, license CSV, Debian package list and optional OSV query with explicit incomplete status.
- Local Docker build retains reports; tests cover OSV response handling, pagination and failure. No runtime dependencies or permission changes; no automatic version upgrades or remote CI.

## 0.9.0 RC3 — Privacy & Security (pending validation)

- Explicit backup and device-transfer exclusions; secure media inspection, photo editor and cleaner confirmation windows.
- Strict bounded streaming JSON preferences import; reject duplicate fields, unknown keys, wrong primitive types, nesting and trailing content.
- Check durable vault counter reset and biometric wrapping removal; preserve existing record formats. Adopt AndroidX ExifInterface 1.4.2 in read and export paths.
- Record RC2 measurements and review scope/limits in SECURITY.md. No new permissions, no media migration, no remote CI; dependency and Android runtime verification pending.

## 0.9.0 RC2 — Performance Optimization (pending local comparison)

- Reduce temporary key/cover allocations in Rust catalog and borrowed-URI index reconciliation; preserve validation and order.
- Reuse crop geometry and histogram objects; compute histogram maximum on update; skip inactive neighborhood kernels and reduce row buffers to active radius.
- RC1 supplied host baseline and Lint 0 errors/92 warnings. No speedup claimed pending comparable benchmark and device validation. No permissions/dependency changes or remote CI.

## 0.9.0 RC1 — Performance Baseline (pending local execution)

- Add deterministic mixed-volume 1k/10k catalog regression fixtures and isolated release-mode measurements of parse/catalog, search, sort, header, pages and index reconciliation.
- Emit median/max microseconds, JSON size and optional host process peak RSS; retain CSV, raw benchmark output and available Lint text report in local Docker artifacts.
- Device benchmark protocol and audit gates documented. No performance improvement claimed, no new dependency or remote CI.

## 0.8.0 — LUMEN Local Experience (internal development closure)

- Integrates unified RC1: centralized settings, authorized storage statistics, disposable public cache management and seven-field portable JSON preferences.
- User authorized closure after WrongConstant lint fix on 2026-12-29. Final versionName 0.8.0, versionCode 65. Final local Docker build/upgrade smoke test pending; detailed acceptance and warning report not supplied.
- No new permissions/dependencies, no vault data or destructive settings in backup, no remote CI. Next: v0.9.0 Performance & Security. No public release/tag.


## 0.8.0 RC1 — LUMEN Local Experience (unified delivery; user authorized closure)

- Central native settings screen with appearance/navigation, private grid density, public trash policy and Android app permissions shortcut.
- Fresh authorized public media storage statistics, internal volume availability and disposable public index/reusable thumbnail cache management.
- Local document-picker JSON export/import of seven saved preferences with strict schema and bounds, review and explicit application. No vault data, favorites, permissions or destructive settings in backup.
- No additional permission, dependency or remote CI. Local JVM and Android validation pending.

## 0.7.0 — LUMEN Gallery Cleaner (internal development closure)

- Integrates unified RC1 and RC1.1: readable-byte SHA-256 duplicate detection and grouping, large-file thresholds, explicit manual and bulk selection, favorite protection during bulk selection, retained-member verification and Android trash/delete consent.
- User authorized integration and closure on 2026-12-29. Final versionName 0.7.0, versionCode 63; final local Docker build and upgrade smoke test pending. Detailed device test logs and benchmarks not supplied.
- No automatic deletion, private vault access, new permissions, dependencies or remote CI. Android 10 analysis only. Maximum 100 selected files per operation; fresh scan for subsequent batches.
- Next: v0.8.0 Local Experience. No public release or tag.


## 0.7.0 RC1.1 — Bulk Duplicate Selection (user authorized merge and closure)

- Explicit bulk selection of up to 100 additional copies, preserving all favorites or earliest catalog addition per group. Show eligible and remaining counts; confirm replacement of any existing selection.
- Preserve manual review, keep-one guard, rehash and Android consent. Reopen and rescan for next batch. No automatic deletion. User reported other RC1 functionality validated.

## 0.7.0 RC1 — LUMEN Gallery Cleaner (unified delivery; user reported functionality validated)

- On-demand full authorized public library scan: size buckets, streaming SHA-256 and readable-byte duplicate groups, large-file thresholds and review thumbnails.
- Explicit bounded selection, retain one detected duplicate group member, revalidate selected and retained identities/hashes before Android trash/delete request. Android 10 read-only. No automatic deletion, new permissions or remote CI.
- In-memory results, cancellation on invalidation, localized LUMEN UI and JVM rules tests. Full functional/device validation pending.

## 0.6.0 — LUMEN Photo Tools (internal development closure)

- Integrates RC1–RC4.3: photo transform and crop, EXIF and WhatsApp-aware metadata inspector for photos/videos, non-destructive JPEG/PNG export, visual polish, global color presets and advanced tonal/detail tools, curves and sampled histogram.
- User authorized RC4.3 merge and closure on 2026-12-29. Final versionName 0.6.0, versionCode 60; final local Docker build and upgrade smoke test pending. No detailed RC4.3 acceptance log supplied.
- Source originals remain untouched by editing; no new network permission, dependencies or remote CI.
- Deferred: manual/batch date correction, performance/device matrix, accessibility, pixel-level preview/export comparisons. Next: v0.7 Gallery Cleaner. No public release/tag.


## 0.6.0 RC4.3 — Advanced Photo Studio (user authorized merge; detailed validation pending)

- Add separate tonal ranges, sharpening, texture, clarity, vignette, luminance noise reduction, RGB and per-channel curves, sampled luminance/RGB histogram.
- Debounced asynchronous bounded preview, shared full-resolution export processing, immutable render snapshots and row-window processing.
- Five fixed curve points per channel with accessible sliders; no source writes or new dependencies. RC4.2 merged per user confirmation; local tests and visual/performance acceptance pending.

## 0.6.0 RC4.2 — Photo Color (user approved merge)

- Eight color presets plus Original, thumbnail choices and adjustable intensity; seven manual color controls, comparison and reset.
- Shared color matrix in preview and export, preserve alpha and original files. No new permissions or dependencies. Local JVM tests added; Android validation pending.

## 0.6.0 RC4.1 — Photo Editor Visual Polish (integrated with RC4.2)

- Reorganize photo editing into three tool sections, LUMEN-styled buttons and icons, persistent primary save action and consolidated export dialog.
- Keep crop/transform/metadata/export behavior and local storage unchanged. RC4 user reported working; visual regression pending.

## 0.6.0 RC4 — Save Edited Copy (user reported working after compile fix)

- Explicit full-resolution JPEG/PNG crop and transform export to new pending MediaStore image; bounded memory, no silent downsampling.
- JPEG camera/date allowlist or strip; PNG strips source metadata. Verify encoded bounds, MIME, JPEG tags and source identity before publication. Cancel and clean pending rows where possible.
- Date recovery deferred; RC3/RC3.1 included. Local JVM geometry test; no remote CI.

## 0.6.0 RC3.1 — LUMEN Metadata Recovery (integrated with RC4.2; separate checklist not supplied)

- Read public media metadata on demand from photo/video viewer information action, with fresh MediaStore identity, image header/EXIF and video container/track metadata.
- Detect WhatsApp filename/path evidence and inferred calendar day without inventing capture/message time. Separate indexed, added, modified and embedded dates. No chat access, GPS values, file writes or date changes.
- ES/EN resources and JVM WhatsApp name/date tests. Based on RC3, not merged yet; RC4 export pending.

## 0.6.0 RC3 — LUMEN EXIF Manager (integrated with RC4.2; separate checklist not supplied)

- Read available EXIF in editor asynchronously from normal authorized provider stream; no coordinate display, require-original or new permissions.
- Add per-session future-copy metadata policy: strip source metadata by default or allowlisted camera/date tags, never GPS or stale orientation. No actual export or metadata writes yet.
- ES/EN resources, JVM policy test and lifecycle cleanup. No new dependency or remote CI.

## 0.6.0 RC2 — LUMEN Photo Crop (integrated on user authorization)

- Add draggable crop frame/corners, free and six fixed aspect options, rule-of-thirds overlay and cropped preview using the bounded viewer bitmap.
- Preserve selected region through rotations/flips, reset all, scrollable controls and landscape split; no file writes.
- Add JVM normalized crop tests and ES/EN labels. No new dependencies, permissions or remote CI.

## 0.6.0 RC1 — LUMEN Photo Transform (user reported working and merged)

- Preview-only public static photo editor with exact 90-degree rotation, horizontal/vertical flips and reset, using existing bounded bitmap and display matrix.
- No writes or export yet; discard on close/access loss, leave animated media and vault unchanged. ES/EN labels and JVM transform tests. No remote CI.
- v0.5 RC3/RC3.1 merged by user request; remaining translation and accessibility verification not closed.

## 0.5.0 RC3.1 — LUMEN Viewer Favorites (pending validation)

- Add one-tap favorite toggles to public photo and video viewers, synchronized with existing overflow action and local organization identity.
- Keep the viewer open and refresh the authorized in-memory catalog on dismissal; no MediaStore write or scan initiated by the toggle. No private vault integration.
- ES/EN accessible action labels and feedback. RC3 translation/accessibility completion remains pending.

## 0.5.0 RC3 — LUMEN Accessibility (first delivery; pending validation)

- Add local Spanish/English/device language selection and paired Android string resources for core UI, filters and viewers; keep internal filter and metadata values stable.
- Add semantic headings, focusable icon controls, labeled spinners and flexible navigation height. Add JVM language policy test.
- Translation of remaining operations/errors and full TalkBack/font scale/keyboard validation remain open before final closure.

## 0.5.0 RC2 — LUMEN Customization (pending validation)

- Replace theme-only menu with local appearance dialog: theme, initial section, auto/bottom navigation, public mosaic density and featured photo.
- Adaptive rail and wider mosaic for landscape/tablet-sized windows; keep vault density independent and preserve Activity state.
- Add pure JVM layout/preference tests to Docker. No permissions, dependencies, media operations or CI changes.

## 0.5.0 RC1 — LUMEN Visual System (pending validation)

- Consolidate palette and native controls across public gallery, authenticated vault, trash and immersive viewers; selected navigation and empty Favorites state.
- Unify emphasized video playback action in both public/private players; preserve gestures and authorization.
- Add JVM palette/contrast checks to local Docker. No domain, permission, storage, dependency or CI changes. Final v0.4.0 build was not separately reported; RC1 includes its internal closure commit.

## 0.4.0 — Smart Organization (internal closure; final build pending)

- Persistent local SQLite metadata index, Rust incremental reconciliation and current MediaStore authorization checks.
- Local favorites, pinned albums, advanced search by text, album, type, date, size and MIME format.
- Revalidated process snapshot/thumbnail reuse and demand-driven Rust/JNI pages (128 items, four decoded pages per query), preserving global navigation and selection.
- RC4 user-reported working and merged to main; final versionName 0.4.0, versionCode 47. Final local Docker build and upgrade smoke test pending; no tag, public release or remote CI.
- Limits: initial scan after process death, full Rust query results and raw input metadata still in memory, SQL-side pagination and measured large-library performance pending.

## 0.4.0 RC4 — LUMEN Catalog Pagination (pending validation)

- Keep sorted query results in Rust; transfer compact navigation index and albums, retrieve full media rows in pages of 128 through JNI, with up to four decoded pages per result.
- Preserve global selection, photo viewer count/navigation, month mosaic, filters and verified snapshot reuse. Release native query handles when the final Java owner is collected.
- Add three Rust page/header tests. No new permissions, dependencies or CI. SQL-side querying and measured performance remain separate work.

## 0.4.0 RC3.2 — LUMEN Resume Stability (pending validation)

- Bind bounded public thumbnail cache to the verified in-process snapshot rather than Activity lifetime; never attach it before current authorization and exact live census.
- Permit reuse across unrelated MediaStore global generation changes with identical visible URI/generations and stable scan epoch; retry transient provider races without discarding SQLite.
- Memoize up to two bounded filtered results per snapshot, add reason/cache diagnostics. Cold process startup remains a separate path; no benchmark claimed, no CI.

## 0.4.0 RC3.1 — LUMEN Format Search (pending validation)

- Add 17 predefined MIME format groups to advanced search, combine with existing filters; no extension-only guesses.
- Add two Rust regression tests for exact MIME/aliases and combined filters. No dependency, permission, vault changes or CI.

## 0.4.0 RC3 — LUMEN Advanced Search (pending validation)

- Combine local text, media type, date presets and file-size ranges in Rust; apply to public photos, album contents and favorites.
- Add native advanced filter dialog, active indicator, clear actions and rotation state. Preserve album totals and default catalog fast path for unfiltered views.
- Add three Rust regression tests for bounds, unknown metadata and combined favorites/album filters. No new permissions, dependencies or CI.

## 0.4.0 RC2.2 — LUMEN Gallery Resume (pending validation)

- Reuse an in-process catalog snapshot only after a fresh authorized URI/generation census and matching provider epoch. Skip redundant SQLite/JSON/JNI work on unchanged warm re-entry; avoid empty index transactions.
- Memoize the unfiltered recent catalog and album list; use them immediately when switching between those tabs instead of showing a blocking refresh screen. Other queries still use Rust.
- Retain bounded public thumbnails within the same activity only for a freshly verified identical snapshot; clear on changed/partial access and cancel/hide all visible media on pause. No disk bitmap cache, new permissions or CI.

## 0.4.0 RC2.1 — LUMEN Gallery Speed & Pin (pending validation)

- Replace diamond album marker with a native vector pushpin; retain heart favorites and pinned-first ordering.
- Reduce repeated index permission checks within a single scan (32 ms maximum interval, cancellation per row and fresh authorization at transaction/publication boundaries). Use three bounded thumbnail workers and share 240 px cache keys across layouts in the same scan.
- Log first thumbnail bitmap delivery separately from first UI frame. No timing or phone acceptance claimed; no new permission, dependency, persistent thumbnail cache or CI.

## 0.4.0 RC2 — LUMEN Favorites & Startup (pending validation)

- Add public favorites tab, viewer and batch bookmarks, heart marker, pinned albums and persistent local preferences.
- Add branded launch theme and visible loading/empty/error states. No artificial delay or stale cached media display.
- Extend catalog identity with date_added; invalidate older index payload once. Two Rust tests added; device/build pending. No new dependency, permission or CI.

## 0.4.0 RC1 — LUMEN Smart Index (pending validation)

- Add disposable private SQLite public metadata index with Rust generation-based reuse planner and fresh authorized census.
- Reconcile changed/removed rows transactionally, provider epoch checks, bounded fetches and paged SQLite reads; fallback to normal scan for limited access, API29 and failures.
- Retain existing UI and vault. UI pagination and performance measurements pending. No new dependencies, permissions or CI.

## 0.3.0 — LUMEN File Management & Privacy (internal closure; final build pending)

- Consolidate the RC4 source baseline, preserving selection/share, public media operations, local vault, optional public recycle bin, and shared video gestures.
- RC4 user reports readiness to continue; detailed acceptance logs and checklist not supplied. Final versionCode 38 upgrade smoke test and platform fault/device coverage remain open.
- Declare the already locked serde_json dependency for host tests as well as Android. No new runtime dependency, permission, workflow or public release.
- Next planned development: v0.4.0 RC1 Smart Index.

## 0.3.0 RC4 — LUMEN File Safety (pending validation)

- Preserve public identity metadata through Rust and revalidate before mutations and original removal.
- Sync private record directories before authorizing removal; preserve uncertain published copies and interrupted records.
- Add local identity test and mosaic test to Docker gate. Device/fault tests pending; no CI.

## 0.3.0 RC3.4.2 — LUMEN Recycle Bin Settings (pending validation)

- Move public trash toggle inside the trash screen, keeping only one trash entry in the main menu.
- Preserve saved preference, disabling confirmation and all existing file operations. No CI.

## 0.3.0 RC3.4.1 — LUMEN Optional Recycle Bin (pending validation)

- Add persistent public trash setting, enabled by default. Disable to permanently delete newly selected files via Android consent and explicit confirmation.
- Keep previously trashed files accessible, no automatic emptying or vault changes. Android 11+; no new dependencies, permissions or CI.

## 0.3.0 RC3.4 — LUMEN Recycle Bin Management (pending validation)

- Add public system trash view, expiration details, individual and batch restoration and permanent deletion, empty visible trash, shared drag selection.
- Android 11+ platform consent, accessible rows only, no private vault changes or added permissions. RC3.3.1 reported working.

## 0.3.0 RC3.3.1 — Left-side video gestures (pending validation)

- Move +10s double tap, temporary 2× hold and feedback to the physical left half in the shared player. Keep forward seek and existing playback controls.
- RC3.3 accepted 8/8 by user. No remote CI.

## 0.3.0 RC3.3 — LUMEN Video Gestures (pending validation)

- Shared video player: right-half double tap seeks forward ten seconds; right-side hold temporarily plays at 2× with feedback and restores previous speed on release/cancellation.
- Keep single-tap controls and seek bar; preserve local/private authorization and lifecycle. No permissions, dependencies or CI.

## 0.3.0 RC3.2 — LUMEN Vault Thumbnail Cache (pending validation)

- Adaptive memory cache, shared-size private thumbnails, two bounded workers, deduplicated/cancelled requests and small idle prefetch.
- Encrypted bounded private thumbnail cache reused across sessions; delete cache on record retirement and clear decoded bitmaps on lock. Original media unchanged.

## 0.3.0 RC3.1 — LUMEN Quick Delete (pending validation)

- Add delete shortcuts beside share (public selection) and select all (private selection), preserving existing confirmation and operation behavior.
- RC3 user reports functionality in order. No new permissions or dependencies.

## 0.3.0 RC3 — LUMEN Selection & Delete (pending validation)

- Public single/batch trash; shared drag engine and private multi-selection.
- Private rename, batch copy/move outside, single/batch definitive deletion with confirmation. Preserve original extension and verify transfers. Android 11+ public trash; private delete is not a public trash operation. No CI.

## 0.3.0 RC2.5.3 — LUMEN Quick Unlock (pending validation)

- Automatically request configured strong biometric authentication once per fresh vault entry, after foreground and window focus.
- Preserve manual PIN/phone authentication and lock lifecycle; never loop on cancellation or error. No storage changes, new permissions or remote CI.

## 0.3.0 RC2.5.2 — LUMEN Vault UI Match (pending validation)

- Match public gallery header, summary, search and filter; shared variable-size mosaic and monthly grouping by private incorporation date.
- Private focal pinch animation, independent density, sorting, light/dark/AMOLED and landscape. Preserve access screen, previews and file operations. No CI.

## 0.3.0 RC2.5.1 — LUMEN Vault UX Polish (pending validation)

- Redesigned responsive lock screen, inline PIN feedback and authentication options.
- Compact private gallery, theme-aware search/filter, cleaner mosaic, persisted density and empty/loading states.
- Immersive photo viewer, smoother controls and shared private video player polish. No storage or permission changes; RC2.5 full checklist pending.

## 0.3.0 RC2.5 — LUMEN Private Experience (pending validation)

- Verified move to and from private album; original-byte checks and Android consent before public source removal.
- Private LUMEN mosaic, search, filters, theme, density, zoom/swipe and animation; reuse video player and controls.
- RC2.4 accepted 13/13 including 2 GB media. Legacy entries preserved, no new permissions or CI.

## 0.3.0 RC2.4 — LUMEN Private Album & Recovery (user accepted 13/13)

- New app-private media without additional content encryption, legacy encrypted records preserved.
- Streaming import and recovery with SHA-256, no artificial 24 MiB cap on new media, private file video playback. 2 GB target pending device test.
- Recovery copies to existing/new compatible primary-storage album; sources preserved. Real move deferred to RC2.5. No new permissions or CI.
- RC2.3.1 authentication accepted 7/7.

## 0.3.0 RC2.3.1 — LUMEN Vault biometric fix (user accepted 7/7)

- Explicit Android 11 API guard; distinct strong biometric and device credential prompts.
- Defer authenticated cipher data until authentication and display unlocked contents only while resumed; wipe on stop.
- Show diagnostic errors, preserve PIN and encrypted records. No CI.

## 0.3.0 RC2.3 — LUMEN Vault (experimental, pending validation)

- Private encrypted copy storage, separate PIN and optional Android biometric/device credential authentication.
- Locked private list, image/video preview from memory, secure window and lifecycle lock. 24 MiB/file; originals preserved and visible.
- Recovery and true move deferred to RC2.4. RC2.2 accepted 16/16. Main only; no remote CI.

## 0.3.0 RC2.2 — LUMEN File Management (user accepted 16/16)

- Rename, copy and move from photo/video viewer and selection.
- Existing compatible album picker or new album; same-volume moves via MediaStore path update, batch authorization, no source deletion.
- Copy verification retained, progress and partial results. Android 10 retains copy/rename. RC2.1 acceptance pending. Main only, no CI.

## 0.3.0 RC2.1 — LUMEN Media Access (pending validation)

- Optional Android 12+ advanced media management setup, with explicit embedded metadata permission and system special-access settings.
- Rename directly when writable; request system write grant otherwise. Remove duplicate app confirmation. No broad storage or live location.
- RC2 accepted 15/15; move deferred to RC2.2. Main only, local Docker.

## 0.3.0 RC2 — LUMEN File Operations (user accepted 15/15)

- Single-file rename with preserved extension, explicit confirmation and Android write consent.
- Batch copy into named album on primary storage; unique new names, pending rows, streaming SHA-256 readback and cancel/partial result.
- Originals unchanged during copy; no move/delete source or new permissions. RC1.1 accepted 12/12. Main only, local Docker.

## 0.3.0 RC1.1 — LUMEN Selection Experience (user accepted 12/12)

- Keep rendered thumbnails behind translucent native share chooser; suspend tasks, clear on stop, revalidate on return.
- Drag to add photos/videos in selection mode, edge auto-scroll, standard share icon.
- RC1 user confirmed selection and chooser display; full checklist pending. No new dependencies, permissions or CI.

## 0.3.0 RC1 — LUMEN Selection & Share (pending validation)

- Contextual single/batch selection on timeline and album contents, count, select all and cancel.
- Native share using content URIs, temporary read grants, mixed media support, 100-item send limit without silent truncation, photo viewer share.
- Selection cleared on catalog invalidation or background; no source changes or new permissions/dependencies.
- Main only, local Docker; 0.2.0 final smoke test not separately reported.

## 0.2.0 — Media Experience (internal closure; final build pending)

- Chronological LUMEN mosaic inspired by Xperia, five persisted density levels and animated pinch reflow.
- Immersive photo viewer with read-only metadata, focal zoom, double tap, pan, slide navigation and authorized rotation restore.
- Direct all/images/videos filter; integrated local Media3 video player with playback controls and paused rotation restore.
- Native GIF and animated WebP playback, pause/resume and bounded preview dimensions.
- All seven stages functionally accepted on user's device (RC1 animation issue corrected in RC1.1). Final version metadata only; upgrade/build pending. Main only, no remote CI or public release.
- Next: 0.3.0 File Management, starting with selection and native sharing.

## 0.2.0 RC4 — LUMEN Animated Media (user accepted 13/13)

- Native GIF and animated WebP decoding, loop and pause/resume in the existing photo viewer.
- Bounded preview dimensions, read-only metadata, static fallback and stop animation on page change or dismissal.
- RC3 accepted 13/13; no new permissions/dependencies or remote CI.

## 0.2.0 RC3 — LUMEN Video Player (user accepted 13/13)

- Embedded Media3 1.6.1 video playback restricted to local authorized content URIs.
- Immersive controls, seek, 10-second skips, mute, error states, release on close/background and paused rotation restore.
- RC2.1 accepted 8/8. Integrated on main, no network permissions or CI.

## 0.2.0 RC2.1 — LUMEN Slide & Filter (user accepted 8/8)

- Animate both previous and next photographs across the viewport; keep current image until decode finishes.
- Visible media type selector (all/images/videos), shared Rust filter for timeline and album contents.
- RC2 accepted 13/13; changes integrated directly on main; no remote CI.

## 0.2.0 RC2 — LUMEN Gesture Experience (user accepted 13/13)

- Focal photo zoom, double tap, bounded pan, horizontal photo navigation and position indicator.
- Restore authorized photo after activity recreation; cancel obsolete decodes and suppress stale results.
- No new dependencies or permissions. RC1.2 accepted 11/11.

## 0.2.0 RC1.2 — LUMEN Photo Viewer (user accepted 11/11)

- Immersive photo viewer, hide/show controls, read-only file details, loading/error states and bounded decode.
- RC1.1 accepted 8/8; timeline and gesture implementation unchanged.
- Viewer gestures, rotation continuity and integrated video remain later RCs.

## 0.2.0 RC1.1 — LUMEN Fluid Motion (user accepted 8/8)

- Live pinch preview and animated tile positions/scales, thumbnail fallback, smooth settling.
- RC1 user acceptance 11/12; pinch animation resolved in RC1.1. Viewer moved to RC1.2.

## 0.2.0 RC1 — LUMEN Timeline Experience (11/12; corrected in RC1.1)

- Photo timeline with month headings, featured image, mixed-size mosaic, pinch and manual density adjustment.
- Capture date sorting with modification fallback; album navigation and themes retained.
- Viewer postponed to RC1.2; all compilation local Docker.

## 0.1.0 — Gallery Core (internal closure; final build pending)

- Rust catalog, filters, sorting, volume-aware albums and covers.
- Android first-launch media permission flow, local-only operation, bounded thumbnail work.
- LUMEN Horizon adaptive icon, compact toolbar, responsive photo and album navigation, portrait/landscape grid, persistent system/light/dark/AMOLED themes.
- Local Docker build with locked Rust dependencies, APK signature/alignment/ABI/permission verification and build metadata.
- User acceptance: RC1 12/12, RC2.1 6/6, RC3.1 9/9, RC5 12/12; specific RC4 and broader device/performance validation not fully reported.
- Known limitations: static image viewer (2048px), external video playback, no timeline groups, favorites, file operations or persistent index.

Next after 0.1.0: 0.2.0 Media Experience (see above).
