"""Validate the signed APK ZIP, native ABI and declared permissions."""
import argparse
import hashlib
import pathlib
import re
import struct
import zipfile

EXPECTED = {"arm64-v8a": (2, 183), "armeabi-v7a": (1, 40)}
MODEL_PATH = "assets/models/realesr-general-x4v3.onnx"
MODEL_SHA = "7bc44e7f543da864a669e1840e30d82f8ae39ed213507b458415ec472e479aeb"
NATIVE = {f"lib/{abi}/libgallery_core.so" for abi in EXPECTED} | {
    "lib/arm64-v8a/libonnxruntime.so", "lib/arm64-v8a/libonnxruntime4j_jni.so"
}
ALLOWED = {
    "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WAKE_LOCK",  # bounded CPU lock for explicit export
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_DATA_SYNC",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PROCESSING",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.READ_MEDIA_IMAGES",
    "android.permission.READ_MEDIA_VIDEO",
    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
    "android.permission.SET_WALLPAPER",  # explicit user-confirmed static wallpaper
    "android.permission.USE_BIOMETRIC",  # native system authentication, no biometric data access
    "android.permission.MANAGE_MEDIA",  # optional special access
    "android.permission.ACCESS_MEDIA_LOCATION",  # optional embedded media metadata, not live location
    "io.galleryrs.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",  # app-private signature permission, not network/storage access
}

def verify_permissions(text):
    permissions = set()
    for line in text.splitlines():
        if line.strip().startswith("uses-permission"):
            match = re.search(r"name='([^']+)'", line)
            if not match:
                raise ValueError("Malformed aapt permission output")
            permissions.add(match.group(1))
    if permissions != ALLOWED:
        raise ValueError("Unexpected declared permissions: " + str(sorted(permissions ^ ALLOWED)))

def verify_archive(path, public_release=False):
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        if len(names) != len(set(names)) or apk.testzip() is not None:
            raise ValueError("APK ZIP invalid or duplicate entries")
        for name in ("AndroidManifest.xml", "classes.dex"):
            if name not in names:
                raise ValueError("Missing " + name)
        libs = {n for n in names if n.startswith("lib/") and n.endswith(".so")}
        if libs != NATIVE:
            raise ValueError("Unexpected native library ABI set: " + str(sorted(libs ^ NATIVE)))
        if public_release:
            if any(n.lower().endswith((".onnx", ".pth", ".pt")) for n in names):
                raise ValueError("Unresolved neural weights in public APK")
        elif MODEL_PATH not in names or hashlib.sha256(apk.read(MODEL_PATH)).hexdigest() != MODEL_SHA:
            raise ValueError("Missing or invalid neural model")
        for lib in sorted(NATIVE):
            abi=lib.split("/")[1]
            elf_class,machine=EXPECTED[abi]
            with apk.open(lib) as stream:
                header=stream.read(20)
            if len(header) != 20 or header[:4] != b"\x7fELF" or header[4] != elf_class or header[5] != 1 or struct.unpack_from("<H", header, 18)[0] != machine:
                raise ValueError("Invalid ELF architecture: " + abi)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk")
    parser.add_argument("--permissions", required=True, type=pathlib.Path)
    parser.add_argument("--public-release", action="store_true")
    args = parser.parse_args()
    verify_archive(args.apk, public_release=args.public_release)
    verify_permissions(args.permissions.read_text(encoding="utf-8"))
    print("APK archive, native ABI and permission allowlist verification passed")
    print("Public model exclusion verified" if args.public_release else "Private neural model hash verified")

if __name__ == "__main__":
    main()
