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


## RC5 audit evidence and RC6 remediation (2026-12-29 local)
Source 9a9fb528fac8efeea936e80263261f4a09df88e1, OSV UTC 2026-12-30T04:06:41.313155+00:00. Scan status complete, 192 components; exact component coordinate set matches DEPENDENCIES.json. 155 Maven (123 build only, 31 runtime only, 1 both), 37 Cargo (all targets). 14 affected package/version coordinates, 53 distinct advisory IDs. No Cargo advisory matches. No OS, SDK, cargo-ndk, source or shaded-code clearance.

| Scope | Component family | RC5 version | RC6 requested version |
|---|---|---|---|
| Runtime | Guava | 33.3.1-android | 33.8.0-android |
| Build | Guava | 32.0.1-jre | 33.8.0-jre |
| Build | Netty (aligned 4.1 modules) | 4.1.93.Final | 4.1.142.Final |
| Build | Protobuf Java and util | 3.24.4 / 3.22.3 | 3.25.5 |
| Build | Commons Compress | 1.21 | 1.26.2 |
| Build | jose4j | 0.9.5 | 0.9.6 |
| Build | Bouncy Castle prov/pkix/util | 1.79 | 1.87 |
| Build | JDOM | 2.0.6 | 2.0.6.1 |

Guava GHSA-xxph-c9ww-hj94 is a deserialization DoS, patched from 33.7.2; 33.8.0 also addresses later reported issue. No evidence Gallery RS deserializes attacker-controlled Java objects, but patch anyway. Build-only coordinates do not demonstrate APK runtime exposure; keep Gradle/AGP pinned and retest targeted overrides. Actual resolution and advisory clearance must be verified with new reports. References: https://github.com/google/guava/releases/tag/v33.8.0 ; https://github.com/advisories/GHSA-xxph-c9ww-hj94 ; https://netty.io/news/2026/12/07/4-1-142-Final.html ; https://github.com/advisories/GHSA-735f-pc8j-v9w8 ; https://github.com/advisories/GHSA-4265-ccf5-phj5 ; https://github.com/advisories/GHSA-4g9r-vxhx-9pgx ; https://github.com/advisories/GHSA-3677-xxcr-wjqv ; https://github.com/advisories/GHSA-2363-cqg2-863c ; https://www.bouncycastle.org/resources/new-release-bouncy-castle-java-1-87/ .

License report: 156 coordinates have declared licenses, 36 require review because POM lacks an explicit license; 33 build-only and 3 runtime (Guava, failureaccess, listenablefuture empty conflict marker; marker also build). This is not evidence of unlicensed code. Inspect actual license texts, copyright and notices including Rust dependencies; regenerate after upgrades. Do not redistribute a final APK until applicable notices are included and reviewed. Toolchain and device compatibility remain separate gates. RC6 is a candidate, not stable closure.


## RC6 supplied audit and RC6.1 remediation
Source commit 6839284c35c838001ce496d788b4e1485ac24a4e, OSV UTC 2026-12-30T04:14:29.214270+00:00. Three supplied reports agree on 192 distinct package/version coordinates (155 Maven, 37 Cargo). All 14 previously flagged coordinates/families remediated; one new match remains: org.apache.commons:commons-lang3:3.14.0, buildTools only, GHSA-j288-q9x7-2f5v (CVE-2025-48924). No runtime Maven or Cargo matches. Pin build classpath Commons Lang to 3.18.0, minimum fixed version per https://github.com/advisories/GHSA-j288-q9x7-2f5v ; verify selected version and rerun OSV. No OSV clearance claimed until report. Licenses: 156 declared, 36 missing explicit declaration, of which 33 build only and three runtime coordinates (Guava Android, failureaccess and empty listenablefuture conflict marker). This is not an absence of licenses. Collect actual notices and license texts before public distribution; source/SDK/OS and device tests remain separate. RC6 Lint report not supplied; do not infer warning count. No vault changes or remote CI.


## RC6.1 verified audit and RC6.2 license evidence
RC6.1 source c555e884b3fd1f7045c4ed9bda98e317db388662. OSV UTC 2026-12-30T04:19:53.605370+00:00: complete, 192 distinct coordinates (155 Maven, 37 Cargo), zero advisory matches. Commons Lang 3.18.0 resolved. Lint report supplied: 0 errors, 57 warnings. This clears known matches in the scanned graph only, not source, OS, SDK, embedded/shaded dependencies or toolchain. RC6 license inventory had 36 missing explicit declarations (33 build-only, 3 runtime-scope); RC6.1 license inventory not supplied. RC6.2 preserves dependency versions and adds local LICENSE-EVIDENCE.json/zip from hash-verified resolved Maven archives, nested jars and Cargo source license/notice files. Includes all scopes and all Cargo lock targets conservatively, not proof of actual APK linkage. ZIP uses generated safe names; missing texts, errors and absent declarations remain marked for review. No upstream fetch beyond normal dependency resolution; no personal data or local absolute paths exported. Review actual texts, copyright notices, inherited declarations, Unicode terms, and applicable distribution obligations before constructing final notices. Evidence collection is not license clearance. No release or merge until authorized.


## RC6.2 user evidence review
See LICENSE-REVIEW.md. ZIP integrity and all 157 hashes verified, 192 components, 101 with collected entries, 91 without, 109 with issues. Runtime Guava/failureaccess Apache texts verified; missing upstream notices and exact release linkage still require review. Two build-only .class false positives excluded from draft notices. No claim of complete license compliance or new OSV result.
