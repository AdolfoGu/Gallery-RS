# RC4 — Dependency and license audit

Source baseline RC3, accepted by user to proceed. No independent device or dependency resolution performed here.

## Direct dependencies
- Rust: serde 1.0.230, serde_json 1.0.157, jni 0.21.1 (from Cargo.lock). Cargo.lock includes target/build/dev packages; do not assume all are bundled into Android native binaries.
- Android: androidx.media3:media3-exoplayer and media3-ui 1.6.1, androidx.exifinterface:exifinterface 1.4.2. Declared versions are not proof of resolved transitive versions. AndroidX is generally Apache-2.0; inspect each actual artifact/POM and notices.
- Build: Android Gradle Plugin 8.9.2, Gradle 8.11.1, SDK/build tools 35, NDK 28.2.13676358, cargo-ndk 4.1.2, Rust base rust:1-bookworm (mutable tag), Debian JDK17 and OS packages. BUILD-INFO captures image ID and compiler versions; downloads for Gradle and command-line tools already SHA-256 checked. Image tag/apt packages are not fully pinned or vulnerability-audited.
- Gallery RS own source MIT. This does not replace third-party license obligations.

## Local execution
powershell -ExecutionPolicy Bypass -File scripts/compilar-android.ps1 -AuditOnline

Without the switch the OSV report is explicitly not_run. With it, the build process sends public ecosystem, package name and version to https://api.osv.dev/v1/querybatch; no filenames from media, user data, keys, source contents or device information. No application network permission is added. Network may be required for dependency resolution even without this switch.

Reports in dist/android:
- GRADLE-INVENTORY.json: selected debug/release runtime and root buildscript classpath, artifacts and hashes, POM declaration evidence (not inherited licenses).
- DEPENDENCIES.json: Cargo registry metadata across targets plus Maven inventory, source commit and image ID.
- LICENSES.csv: declared license review; REVIEW REQUIRED if missing. Not a final notice file or legal clearance. Check actual license texts, parent POM and bundled notices. Before public release include applicable third-party notices with distribution.
- VULNERABILITIES.json: exact OSV ID matches with timestamp, status complete/incomplete/not_run; complete means successful queries, not proof of vulnerability-free code. Review each advisory, affected platform, exploitability and fixed versions. OSV coverage can be incomplete.
- TOOLCHAIN-PACKAGES.tsv: installed Debian packages and versions; not an OS vulnerability scan. SDK, NDK, Rust compiler and cargo-ndk require separate toolchain review.
- BUILD-INFO.txt: provenance.

No automatic updates: update only after reviewing compatibility and advisories, regenerate locked graph and repeat regression tests. A failed/incomplete online lookup must not be mistaken for a clean scan. Public release remains blocked until reviewed licenses/notices, vulnerability triage, device validation are complete. The owner explicitly chose to retain app-private vault storage without per-file encryption on 2026-12-29; disclose that limitation.

References: https://google.github.io/osv.dev/post-v1-querybatch/ ; https://developer.android.com/jetpack/androidx/releases/exifinterface ; https://developer.android.com/jetpack/androidx/releases/media3 .
