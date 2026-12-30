# Gallery RS — Product backlog

Owner: technical/product direction delegated by Adolfo. Priority: P0 mandatory, P1 important, P2 optional. Status: RC1 accepted for the tested phone (9/9 Rust tests, Docker APK generated, 12/12 user checks). RC2 Cargo.lock committed; RC2.1 6/6 user acceptance checks passed; RC3.1 accepted on user's device (9/9); RC4 merged; RC5 accepted (12/12) on user's device; v0.2 RC1 11/12 and RC1.1 8/8 accepted, pinch animation issue resolved on user's device; RC1.2 viewer accepted (11/11); RC2 gestures accepted 13/13; RC2.1 slide/filter accepted 8/8; RC3 video player accepted 13/13; RC4 animated media accepted 13/13 on main; all v0.2 stages functionally accepted, 0.2.0 final Docker build and upgrade smoke test pending; v0.1.0 internal closure prepared, final Docker build and upgrade smoke test pending. Specific RC4, other Android versions and measured large-library performance remain unverified. No RC is accepted until build and device gates pass. RC4 of v0.3.0 reported working by user; internal version 0.3.0 closure prepared, final versionCode 38 Docker build and upgrade smoke pending. No full RC4 checklist/logs; v0.4 RC4 now reported working and merged. v0.4.0 internal closure prepared; final Docker build and update smoke test pending. Next v0.5 RC1 after final acceptance.

