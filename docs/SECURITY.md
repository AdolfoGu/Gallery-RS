# Gallery RS — RC3 privacy and security review

Scope: source review of RC2 and targeted hardening in RC3. This is not a penetration test, formal certification or proof of zero vulnerabilities. Build/runtime checks remain pending.

| Area | Source finding | RC3 action / remaining limit |
|---|---|---|
| Network | Manifest removes INTERNET and network-state; APK verifier has permission allowlist | Preserve and rerun verification on final APK. |
| Backups | allowBackup=false alone does not fully specify Android 12+ device-transfer rules | Exclude all supported app data domains in legacy/cloud/device-transfer XML; verify merged manifest and test device behavior. No backup of vault or auth state intended. |
| Vault storage | Legacy .vlt uses AES-GCM records; current .private stores original bytes and metadata in app-private noBackupFilesDir, with app PIN gate and file integrity checks. | No media migration or format change. Current records are not individually encrypted. Android sandbox and device encryption are not equivalent to app-level encryption. Root/compromised device, unlocked device threats and authenticated malicious code remain out of scope. Decide whether per-file encryption is a release requirement; design safe migration, space and recovery tests first. |
| Vault authentication | PBKDF2-HMAC-SHA256 600000 iterations, Android Keystore wrapping, biometric key per operation on supported API, lock on background; two unchecked synchronous commits | Check both commit results, fail closed. Keep synchronous durability; do not replace with apply merely to silence Lint. Review wall-clock lockout and biometric lifecycle/device behavior. |
| EXIF | Platform parser flagged by Lint | Switch read/export to AndroidX ExifInterface 1.4.2, pinned. Preserve selected tag allowlist and GPS exclusion; actual exported metadata and malformed inputs need device verification. Dependency scan in RC4. |
| Media details | Some secondary windows lacked FLAG_SECURE | Set flag before show in editor, inspector and cleaner confirmations. Not a guarantee against compromised OS or external cameras. |
| Preferences | bounded file but lenient recursive JSONObject parser could accept duplicates/coercions | strict streaming JsonReader; reject unknown/duplicate keys, nested values, wrong types, non-integer numbers and trailing content. Same schema and consent. |
| Cleaner | hashes readable bytes, identity rechecks selected and retained before OS consent | No auto-deletion; external mutation between verification and Android consent remains non-atomic, redacted metadata may differ. Never advertise original-byte equality without original access. |
| Lifecycle and compatibility | guard checks present, API 29/30 differences and revocation/rotation need device tests | RC5/RC6; no broad compatibility claim until verified. |

References: Android Auto Backup documentation https://developer.android.com/identity/data/autobackup ; AndroidX ExifInterface release notes https://developer.android.com/jetpack/androidx/releases/exifinterface . Version 1.4.2 selected as pinned stable release. No CVE-free claim.

Release gates: local Docker build and merged permission verification, media regression and old vault compatibility, strict import negative fixtures, backup manifest/device test, dependency/license inventory, accessibility and Android API/ABI testing. No remote CI.


## Owner decision — 2026-12-29
The owner explicitly declined individual file encryption for current `.private` vault records. Keep existing Android app-private no-backup storage and PIN/biometric controls; no format migration or rewriting, preserve legacy `.vlt` support. Per-file encryption is not a release requirement. Disclose this distinction in README and release information; sandbox/device protections are not equivalent to app-level encryption and do not protect against a compromised OS/root or malicious code with app privileges. RC4 license/advisory reports and device checks remain open until evidenced.


## LUMEN Experience RC3 — static wallpaper
SET_WALLPAPER is a normal Android permission added for the explicitly confirmed wallpaper action; strict APK allowlist updated. Only public currently authorized still images; bounded local decode, MediaStore identity revalidation before apply, no source write, no read of existing wallpaper, no backup requested for supplied bitmap, no network or vault access. Preview closes on activity pause/viewer dismissal; once the confirmed system operation has started it may finish even if the activity closes. OEM restrictions and device validation pending.


### RC4.3 — Explicit background photo export
New narrowly scoped permissions: FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC (Android 10–14 compatibility), FOREGROUND_SERVICE_MEDIA_PROCESSING (Android 15+), WAKE_LOCK (partial CPU lock limited to 3 h, release on completion/error/cancel/stop), POST_NOTIFICATIONS (optional runtime authorization). Replaces previous removal of WAKE_LOCK. Non-exported service starts only after explicit public photo copy confirmation, holds immutable edit snapshot and no Activity/viewer/bitmap, no private vault processing, no boot restart. Source identity/access rechecked at start, during neural progress and before publishing; same pending MediaStore protection and no network. Generic private notification with cancel; one active job, menu fallback if denied. Cancellation cooperative between tiles; Android/OEM may stop process; no guaranteed continuation after force stop/reboot/process death and no automatic resumption. Android 15 system quota also applies. Exact APK permission verification updated; device validation pending.


### RC4.5 — Private viewer motion and prefetch
Private neighbor previews are session-only in RAM, bounded and isolated from public thumbnails. Only private-file images are speculatively decoded; old encrypted blobs use available authorized private thumbnails or explicit open. The viewer's cleanup invalidates the session, cancels its executors, clears its preview cache and detaches drawables; lock still increments epoch, cancels grid thumbnails, evicts private thumbnail RAM cache and wipes key material. Worker snapshots of keys/legacy data are wiped in finally; decoding already in native code may take time to return, but stale results must not be published. FLAG_SECURE remains on activity/dialog. Confirmed private deletion uses existing VaultStore.delete and a fresh authorized listing before advancing; no private work is delegated to public foreground export. No changes to encryption/storage policy, permissions or private disk thumbnail format. Device security regression tests pending.


### RC5 — storage operation review
No new permissions or vault format changes. Explicit private lock stays independent of public export. Max 100 records per storage operation; trash empty is now explicit successive batches (each requires app confirmation and Android consent). Cleaner remains public catalog only, automatic selection excludes favorites, retains a copy and re-verifies selected and retained identities/bytes; manual selection retains existing review. Scan/verification cancellation increments operation serial and rejects stale worker completions before any consent request. It does not revoke an Android consent already issued; Android confirmation controls that request. No automatic destructive operation. Android regression validation pending.


### RC6 — settings and cache boundaries
Appearance draft stored only in Activity state until explicit save. Portable preference schema remains exactly seven fields, strict UTF-8/JSON and type validation, size limit, no PIN, biometric keys, media, permissions or destructive trash policy. Export uses saved values only. Import presents differences and requires confirmation; no automatic application. Shared public RAM thumbnail eviction and public index regeneration separate; no private directory traversal or deletion. Privacy switch remains an independently confirmed setting. No network or new permissions. Device/SAF validation pending.
