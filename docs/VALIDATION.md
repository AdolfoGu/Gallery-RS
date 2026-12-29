# Validation record

## v0.1.0 RC1
- Source: b9a5d482a9a04af60623889dc271c263628ab8cc.
- Local Docker APK: successfully generated, reported by user.
- Rust: 9/9 passed, from user log.
- Phone acceptance: 12/12 passed, reported by user: install/start, permissions, photos/videos, thumbnails, albums, search, filters, sorting, image viewer, external video viewer, reopen, airplane mode.
- No issues reported for these checks. Device model, OS, ABI, partial/revoked permission behavior and large-library performance not independently recorded.

## v0.1.0 RC2
Pending local Docker build and device validation. Verify:
1. Upgrade RC1 without uninstalling; open photos, albums and videos, search/sort/filter.
2. Full permissions, photo-only/video-only when available, selected media on Android 14+, deny and revoke through system settings, return to app; no previously unauthorized thumbnails.
3. Add a test photo outside app, return to Gallery RS; confirm catalog refresh. Delete a synthetic test photo externally and verify it disappears.
4. Same relative path on internal and removable volumes if SD available; distinct album counts and selection.
5. Empty library or empty search; distinguish from access denied. Rapid search/refresh, background/resume; no stale results or crash.
6. Verify Cargo.lock exported by Docker and commit it to core/Cargo.lock; recompile locked.
7. Repeat offline and upgrade checks. Record untestable device-specific scenarios as pending, not passed.
