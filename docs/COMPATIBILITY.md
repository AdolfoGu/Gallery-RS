# RC5 — Compatibility and update acceptance

Source minSdk 29, targetSdk/compileSdk 35. Native builds ARM64 and ARMv7. This is a test plan, not completed certification.

| Platform | Key checks | Status |
|---|---|---|
| Android 10 / API 29 | legacy read permission, catalog, copy/export, cleaner read-only, PIN vault | pending |
| Android 11 / API 30 | scoped storage, trash/delete consent, biometric prompt, vault move/restore | pending |
| Android 12 / API 31–32 | backup/device-transfer exclusions, optional media management permissions | pending |
| Android 13 / API 33 | separate image/video grants, permission revocation | pending |
| Android 14 / API 34 | partial visual-media access, reselection, resume/revocation | pending |
| Android 15 / API 35 | edge-to-edge, system insets, gesture navigation and dialogs | pending |
| newer Android | smoke test where available; no claim of support before verification | pending |
| ARM64 / ARMv7 | inspect APK native libraries, install and launch on actual device | pending |

## Update protocol
Use same application ID and same signing key. Do not uninstall, clear data, or delete vault files. Preserve signing key privately. Use a separate test installation/device for destructive testing; verify original media hashes before/after any edits. Record current build and installed version, update through Android installer or adb install -r; verify preferences, favorites, pinned albums, index rebuild, vault PIN/biometric and legacy/current records, trash, editor, cleaner, JSON import/export. Do not downgrade over existing data. No migration of vault storage.

## UI/accessibility
ES and EN including system language; font scale 1x and 2x, display scale, landscape, small screen and tablet; TalkBack focus/order and controls. Crop can move 3% and resize centered with buttons; ratio preserved, frame bounds clamped. Curves already have slider alternatives. Test playback controls, gestures, keyboard/switch access, icon descriptions, contrast and permission dialogs. Remaining untranslated strings or warnings must be recorded rather than silenced.

## Evidence
Local Docker: use -AuditOnline to generate dependency/advisory reports. Keep BUILD-INFO, LINT-REPORT, PERFORMANCE.csv and RC4 reports. Record device model/OS/ABI, permissions, tested scenarios, pass/fail/not tested. No user media, credentials or private paths in shared logs. RC4 reports not supplied as of RC5; no vulnerability/notice clearance. Owner declined individual file encryption for vault; retain current format and disclose limits. RC6 handles verified regressions and residual lint triage.