| ID | Target | Priority | Scope and acceptance |
|---|---|---|---|
| GR-001 | 0.1 RC1 | P0 | Docker build from clean commit, Rust tests, lint, signed debug APK, 16 KB zip alignment, ELF ABI checks, SHA256, no Internet/broad storage permission. |
| GR-002 | 0.1 RC1 | P0 | Install APK on ARM64 Android 10+; open real photos and albums, empty state; no crashes. |
| GR-025 | 0.1 RC2 | P0 | Debounced MediaStore observer plus resume/manual refresh; scan cancellation and invalidation on background. |
| GR-026 | 0.1 RC2 | P0 | Separate denied/empty/no-results/error states; permission changes never publish stale catalog. |
| GR-027 | 0.1 RC2 | P1 | Clear access scope label and manage-access action; keep prototype UI. |
| GR-028 | 0.1 RC2 | P0 | Export actual Cargo.lock from successful Docker build; commit it and build with --locked. |
| GR-029 | 0.1 RC2.1 | P0 | Request media read permissions automatically once on first launch with no access; respect denial and partial access, manual retry, no broad file access. |
| GR-003 | 0.1 RC2 | P0 | Full/partial/denied/revoked access; only granted media appears, stale thumbnails cleared, safe rescan. |
| GR-004 | 0.1 RC2 | P0 | Volume + album identity, URI-based data, orientation, sort, search and external video opening. |
| GR-030 | 0.1 RC3.1 | P1 | Integrate approved LUMEN Horizon launcher icon with adaptive and themed resources; verify on device. |
| GR-005 | 0.1 RC3 | P0 | Cancel stale work, bound cache and decoding, avoid full-resolution thumbnail decoding; benchmark 1k/10k items on named test device. |
| GR-031 | 0.1 RC4 | P0 | Restore navigation state, check permission scope before presenting media, enforce exact permission allowlist, test APK verifier and capture local build provenance. |
| GR-006 | 0.1 RC4 | P0 | Commit Cargo.lock, pin toolchain/deps where practical; document tested Android/device matrix and remaining limitations. |
| GR-040 | 0.1.0 | P0 | Internal closure: version metadata, Docker final build, checksum, upgrade smoke test and merge to main; no public release. |
| GR-042 | 0.2 RC1 | P0 | Xperia-inspired LUMEN photo timeline: month headings, featured image, varied mosaic tiles, five persistent pinch-adjustable density levels and manual control; virtualized rows and responsive landscape. |
| GR-043 | 0.2 RC1.1 | P0 | Fluid pinch: live focal scaling, animated reflow of visible tiles, fade entering tiles, approximate focal anchor, respect disabled system animations and cancel on invalidation. User acceptance 8/8; device-specific invalidation scenarios remain to be tested. |
| GR-007 | 0.2 RC1.2 | P0 | LUMEN full-screen photo viewer, tap to hide controls, read-only file details, bounded decode, preserve gallery selection and scroll. User accepted 11/11. |
| GR-041 | 0.2 RC2 | P0 | Photo navigation within current results, pinch, double-tap, pan and rotation handling; no stale images or permission bypass. |
| GR-044 | 0.2 RC2.1 | P0 | User requested full-width two-photo slide without blank frame during decode, and direct all/images/videos filter; accepted 8/8 on main. |
| GR-008 | 0.2 RC3 | P1 | Native integrated local video via pinned Media3 1.6.1; content-only source, play/pause/seek/mute, 10s skips, immersive controls, paused rotation restore, release on dismissal and access invalidation, errors. User accepted 13/13 on main. |
| GR-009 | 0.2 RC4 | P1 | GIF/animated WebP via Android ImageDecoder and AnimatedImageDrawable; repeat, pause/resume, zoom, slide, read-only metadata, bounded dimensions, static fallback and lifecycle stop. User accepted 13/13 on main. |
| GR-045 | 0.2.0 | P0 | Internal closure of Media Experience: version metadata, local Docker build, APK verification, upgrade smoke test, preserve validated baseline; no public release. |
| GR-010 | 0.3 RC1 | P0 | Long-press URI-based batch selection in timeline/album, select all filtered results, contextual toolbar, single/multiple native share with temporary read grants and ClipData, 100-item send limit, reset on catalog/scope invalidation; photo viewer direct share. Pending local acceptance. |
| GR-047 | 0.3 RC1.1 | P0 | Preserve rendered gallery behind translucent share chooser with work suspended and full-stop invalidation; drag-to-add selection across visible tiles and edge auto-scroll; redraw share icon. User accepted 12/12. |
| GR-011 | 0.3 RC2 | P0 | Single rename with confirmation and Android write consent; batch copy to named primary-storage Pictures/Movies album, IS_PENDING, unique names, streaming SHA-256 readback, cancel and report partial success; never modify source on copy. User accepted 15/15. |
| GR-049 | 0.3 RC2.1 | P0 | Optional Android 12+ media management and metadata permission setup; direct rename when writable; platform consent fallback; no broad storage/live location; remove duplicate app confirmation. Pending device acceptance. |
| GR-048 | 0.3 RC2.2 | P0 | Existing/new album picker for copy/move, direct photo/video viewer actions, same-volume MediaStore RELATIVE_PATH move with Android 11+ batch consent, visible collision rejection and partial result. Cross-volume move deferred; Android 10 retains rename/copy. Pending device acceptance. |
| GR-050 | 0.3 RC2.3 | P0 | Experimental encrypted private vault: PIN, optional phone authentication, authenticated encrypted copy import and read-only preview, lock on background, no source deletion. Validate on disposable fixtures. |
| GR-051 | 0.3 RC2.4 | P0 | User requested app-private album without additional media encryption; preserve legacy encrypted records, streaming copy and recovery (2 GB target), private file playback, PIN/biometric gate; verify recovery before removal. Pending local validation. |
| GR-052 | 0.3 RC2.5 | P0 | Verified original-byte import and system delete consent, verified recovery move, private grid/search/filter/density/themes, shared zoom and LUMEN video player. Pending device validation; race and crash tests needed. |
| GR-053 | 0.3 RC2.5.1 | P0 | Integrated vault UX polish: responsive auth, toolbar/search/filter, mosaic/density, viewer/player, empty/loading/error states and spacing; preserve security and file operations. Pending local acceptance. |
| GR-012 | 0.3 RC3 | P0 | Trash/restore and permanent deletion with explicit confirmation; fail safely on denial; test only synthetic fixtures initially. |
| GR-046 | 0.3 RC4 | P0 | File safety regression audit: consent, collision handling, failed operations, source integrity, partial access, cancellation and no unintended modification. |
| GR-013 | 0.4 RC1 | P0 | Rust-owned persistent local index (SQLite), incremental updates, paging; never expose ungranted media. |
| GR-014 | 0.4 RC2 | P1 | Favorites, album pinning, sorting, optional hidden-album display (not a security vault). |
| GR-015 | 0.4 RC3 | P1 | Search names, albums, media type, date and size, offline. |
| GR-039 | 0.1 RC5 | P0 | Bring LUMEN forward: compact top bar, real photos/albums navigation, adaptive square thumbnails, responsive landscape rail, theme switching and Rust album covers. Date groups moved to 0.2 RC1; favorites remain later work. |
| GR-016 | 0.5 RC1 | P0 | Native Material-inspired visual system, bottom navigation Photos/Albums/Favorites, toolbar, date grouping, grid density. |
| GR-017 | 0.5 RC2 | P1 | System/light/dark/AMOLED themes, persisted preferences, adaptive insets and tablet grid. |
| GR-018 | 0.5 RC3 | P0 | Spanish/English localization, screen readers, 48dp targets, font scaling, contrast and keyboard navigation. |
| GR-019 | 0.6 | P2 | Optional local image editing (rotate/crop, save copy), EXIF info with privacy controls; no destructive edits by default. |
| GR-020 | 0.7 | P2 | Duplicate candidate discovery using local hashes; manual review only, no auto-delete. |
| GR-021 | 0.8 | P1 | Storage and cache settings, clean cache, backup settings only; no automatic photo upload or private photo export. |
| GR-022 | 0.9 | P0 | Measured startup and memory on actual devices, large library regression, dependencies/license/security review, no network permission. |
| GR-023 | 1.0 | P0 | Stable release signing, upgrade test from previous stable, README ES/EN, changelog, checksums, release notes and user-approved publication. |

