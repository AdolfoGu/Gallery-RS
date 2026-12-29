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
- Pending local Docker and device verification.
