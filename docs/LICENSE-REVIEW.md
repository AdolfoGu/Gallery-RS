# RC6.2 — License evidence review

Reviewed user-supplied LICENSE-EVIDENCE.json and LICENSE-EVIDENCE.zip for source commit d2cb0c9d8d6e7070d82dd5b02e73470163ffaa83. ZIP CRC checks passed; INDEX.json equals the external report; all 157 entries match their recorded SHA-256 hashes (62 unique hashes). 192 distinct components; 101 with collected entries, 91 without, 109 with at least one reported issue; 36 without explicit license declarations. Evidence counts are not legal clearance.

| Scope | Components | With collected entries | Without |
|---|---:|---:|---:|
| Maven Android runtime (including shared build/runtime) | 34 | 3 | 31 |
| Maven build only | 121 | 62 | 59 |
| Cargo all lock targets | 37 | 36 | 1 |

Two build-only entries are Java class files mistakenly captured by filename (com.android.tools:repository and bcprov-jdk18on); exclude from notices. A third build-only text, javax.activation LICENSE.txt, is not UTF-8; preserve original bytes for separate review. No corruption was detected. The collector did not certify licenses or inspect all source files.

Runtime Maven: 31 explicit Apache-2.0 declarations; Guava Android and failureaccess include Apache-2.0 text, verified in supplied ZIP. The intentionally empty ListenableFuture conflict marker needs exact JAR confirmation and parent Guava attribution. See https://blog.gradle.org/guava and https://maven.apache.org/plugins/maven-changes-plugin/dependencies.html . AndroidX/Media3 declared Apache-2.0; check exact release NOTICE/attribution, including embedded third-party code, before distribution (https://github.com/androidx/media/blob/release/LICENSE). BOM/module metadata is not necessarily bundled code.

Cargo: all 37 have declared licenses, 36 have collected entries. jni-sys-macros 0.4.1 declares MIT OR Apache-2.0 (https://crates.io/crates/jni-sys-macros), but no local text was collected. cesu8 1.1.0 includes COPYRIGHT-RUST.txt; verify its own license and additional terms (https://docs.rs/crate/cesu8/1.1.0). Retain Unicode-3.0 text for unicode-ident in addition to its dual-license alternatives. Cargo all-target inventory includes build-only and Windows packages, not proof of native APK linkage.

A separate draft notices bundle was prepared from the supplied evidence (34 runtime Maven + 37 Cargo candidates, 20 distinct original text files, index with hashes); it is for review, not final redistribution clearance. It was provided to the owner as a chat attachment, not added to this repository. Before v1.0.0: inspect exact release graph and upstream NOTICE files for missing texts, retain copyright notices and license terms, include the reviewed notices in public distribution. Build-only tools need separate obligations review if redistributed. No new APK or runtime change. RC6.1 OSV results remain historical evidence (192, zero matches); RC6.2 OSV report not supplied. Full Android device matrix and final signing remain pending. Owner explicitly chose no per-file vault encryption; no migration. No remote CI.
