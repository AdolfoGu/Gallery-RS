# v0.9.0 RC1 — Performance baseline

## 1. Local Docker (host-side Rust)
Run the normal clean-commit build in Windows with Docker Desktop. It runs correctness tests and the isolated release benchmark. Save PERFORMANCE.csv, PERFORMANCE-RAW.txt, BUILD-INFO.txt and LINT-REPORT.txt (if available) from dist/android. Save the baseline outside the generated directory before the next build. The release benchmark uses the same synthetic 1k/10k mixed catalog on every run. One warmup, seven measurements, median and max (not p95). Includes input clone where applicable, JSON parse/catalog, search, sort, header, all page serialization and reconciliation. VmHWM is a single whole-process Linux peak RSS, not per phase, Java heap, Android PSS or device RAM. No thresholds yet. Compare the same Docker image, host and commit provenance; avoid competing workloads. Do not use host data to claim phone performance.

## 2. Device baseline (Android Platform Tools optional)
Use a test device with real or synthetic public media of known approximate count, ideally 1k and 10k. Never delete personal media to prepare a benchmark. Record model, Android version, ABI, available storage, permission scope, photo/video mix, number of items, build commit and thermal/power conditions. Keep the same library and device for comparisons. Device tests are manual, no remote service. Commands in PowerShell if adb is installed:

    adb devices
    adb shell getprop ro.product.model
    adb shell getprop ro.build.version.release
    adb shell getprop ro.product.cpu.abi
    adb shell am force-stop io.galleryrs.app
    adb shell am start -W -n io.galleryrs.app/.MainActivity
    adb shell dumpsys meminfo io.galleryrs.app
    adb logcat -d -s GalleryRSPerf

Cold launch 3 times, warm resume 3 times, first thumbnail, scroll, query, albums, favorites, cleaner and edit/export. Capture elapsed times, PSS/Java/native heap after idle and after operations; capture app-specific index/cache sizes via Settings. Existing GalleryRSPerf logs include scan_ms, items, query_ms, first_frame_ready_ms, first_thumb_ready_ms, thumb_cache_bytes, index_ms/reused/refreshed/removed and cache/page events. Do not interpret first_frame_ready as all thumbnails ready. No raw file paths or personal media in report. Do not clear app data, uninstall or touch vault. Never use deletion during performance tests except synthetic sacrificial fixtures with explicit confirmation.

## 3. Audit gates
RC2: measure before/after CPU/RAM/storage; avoid speculative optimizations.
RC3: review MediaStore consent, access revocation, vault crypto/keys/backup and lifecycle, export metadata, import schema, no network permission.
RC4: locked direct/transitive dependencies, Gradle resolved dependencies, licenses/notices, vulnerabilities checked against current sources; no claim of clean scan until evidence.
RC5: device/ABI and same-signature upgrades, permission variations, rotation, background, locale, accessibility.
RC6: address reproducible regressions, lint warning triage and stable candidate. No remote CI.

Status: baseline harness implemented; execution and actual measurements pending.


## RC1 user-supplied baseline and RC2 comparison
CSV received from user, expected RC1; BUILD-INFO was not supplied, so exact host/image provenance not independently established. Median/max us:

| Records | Phase | Median | Max |
|---:|---|---:|---:|
| 1000 | decode_and_catalog | 1339 | 2158 |
| 1000 | search_name | 1086 | 1185 |
| 1000 | sort_name | 1072 | 1284 |
| 1000 | header_json | 52 | 144 |
| 1000 | all_pages_json | 402 | 416 |
| 1000 | reconcile_10pct_changed | 1589 | 1770 |
| 10000 | decode_and_catalog | 17507 | 19962 |
| 10000 | search_name | 9941 | 12506 |
| 10000 | sort_name | 11556 | 19092 |
| 10000 | header_json | 1272 | 1621 |
| 10000 | all_pages_json | 4269 | 8886 |
| 10000 | reconcile_10pct_changed | 19918 | 27757 |

Input JSON: 337194 and 3381895 bytes. Whole benchmark peak RSS 32732 KiB. Lint: 0 errors, 92 warnings (39 SetTextI18n, 18 PluralsCandidate, 4 DrawAllocation, 4 InlinedApi, 3 UseRequiresApi, 3 ObsoleteSdkInt, 6 UnusedResources, 4 ClickableViewAccessibility, 2 ExifInterface, 2 ApplySharedPref, 2 ViewConstructor, 1 each AppBundleLocaleChanges, DataExtractionRules, UsableSpace, MonochromeLauncherIcon, RtlHardcoded). RC2 targets allocation and unnecessary detail work, not security warnings or a claimed speedup. Compare new CSV against above on same host/image; investigate variance instead of enforcing arbitrary thresholds.


