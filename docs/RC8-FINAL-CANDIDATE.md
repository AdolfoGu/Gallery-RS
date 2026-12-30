# RC8 — LUMEN Final Candidate (private validation)

## Status

RC7 accepted by the owner and merged by fast-forward to main, commit 989fba7aa907993773adeb32b1be4aebc813fa3d. RC8 is a validation candidate, not a release tag or a certified 9.5 score. No production UI, storage format, Rust code, dependency or permission changes in this deliverable. Version 0.9.0 / 74 is retained. Public release remains blocked by the unresolved redistribution review of the neural model weights and release signing; the existing Gradle release guard is not changed.

## 1. Build and preserve evidence

Use the usual clean Windows clone and local Docker Desktop:

    git fetch origin
    git switch feature/lumen-rc8-final-candidate
    git pull --ff-only
    powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/compilar-android.ps1

For current public dependency advisory queries, add -AuditOnline to the last command. This uses OSV for package identifiers during the local build, not remote CI or app network access. If offline or incomplete, record the missing review; do not claim that dependencies are clear.

The existing tests, locked Cargo build, host benchmark, model hash and inference smoke, Android assembly, Lint, resolved dependency/license inventory, signature, ZIP alignment, ABI, exact permission allowlist and APK verification stay enabled. On Gradle/Lint failure the wrapper saves available logs under dist/android/diagnostics/<commit>-<timestamp>; no new APK replaces the previous successful APK. On success, dist/android also contains GRADLE-REPORT.txt, APK-SIGNATURE.txt, APK-ALIGNMENT.txt, APK-PERMISSIONS.txt, APK-VERIFICATION.txt and RC8-EVIDENCE.template.json. The template is bound to source commit and APK SHA-256. Preserve a copy of the successful artifacts outside dist/android before another build; later builds overwrite generated reports. Never include the private signing keystore.

## 2. Private acceptance matrix

Use disposable, non-personal test media. Do not uninstall/clear data or downgrade a production installation to benchmark. Test same-signature upgrade on a separate test installation; retain originals and pre/post hashes where preservation is required. Use pseudonyms for participants and anonymized evidence references.

| View | Observable task |
|---|---|
| Gallery | Find photo by month and return to the same mosaic position |
| Albums | Pin, open and unpin an album |
| Favorites | Add and remove favorite without losing position |
| Search | Combine three filters and remove one |
| Viewer | Zoom, share and return |
| Video | Jump 10 seconds, rotate and close; audio stops |
| Editor | Adjust, compare and save copy; verify original unchanged |
| Metadata | Locate resolution and date |
| Vault | Unlock, exit and verify lock |
| Trash | Restore disposable file, cancel another deletion |
| Cleaner | Review one batch, retain at least one copy per group and protect favorites from automatic selection |
| Settings | Preview, save and restore preferences |

For each view rate clarity, interaction, consistency and accessibility on 0–10 using the rubric in LUMEN-Roadmap-9.5.md. A 9.5 target is not an automatic score. Record the basis for each rating in evidence (anonymized local note or report reference). Mean of the 48 ratings >= 9.5, each view mean >= 9.0. At least five independent participants, twelve tasks each; record unassisted / assisted / failed per task. At 60 tasks, at least 57 unassisted completions. Missing data are not successes. Track open P0 (critical loss/security/unusable) and P1 (blocking or major regression); both must be zero, and no unintentional original loss.

Repeat the RC3–RC7 checklists, including background export with screen off, actual large-photo 2x output and cancellation, private viewer lock/no leakage, exact crop, duplicate cleaner with 201 test copies and 100-item limits, separate gallery/vault density, settings JSON import, permission changes, four themes, ES/EN, font 100/150/200%, TalkBack, keyboard focus, portrait/landscape and reduced motion. Android 10 PIN and other supported platform/ABI checks are real device or emulator tests; record gaps, not guesses. ARMv7 does not support neural inference. Review remaining untranslated messages and Lint warnings explicitly, not by suppressing them.

## 3. Device performance, separate from Rust

See PERFORMANCE.md and COMPATIBILITY.md. Save the baseline's commit, artifact and device conditions before comparing. Same device, OS, fixture content and count, access scope, theme, orientation, refresh rate and power/thermal conditions. Use both 1,000 and 10,000 items; collect at least three runs per build and size for each metric. Record raw evidence and medians.

- cold_start_ms: consistently defined cold launch elapsed time; use adb shell am start -W after force-stop only when no export or file operation is active.
- scroll_jank_percent: app frame statistics for a fixed scroll scenario; adb shell dumpsys gfxinfo io.galleryrs.app reset before the scroll and adb shell dumpsys gfxinfo io.galleryrs.app afterwards. Use the reported janky/total frame percentage with the same methodology on both builds.
- peak_pss_kib: maximum sampled TOTAL PSS during the same scripted scenario (adb shell dumpsys meminfo io.galleryrs.app); sampled peak, not an absolute memory maximum.
- viewer_return_ms: elapsed from back gesture to stable mosaic using the same recording/frame-counting method.
- host_performance: compare PERFORMANCE.csv on the same Docker/host separately; investigate reproducible regressions. Do not interpret Rust timings as device FPS.

Any worse median needs documented investigation; no arbitrary threshold is used. Unresolved material regressions must remain open P0/P1 as appropriate. Do not delete personal media or disclose private thumbnails, paths, PINs, or credentials.

## 4. Evaluate

Copy the generated template to a separate file within the ignored dist directory, then fill real results and evidence references.

    Copy-Item dist/android/RC8-EVIDENCE.template.json dist/android/RC8-EVIDENCE.json
    py -3 scripts/rc8_evidence.py check dist/android/RC8-EVIDENCE.json --artifacts dist/android

Use Python 3.11+ for the local check (the Docker image uses Debian bookworm). Never fill synthetic test data into a real ledger. In reviews, set passed only after checking the corresponding actual evidence; an incomplete OSV or license review is not clearance. The checker verifies file presence, commit/APK hash association, numeric completeness, thresholds and regression review presence. It cannot authenticate manual observations, reports, or user testing. An empty template fails by design; the exit status is nonzero until blockers are resolved. A private acceptance result never authorizes public release. No automatic tagging, publication or merge. Share anonymized reports for review if desired.

## 5. Implemented validation

Local Python tests executed on exact Git blobs rc8_evidence.py 753c5e9e9b794a304c73970207199185e8794ce0 and test_rc8_evidence.py 281ec3e3f6ba86a4418891427ad7b548cb3cce3f: 9/9 passed, synthetic fixtures only. Includes blank ledger, minimum per-view and task threshold, regression, missing report, changed commit, changed APK and original loss. Integrated into Docker. Android compilation, real measurements, five-participant evaluation, Lint warning review, security/compatibility and public-license clearance are not performed by this test.
