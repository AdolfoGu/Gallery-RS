#!/usr/bin/env bash
set -euo pipefail
cd /work
bash -n android/toolchain/compilar.sh
python3 -m py_compile scripts/verify_apk.py
python3 -m unittest discover -s scripts -p 'test_verify_apk.py'
python3 -m unittest discover -s scripts -p 'test_rc8_evidence.py'
python3 -m unittest discover -s scripts -p 'test_performance_ab_report.py'
mkdir -p /tmp/gallery-java-tests
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/MediaIdentity.java scripts/tests/MediaIdentityTest.java android/app/src/main/java/io/galleryrs/app/LumenMosaic.java scripts/tests/LumenMosaicTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.MediaIdentityTest
java -cp /tmp/gallery-java-tests io.galleryrs.app.LumenMosaicTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/LumenPalette.java scripts/tests/LumenPaletteTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.LumenPaletteTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/WallpaperCrop.java scripts/tests/WallpaperCropTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.WallpaperCropTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/LumenCustomization.java scripts/tests/LumenCustomizationTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.LumenCustomizationTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/AccessibleLayout.java scripts/tests/AccessibleLayoutTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.AccessibleLayoutTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/LumenLanguage.java scripts/tests/LumenLanguageTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.LumenLanguageTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/PhotoTransform.java scripts/tests/PhotoTransformTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.PhotoTransformTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/PhotoCrop.java scripts/tests/PhotoCropTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.PhotoCropTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/CropViewport.java scripts/tests/CropViewportTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.CropViewportTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/FluidPaging.java scripts/tests/FluidPagingTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.FluidPagingTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/VaultPaging.java scripts/tests/VaultPagingTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.VaultPagingTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/PhotoMetadataPolicy.java scripts/tests/PhotoMetadataPolicyTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.PhotoMetadataPolicyTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/WhatsAppMediaName.java scripts/tests/WhatsAppMediaNameTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.WhatsAppMediaNameTest
javac -cp /tmp/gallery-java-tests -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/PhotoExportPlan.java scripts/tests/PhotoExportPlanTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.PhotoExportPlanTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/LumenPngRows.java scripts/tests/LumenPngRowsTest.java
java -Xmx64m -Djava.awt.headless=true -cp /tmp/gallery-java-tests io.galleryrs.app.LumenPngRowsTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/PhotoColor.java scripts/tests/PhotoColorTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.PhotoColorTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/PhotoAdvanced.java scripts/tests/PhotoAdvancedTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.PhotoAdvancedTest
javac -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/CleanerRules.java scripts/tests/CleanerRulesTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.CleanerRulesTest
javac -cp /tmp/gallery-java-tests -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/StorageBatch.java scripts/tests/StorageBatchTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.StorageBatchTest
javac -cp /tmp/gallery-java-tests -d /tmp/gallery-java-tests android/app/src/main/java/io/galleryrs/app/LocalPreferenceRules.java scripts/tests/LocalPreferenceRulesTest.java
java -cp /tmp/gallery-java-tests io.galleryrs.app.LocalPreferenceRulesTest
(
  cd /work/core
  test -f Cargo.lock || { echo 'Falta core/Cargo.lock versionado' >&2; exit 1; }
  cargo test --locked
  # Reproducible host-side measurements, not Android device benchmarks.
  cargo test --release --locked performance_baseline -- --ignored --nocapture --test-threads=1 | tee /output/PERFORMANCE-RAW.txt
  python3 /work/scripts/performance_report.py /output/PERFORMANCE-RAW.txt /output/PERFORMANCE.csv
  cargo test --release --locked performance_paired -- --ignored --nocapture --test-threads=1 | tee /output/PERFORMANCE-AB-RAW.txt
  python3 /work/scripts/performance_ab_report.py /output/PERFORMANCE-AB-RAW.txt /output/PERFORMANCE-AB.csv
  cargo test --release --locked performance_advanced -- --ignored --nocapture --test-threads=1 | tee /output/PERFORMANCE-ADV-RAW.txt
  python3 /work/scripts/performance_ab_report.py /output/PERFORMANCE-ADV-RAW.txt /output/PERFORMANCE-ADV.csv --advanced
  cargo ndk -t arm64-v8a -t armeabi-v7a --platform 29 -o /work/android/app/src/main/jniLibs build --release --locked
  cargo metadata --locked --format-version 1 > /tmp/gallery-cargo-metadata.json
)
public_release="${GALLERY_PUBLIC_RELEASE:-0}"
if [ "$public_release" = 1 ]; then
  test "${GALLERY_AUDIT_ONLINE:-0}" = 1 || { echo 'Public candidate requires online dependency audit' >&2; exit 1; }
  test ! -f android/app/src/main/assets/models/realesr-general-x4v3.onnx
  gradle_args=(-PgalleryPublicRelease=true :app:assembleRelease :app:lintRelease :app:galleryDependencyInventory)
  lint_report=android/app/build/intermediates/lint_intermediate_text_report/release/lintReportRelease/lint-results-release.txt
else
  python3 scripts/prepare_super_resolution.py
  gradle_args=(:app:galleryNeuralSmoke :app:assembleDebug :app:lintDebug :app:galleryDependencyInventory)
  lint_report=android/app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt
fi
# Keep diagnostics even if the build fails; never publish a failed APK.
if gradle -p android --no-daemon "${gradle_args[@]}" 2>&1 | tee /output/GRADLE-REPORT.txt; then
  gradle_status=0
else
  gradle_status=1
fi
if [ -f "$lint_report" ]; then cp "$lint_report" /output/LINT-REPORT.txt; fi
if [ "$gradle_status" -ne 0 ]; then exit "$gradle_status"; fi
python3 -m unittest discover -s scripts -p 'test_dependency_audit.py'
python3 scripts/dependency_audit.py /tmp/gallery-cargo-metadata.json /output/GRADLE-INVENTORY.json /output
python3 -m unittest discover -s scripts -p 'test_license_evidence.py'
python3 scripts/license_evidence.py /tmp/gallery-cargo-metadata.json /tmp/gallery-license-artifacts.json /output/DEPENDENCIES.json /output
dpkg-query -W -f='${Package}\t${Version}\n' > /output/TOOLCHAIN-PACKAGES.tsv
verify_args=()
if [ "$public_release" = 1 ]; then
  # Refuse signing if the dependency report is incomplete or includes advisories.
  python3 -c 'import json; r=json.load(open("/output/VULNERABILITIES.json")); assert r["status"]=="complete" and r["components"]==len(r["results"]) and not any(x["advisories"] for x in r["results"]), "Dependency review required"'
  key=/release-key/lumen-release.p12
  test -n "${GALLERY_RELEASE_PASSWORD:-}" || { echo 'Release password required' >&2; exit 1; }
  if [ ! -f "$key" ]; then
    test "${GALLERY_CREATE_RELEASE_KEY:-0}" = 1 || { echo 'Release key missing; explicit creation required' >&2; exit 1; }
    keytool -genkeypair -storetype PKCS12 -keystore "$key" -alias lumen -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Gallery RS Release' -storepass:env GALLERY_RELEASE_PASSWORD
  fi
  zipalign -P 16 -f 4 android/app/build/outputs/apk/release/app-release-unsigned.apk /tmp/lumen-aligned.apk
  apk=/tmp/lumen-release.apk
  apksigner sign --ks "$key" --ks-type PKCS12 --ks-key-alias lumen --ks-pass env:GALLERY_RELEASE_PASSWORD --key-pass env:GALLERY_RELEASE_PASSWORD --out "$apk" /tmp/lumen-aligned.apk
  verify_args=(--public-release)
  aapt dump badging "$apk" > /output/APK-BADGING.txt
  grep -F "package: name='io.galleryrs.app' versionCode='75' versionName='1.0.0'" /output/APK-BADGING.txt
  if grep -q application-debuggable /output/APK-BADGING.txt; then echo 'Unexpected debuggable APK' >&2; exit 1; fi
else
  apk=android/app/build/outputs/apk/debug/app-debug.apk
fi
apksigner verify --verbose --print-certs "$apk" | tee /output/APK-SIGNATURE.txt
zipalign -c -P 16 4 "$apk" > /output/APK-ALIGNMENT.txt
printf 'zipalign verification passed\n' >> /output/APK-ALIGNMENT.txt
for abi in arm64-v8a armeabi-v7a; do
  unzip -Z1 "$apk" | grep -Fx "lib/$abi/libgallery_core.so"
done
permissions="$(aapt dump permissions "$apk")"
printf '%s\n' "$permissions"
if grep -Eq 'android[.]permission[.](INTERNET|MANAGE_EXTERNAL_STORAGE|CAMERA|RECORD_AUDIO|ACCESS_FINE_LOCATION|ACCESS_COARSE_LOCATION)' <<< "$permissions"; then
  echo 'Permiso no permitido en Gallery RS' >&2
  exit 1
fi
printf '%s\n' "$permissions" > /output/APK-PERMISSIONS.txt
python3 scripts/verify_apk.py "$apk" --permissions /output/APK-PERMISSIONS.txt "${verify_args[@]}" | tee /output/APK-VERIFICATION.txt
{
  printf 'source_commit=%s\n' "${GALLERY_SOURCE_COMMIT:-unknown}"
  printf 'docker_image=%s\n' "${GALLERY_DOCKER_IMAGE:-unknown}"
  if [ "$public_release" = 1 ]; then printf 'artifact_class=public_release_candidate\n'; else printf 'artifact_class=private_debug\n'; fi
  printf 'version_name=1.0.0\nversion_code=75\n'
  rustc --version
  cargo --version
  cargo ndk --version
  java -version 2>&1
  gradle --version
  sha256sum core/Cargo.lock
} > /output/BUILD-INFO.txt
cp core/Cargo.lock /output/Cargo.lock
if [ "$public_release" = 1 ]; then
  cp "$apk" /output/Gallery-RS-v1.0.0.apk
  (cd /output && sha256sum Gallery-RS-v1.0.0.apk > Gallery-RS-v1.0.0.apk.sha256)
else
  cp "$apk" /output/Gallery-RS.apk
  (cd /output && sha256sum Gallery-RS.apk > Gallery-RS.apk.sha256)
  python3 scripts/rc8_evidence.py init /output/RC8-EVIDENCE.template.json --artifacts /output
fi