## Release gates
- All compilation and automated validation runs locally in Docker. Do not configure or trigger GitHub Actions or remote CI runners.
- RC: clean committed source, successful Docker verification, installed APK and user acceptance. Debug signature must stay local.
- Feature: Rust unit tests for domain logic; Android behavior tested using synthetic media and real permission paths.
- Release: no known data loss, no critical/high unmitigated issues; signing and distribution decision explicit.
- Performance targets (provisional, not measured): usable first screen within 2 seconds for indexed 10k library on a documented midrange phone; smooth scroll targeting 60fps; bounded memory and no ANR. Cold first scan measured separately, not guaranteed.
- Excluded: accounts, cloud, ads, analytics, face recognition, proprietary QuickPic code, background network, all-files permission by default. Android TV/Windows not in v1 scope.

- GR-054 / RC2.5.2: match vault and public gallery chrome, shared mosaic geometry and row layout, private date groups, search/filter/order and animated density, themes/landscape. Pending validation.

- RC3: user-requested integrated public trash, private rename, shared drag selection, private batch copy/move/delete. Public restoration/permanent removal UI and private trash deferred. No destructive fallback for Android 10.

- GR-055 / 0.3 RC3.4: complete public trash management; query only accessible trashed media, expiry, LUMEN grid and shared drag, restore/delete/empty with platform consent and exact snapshot validation. Pending local acceptance. RC4 File Safety remains next. Private deletion remains separate.

- GR-056 / 0.3 RC3.4.1: optional public recycle bin, default enabled, persistent setting, explicit irreversible confirmation when disabled; existing trash accessible; native consent and no private-storage changes. Pending local acceptance.

- GR-057 / 0.3 RC3.4.2: relocate existing public trash preference to a native switch inside TrashActivity, keep main menu clean and previous setting, hide switch in selection mode, confirm disabling. RC4 File Safety remains next.

- GR-046 / 0.3 RC4: source review and hardening implemented; local Docker and disposable-fixture acceptance required before closure. Identity roundtrip, ambiguous publication preservation, private directory durability, interrupted-record setup guard. Remaining provider consent race, fault-injection and Android/device coverage explicitly open.

