"""Validate APK archive and native library architecture (no third-party deps)."""
import argparse
import struct
import zipfile

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk")
    args = parser.parse_args()
    expected = {"arm64-v8a": (2, 183), "armeabi-v7a": (1, 40)}
    with zipfile.ZipFile(args.apk) as apk:
        names = apk.namelist()
        if len(names) != len(set(names)) or apk.testzip() is not None:
            raise SystemExit("APK ZIP invalid or duplicate entries")
        for name in ("AndroidManifest.xml", "classes.dex"):
            if name not in names:
                raise SystemExit("Missing " + name)
        libs = {n for n in names if n.startswith("lib/") and n.endswith("/libgallery_core.so")}
        if libs != {f"lib/{abi}/libgallery_core.so" for abi in expected}:
            raise SystemExit("Unexpected Rust library ABI set: " + str(libs))
        for abi, (elf_class, machine) in expected.items():
            header = apk.read(f"lib/{abi}/libgallery_core.so")[:20]
            if len(header) != 20 or header[:4] != b"\x7fELF" or header[4] != elf_class or header[5] != 1 or struct.unpack_from("<H", header, 18)[0] != machine:
                raise SystemExit("Invalid ELF architecture: " + abi)
    print("APK archive and native ABI verification passed")

if __name__ == "__main__":
    main()
