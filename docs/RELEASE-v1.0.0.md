# LUMEN v1.0.0 — public release candidate

The owner approved RC8.3 and authorized integration into main. Source commit 3ff5ec8b535063daa9c06d13046d8d9d03852c75 was integrated by fast-forward. Version 1.0.0 / 75 is the first public distribution candidate. No tag, GitHub Release or public visibility change is performed by these scripts.

## Public vs private edition

The public candidate does not include Real-ESRGAN model weights. The upstream source license and third-party ONNX model card indicate BSD-3-Clause, but independent permission to redistribute the original weights is not established (https://github.com/xinntao/Real-ESRGAN/issues/1016, https://github.com/xinntao/Real-ESRGAN/issues/1018). The editor explicitly explains the exclusion; ordinary crop, color, filters, metadata and exports remain. No interpolation is represented as neural enhancement. ONNX Runtime dependency remains in the build and its license/third-party notices still need review. The existing private debug mode retains pinned neural weights and is NOT for distribution. Public mode fails if model binaries are present. Both modes have versionCode 75; do not confuse the artifacts.

## 1. First signed candidate (Windows, local Docker)

    git fetch origin
    git switch main
    git pull --ff-only
    powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/compilar-android.ps1 -PublicRelease -CreateReleaseKey -AuditOnline

Only for first creation, choose a strong password (at least 12 characters) and confirm it. Save the password securely. A persistent PKCS12 key is generated outside the repository at %LOCALAPPDATA%\Gallery-RS\release-firma\lumen-release.p12 (alias lumen). For subsequent compilations omit -CreateReleaseKey. Never regenerate or overwrite a release key; keep encrypted offline backups and never send the key or password to chat or upload to GitHub. The password is entered without terminal echo, supplied to the trusted local Docker container through its process environment and cleared from the wrapper environment afterward; do not run on a shared/untrusted Docker host or expose Docker inspection access. The old debug keystore is untouched.

Output: dist/release/v1.0.0/Gallery-RS-v1.0.0.apk and its .sha256, plus BUILD-INFO, APK-SIGNATURE, APK-ALIGNMENT, APK-BADGING, APK-PERMISSIONS, APK-VERIFICATION, LINT, performance and dependency/license evidence reports. The build runs existing tests, compiles both Rust ABIs, assembles release (not debug), runs release Lint, checks OSV completeness/no reported advisories, signs using the persistent key, checks 16 KiB alignment, actual signature, package/version, absence of debuggable flag, exact native libraries, model exclusion and permission allowlist. OSV is not a comprehensive security scan. It does not clear third-party licenses. A signed candidate is not an approved release.

Private full-feature test: the usual compilar-android.ps1 -AuditOnline, produces dist/android/Gallery-RS.apk with the private model and debug signature. Do not publish it.

## 2. Before making the repository public

The initial main tree was inspected for APK/ONNX/keystore filenames; none were tracked. This is NOT an exhaustive history audit. Review every branch/tag and all history (including deleted files), CI logs, artifacts, issues, wiki, email/identity exposure, third-party media and any local/private information. For example:

    git fetch --all --tags
    git log --all --name-only --pretty=format: | Sort-Object -Unique | Select-String -Pattern '\.(apk|onnx|pth|pt|jks|keystore|p12|pem|key|pfx)$|(^|/)\.env($|\.)'
    # If Gitleaks is installed, run a redacted full-history scan:
    gitleaks git --redact --log-opts="--all" .

Inspect findings locally; never paste secrets. A filename scan is not content scanning. If a credential was committed, revoke/rotate it before any public visibility change; history cleanup alone is not sufficient. Keep repository private until this review and applicable source/asset licensing are complete.

## 3. Before APK publication

- Review LICENSE-EVIDENCE.json / LICENSE-EVIDENCE.zip and DEPENDENCIES.json against actual packaged runtime versions; include accurate third-party license/copyright/NOTICE materials as a reviewed separate release asset, not the unreviewed raw evidence ZIP. See LICENSE-REVIEW.md.
- Validate signed candidate on a separate device or emulator, including gallery, filters, rescans, viewer/editor, vault and media operations, permission changes, 32/64-bit where available. The debug APK and release APK have different certificates: Android will not upgrade the existing debug install in place. Do NOT uninstall or clear the user's current installation; first recover/export private originals and back up as appropriate. Prefer another device/profile.
- Preserve the release certificate SHA-256 and APK hash, source commit and reports. Future updates must use the same key and increasing versionCode.
- Record actual results. The owner's functional approval is not a measured 9.5 UX score, independent user-study result, or security certification. See RC8-FINAL-CANDIDATE.md.
- After approval, change visibility in GitHub Settings > General > Danger Zone > Change repository visibility. Create release at https://github.com/AdolfoGu/Gallery-RS/releases/new with tag v1.0.0 targeting the exact commit from BUILD-INFO, title LUMEN v1.0.0 — Official Release, attach only the signed public APK, SHA-256 and reviewed notices. Save draft until final checks; publish manually. No remote CI. The GitHub connection available in chat does not expose write actions for visibility, tags or release assets.