- GR-058 / 0.3.0: internal closure at versionCode 38. RC4 reported working; no full acceptance checklist/logs. Final local APK build and upgrade smoke test remain required. Existing Android/permission/fault coverage open. Next v0.4 RC1 Smart Index; no public release.

- GR-013 / 0.4 RC1 Smart Index: Rust-owned reuse plan and existing query engine, platform SQLite adapter in no-backup storage, live URI/generation census on every full-access scan, version/volume/timezone invalidation, bounded metadata batches and paged database reads, transactional changes, fail-safe full-scan fallback. UI pagination and SQL-side filtered queries deferred; measurements and device acceptance pending.

- GR-014 / 0.4 RC2: Favorites tab and single/batch local bookmarks; long-press pin/unpin album, pinned-first order; startup splash and visible loading/empty/error states requested by user. Existing visible catalog remains authority. Hidden-album option deferred. Local Docker/device and performance measurements pending.

- GR-014 / 0.4 RC2.2: user confirmed completion and authorized merge of both fixes to main. Performance timings not supplied; no remote CI.
- GR-015 / 0.4 RC3: advanced date presets and size bands, combined with existing text/type/album/favorite filters in Rust; native filter controls and three regression tests. Local Docker and device acceptance pending. After validation, close v0.4.0 and proceed to v0.5.0 LUMEN Experience.

- GR-015 / 0.4 RC3: date and size search confirmed working by user; merged to main (787a0f6259c2669a7642d6d0a6e09208dfa2ea3e). RC3.1 adds format filtering and two Rust tests; local validation pending. Real UI catalog pagination (GR-013) remains outstanding before v0.4.0 Final.

- GR-015 / RC3.1: merged to main at 79d7d2bf3bada0ac23f1a2b17156d2a812bcc56b by user request; recurrent gallery reload reported. RC3.2 targets Activity recreation and unnecessary index invalidation; verify on device before continuing real UI pagination (GR-013).

- GR-013 / 0.4 RC4: RC3.2 confirmed ready by user and merged to main (096a6faa2beb2a420f6def0d9396b491ce2c80d1). Demand-driven JNI page retrieval, compact navigation index, bounded decoded page cache and native query lifetime; local build/device validation pending. Full native query results and input metadata still exist; SQL-side paging and measured large-library performance remain limitations.

- GR-013/014/015 — v0.4.0 internal closure: RC4 user-reported functioning and merged to main (c6bb357406055a1c3605d1a18bde2c445c0572c6). Final code 47, version 0.4.0; local Docker and same-signature update check pending. Retain SQL-side pagination and quantitative performance evaluation as v0.9 follow-up; no public release. Next: v0.5 RC1 Visual System, RC2 Customization, RC3 Accessibility, Final.

- GR-016 / 0.5 RC1: user authorized proceeding to LUMEN Experience; RC1 based on v0.4.0 internal closure branch, final v0.4.0 build not separately reported. Shared palette, native controls, selected navigation, Favorites empty state and consistent media play control. Docker/device acceptance pending. RC2 customization/adaptive layout and RC3 ES/EN/accessibility remain subsequent milestones.

- GR-017 / 0.5 RC2: RC1 user accepted continuation and merged to main (705be7fd988b27b1580295bd435ea8ad923182c1). RC2 appearance dialog, start section, navigation, density, hero and adaptive width >=600dp; independent vault density. Local validation pending. Centralized settings still v0.8; RC3 accessibility next.

- GR-018 / 0.5 RC3: RC2 user marked 8/8 and merged to main (5f5f919a89fee3d3aefb38b7212d320da65022bd). First localization/accessibility delivery, Spanish/English/device preferences, paired UI resources and focus/label improvements. Remaining operation/error strings and full accessibility checks pending before final.

- GR-018 / 0.5 RC3.1: user requested direct viewer favorite control before v0.6.0. Based on RC3 without explicit RC3 acceptance; main unchanged. Public viewers, same local identity, deferred in-memory refresh, ES/EN action labels. Remaining localization and accessibility validation still required before final.