## RC2 supplied results
Source commit 958ff0ad19dad653728a9de20923d99bc8d45228; Docker image sha256:af4b681a1f50cab5dc5796b1eef0ca92b1d7eaabae14d1a81e43164c7e409bca; Rust 1.101.0, Gradle 8.11.1, WSL2 amd64. RC1 BUILD-INFO not supplied, identical environment cannot be independently confirmed. Median/max microseconds:

| Records | Phase | Median | Max |
|---:|---|---:|---:|
| 1000 | decode_and_catalog | 1884 | 2471 |
| 1000 | search_name | 973 | 1202 |
| 1000 | sort_name | 965 | 1646 |
| 1000 | header_json | 40 | 65 |
| 1000 | all_pages_json | 315 | 618 |
| 1000 | reconcile_10pct_changed | 941 | 1062 |
| 10000 | decode_and_catalog | 10872 | 12431 |
| 10000 | search_name | 6425 | 8626 |
| 10000 | sort_name | 9061 | 12876 |
| 10000 | header_json | 766 | 1036 |
| 10000 | all_pages_json | 3883 | 4364 |
| 10000 | reconcile_10pct_changed | 6395 | 8139 |

Input sizes unchanged. RSS 29148 KiB (10.9% lower). 10k reconciliation median 67.9% lower. 1k decode/catalog median 40.7% higher in this run: repeat to evaluate variance. Lint 0 errors, 88 warnings, four DrawAllocation findings gone. Device performance pending. RC3 security changes not yet measured.

## RC8.2 — Rust Core Performance (candidate)

RC8.1 device-owner build dbb9bc127df52a093bf85ca76051931412803846 passed Lint (0 errors/20 warnings), APK verification and OSV (192 Maven/Cargo components, no reported advisories). It did not establish a controlled speed comparison: no Rust or benchmark source changed from RC8. The RC8.1 10k medians in microseconds were 12226 decode/catalog, 6078 search, 8107 name sort, 539 header, 4584 pages and 5892 reconciliation. The new candidate targets the actual work rather than claiming that these noisy results are regressions.

- Deduplicate borrowed URI identities before consuming data; retain the first valid media record and compact the owned Vec in place, not a second full-sized Vec. Shrink disproportionately large capacity for selective queries.
- Reuse one String for ASCII lowercase search and favorite/MIME keys; use the original full Unicode lowercase operation for non-ASCII input. Test cheap filters before expensive normalization. Keep global album counts and cover ties unchanged.
- Skip redundant cached-key name sorting only for provably already ordered ASCII names/URI ties. Other names/orders retain the existing sort. The paired benchmark also includes shuffled input to catch regressions.
- Serialize the header index as a sequence directly from Media rows; no intermediate tuple Vec. The header and page wire formats, 128-page limit and JNI signatures remain unchanged. No change to the all-pages serializer or index reconciliation algorithm; these are control phases, not claimed improvements.
- Differential Rust tests compare against the exact previous catalog implementation and reference header serialization with Unicode, duplicates, invalid URIs, mixed filters, ties, permutations, empty results and page boundaries. No new crates, lockfile changes, permissions, Java or schema changes.

The existing PERFORMANCE.csv benchmark body is unchanged (seven measured repetitions); additionally PERFORMANCE-AB.csv contains an in-process old/new comparison of four changed phases and shuffled name sorting, at 1k and 10k. One warmup per version, nine paired repetitions alternating old/new order; median and max, positive median_reduction_percent means faster. Same build flags, input clone/deserialization and result drops included. The old code is test-only. Save both CSVs, BUILD-INFO and raw reports. Run the local Docker pipeline, preferably twice on an idle host with the same image. Do not accept material repeatable regressions; investigate or revert individual optimizations. Host timings do not measure Android frame pacing. No fabricated targets or measured improvement yet. Rust toolchain/Docker not available in assistant environment; new Rust tests and actual timings must pass in local Docker before merging. Existing RC8 evidence and public-release blockers remain.
