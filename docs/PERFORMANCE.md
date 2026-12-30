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