- v0.5: RC3 and viewer favorites RC3.1 merged to main at 356300da1e91f1dfcae3f891ea6de94dc0f91ca0 by user authorization. Full localization/accessibility validation and formal final build remain outstanding; user chose to proceed to v0.6.0.
- v0.6 RC1: public static photo transform preview, no export or destructive write; next RC2 crop, RC3 EXIF, RC4 save copy. Docker and device validation pending.

- v0.6 RC1: user reported working and authorized main merge at f672fdc3415aead910b925e8ac3a65d2c14d74ed. RC2 crop frame, aspect ratio, preview, normalized coordinates and composition; local validation pending. RC3 EXIF and RC4 save copy remain.

- v0.6 RC2: user requested next stage; merged at 8490d2e54c6ced39a238972ad67f69cdcfa205a5, detailed checklist not reported. RC3 reads EXIF and configures per-session future-copy metadata policy; RC4 must implement and test actual export and metadata sanitization. No GPS coordinates displayed, no raw-location permissions requested.

- v0.6 RC3.1: user requested expanded metadata recovery for WhatsApp photos/videos. Based on RC3 without separate acceptance; main stays RC2. On-demand public inspector, fresh catalog fields, EXIF/image header and video track/container data, explicit filename evidence. No inferred date write or chat access. Future optional date repair/manual review may be evaluated separately; RC4 export remains next planned feature.

- v0.6 RC4: user requested direct export stage; defer date repair individual/batch/history. RC3/RC3.1 included; main stays RC2 pending validation. Explicit full-resolution copy, JPEG/PNG, safe memory limit, metadata policy, pending row verification. Final closure after local device tests.

- RC4.2 merged at 1c4d2d1 on user approval. RC4.3 single advanced photo deliverable, full functionality and validation pending. Evaluate preview/full-size detail matching, memory and accessibility; date repair remains deferred.


## v0.6.0 internal closure — 2026-12-29
User authorized RC4.3 merge and requested closure. RC4.3 source d1857596b6dc56cc950b6b7cf0706e0895d94cfd, versionName 0.6.0 / versionCode 60 in closure commit. Development scope complete; final local build and upgrade smoke test still pending, no detailed RC4.3 checklist or benchmarks received. Deferred date repair remains optional, not automatically implemented. Preserve accessibility and performance verification backlog. Next v0.7.0 Gallery Cleaner: RC1 exact duplicate detection (hash), RC2 group review, RC3 large files, RC4 explicit manual cleanup, Final validation. No automatic deletion; public media only within current permissions; private vault excluded unless separately designed and authorized. No public release or remote CI.


## v0.7.0 unified RC1
User requested all planned Gallery Cleaner stages in a single deliverable. Duplicate detection, group comparison, large-file thresholds and selective Android cleanup implemented together in feature/v0.7.0-rc1-gallery-cleaner. Final 0.7.0 closure remains dependent on user validation. Exact equality applies to readable provider bytes; no perceptual matching. Do not delete automatically, do not access vault. Tests and timing pending.

- RC1 user reported other functions validated; requested easier selection with more than 200 files. RC1.1 explicit batch selection with favorites excluded, oldest catalog addition retained if no favorites, maximum 100, fresh scan per batch. Pending local validation before closure.


## v0.7.0 internal closure — 2026-12-29
User reported RC1 functionality validated, requested bulk selection, then authorized RC1.1 integration and closure. RC1.1 source d458d3382a6b55cd4231dd9b1602a41d345fe31c; closure versionName 0.7.0 / versionCode 63. All planned cleaner functions delivered together, plus bulk selection. Detailed logs, final Docker build, upgrade smoke test, large-library timing and permission/security/device matrix remain pending. No automatic deletion, no private vault scope, no remote CI or public release. Next v0.8.0 Local Experience: RC1 centralized settings, RC2 storage statistics, RC3 cache management, RC4 local preference export/import, final validation. No accounts, backend or mandatory sync.


