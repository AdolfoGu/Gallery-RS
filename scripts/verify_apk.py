"""Validate the signed APK ZIP, native ABI and declared permissions."""
import argparse
import pathlib
import re
import struct
import zipfile

EXPECTED = {"arm64-v8a": (2, 183), "armeabi-v7a": (1, 40)}
ALLOWED = {
    "android.permission.READ_EXTERNAL_STORAGE",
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

def verify_archive(path):
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        if len(names) != len(set(names)) or apk.testzip() is not None:
            raise ValueError("APK ZIP invalid or duplicate entries")
        for name in ("AndroidManifest.xml", "classes.dex"):
            if name not in names:
                raise ValueError("Missing " + name)
        libs = {n for n in names if n.startswith("lib/") and n.endswith(".so")}
        if libs != {f"lib/{abi}/libgallery_core.so" for abi in EXPECTED}:
            raise ValueError("Unexpected Rust library ABI set: " + str(libs))
        for abi, (elf_class, machine) in EXPECTED.items():
            header = apk.read(f"lib/{abi}/libgallery_core.so")[:20]
            if len(header) != 20 or header[:4] != b"\x7fELF" or header[4] != elf_class or header[5] != 1 or struct.unpack_from("<H", header, 18)[0] != machine:
                raise ValueError("Invalid ELF architecture: " + abi)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk")
    parser.add_argument("--permissions", required=True, type=pathlib.Path)
    args = parser.parse_args()
    verify_archive(args.apk)
    verify_permissions(args.permissions.read_text(encoding="utf-8"))
    print("APK archive, native ABI and permission allowlist verification passed")

if __name__ == "__main__":
    main()
