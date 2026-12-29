#!/usr/bin/env bash
set -euo pipefail
cd /work
bash -n android/toolchain/compilar.sh
python3 -m py_compile scripts/verify_apk.py
(
  cd /work/core
  if [[ -f Cargo.lock ]]; then lock=(--locked); else cargo generate-lockfile; lock=(--locked); fi
  cargo test "${lock[@]}"
  cargo ndk -t arm64-v8a -t armeabi-v7a --platform 29 -o /work/android/app/src/main/jniLibs build --release "${lock[@]}"
)
gradle -p android --no-daemon :app:assembleDebug :app:lintDebug
apk=android/app/build/outputs/apk/debug/app-debug.apk
apksigner verify --verbose "$apk"
zipalign -c -P 16 4 "$apk"
for abi in arm64-v8a armeabi-v7a; do
  unzip -Z1 "$apk" | grep -Fx "lib/$abi/libgallery_core.so"
done
permissions="$(aapt dump permissions "$apk")"
printf '%s\n' "$permissions"
if grep -Eq 'android[.]permission[.](INTERNET|MANAGE_EXTERNAL_STORAGE|CAMERA|RECORD_AUDIO|ACCESS_FINE_LOCATION|ACCESS_COARSE_LOCATION)' <<< "$permissions"; then
  echo 'Permiso no permitido en Gallery RS' >&2
  exit 1
fi
python3 scripts/verify_apk.py "$apk"
cp core/Cargo.lock /output/Cargo.lock
cp "$apk" /output/Gallery-RS.apk
(cd /output && sha256sum Gallery-RS.apk > Gallery-RS.apk.sha256)