## v0.8.0 unified RC1
User requested all Local Experience stages together. Central settings, authorized public storage statistics, public index/cache management and versioned portable visual preferences delivered in feature/v0.8.0-rc1-local-experience. Backup excludes identities, media, permissions and deletion settings. No vault traversal. Final closure after local acceptance. Keep private cache management out of public settings. v0.9 performance/security audit next.


## v0.8.0 internal closure — 2026-12-29
User authorized RC1 closure after lint correction aedcebdfd70b1888cda9149b8b16a5f81a974cdf. Final versionName 0.8.0 / versionCode 65; final local Docker build and upgrade smoke test pending; no full checklist or 92-warning report received. All four functional stages delivered together. Next v0.9.0: RC1 reproducible 1k/10k tests, RC2 measured CPU/RAM/storage improvements, RC3 privacy/security, RC4 dependency/license audit, RC5 compatibility and upgrades, RC6 final fixes. No remote CI. No public release yet.


## v0.9.0 RC1
Baseline tests and reproducible local host measurements added; no measured speedup until baseline and post-change comparable runs. RC2 must use host and device evidence; RC3 security/privacy (including cleaner consent race, provider/redaction, vault and backup), RC4 dependencies/licenses (including build toolchain and transitive graph), RC5 Android 10–35+ and ABI/update smoke, RC6 fixes. Review full Lint warning output; do not suppress checks. No remote CI.


## v0.9.0 RC2
RC1 reports supplied: 0 lint errors, 92 warnings. Optimize identified allocations and unused spatial work; repeat same host benchmark and device smoke tests. Prioritize EXIF and backup policy, API guards and vault lifecycle in RC3; retain intentional synchronous security commits until audited. RC4 dependencies/licenses; RC5 accessibility/compatibility/i18n; RC6 residual warning triage. Main remains 0.8.0 until integration authorized.


## v0.9.0 RC3
RC2 reports supplied with source commit 958ff0a: 0 errors / 88 warnings, 11/12 median phases improved, 1k decode/catalog slower (repeat to assess variance). RC3 addresses backup exclusions, secure dialogs, strict import and checked vault security-state commits; EXIF migrates to pinned AndroidX 1.4.2. Audit remaining: `.private` records rely on app sandbox/device storage encryption, not app-level per-file encryption; migration requires separate design and recovery tests, not silently attempted. Cleaner consent is non-atomic; partial permission/observer race testing, EXIF metadata allowlist tests, biometric clock/lockout threat model and lifecycle tests remain. RC4 resolved dependency/licenses and vulnerability inventory; RC5 Android compatibility/i18n/accessibility, RC6 final fixes. No remote CI.


## v0.9.0 RC4
User authorized proceeding after RC3. Inventory exact selected Maven versions and Cargo all-target metadata, declared licenses and artifact hashes; optional OSV advisory lookup from local build only. Review actual results, missing licenses and required notices; inspect toolchain/SDK/cargo-ndk separately. No blanket clean scan or license clearance. Remaining RC5/RC6 and vault encryption decision from SECURITY.md.


## RC6
RC5 local reports reviewed. Targeted security overrides for Maven runtime/build findings; actual Gradle/OSV resolution pending. Lint 77 warnings before RC6, plural/RTL/API/locale candidates addressed; residual warnings require triage, not suppressed. License/notice distribution review still open (36 missing explicit declarations pre-RC6); device matrix and stable signing/release pending. No remote CI.


## v0.9.0 internal closure
Owner authorized internal closure of RC6.2 plus license evidence review. versionName 0.9.0 / versionCode 74; no new functionality. Remaining release gates: final local build, actual Android device/ABI/upgrade matrix, third-party notice completeness, current OSV evidence for final build, signed distribution APK, README and release. Before v1.0.0 perform MagicPath read-only UX/UI audit and prototype; prioritize improvements and approve before implementing in native Java/Rust. No remote CI or public release yet.
