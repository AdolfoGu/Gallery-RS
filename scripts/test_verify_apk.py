import io
import struct
import unittest
import zipfile
from verify_apk import ALLOWED, EXPECTED, verify_archive, verify_permissions

def make_apk(wrong_abi=False, extra_lib=False, missing_manifest=False):
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,"w") as z:
        if not missing_manifest:
            z.writestr("AndroidManifest.xml",b"test")
        z.writestr("classes.dex",b"test")
        for abi,(cls,machine) in EXPECTED.items():
            h=bytearray(20)
            h[:4]=b"\x7fELF"
            h[4]=cls; h[5]=1
            struct.pack_into("<H",h,18,0 if wrong_abi else machine)
            z.writestr(f"lib/{abi}/libgallery_core.so",h)
        if extra_lib:
            z.writestr("lib/arm64-v8a/extra.so",b"unexpected")
    buf.seek(0)
    return buf

def permissions_text(values):
    return "\n".join("uses-permission: name='"+p+"'" for p in sorted(values))

class VerifyApkTest(unittest.TestCase):
    def test_good_archive(self):
        verify_archive(make_apk())
    def test_bad_abi(self):
        with self.assertRaises(ValueError):
            verify_archive(make_apk(wrong_abi=True))
    def test_extra_lib(self):
        with self.assertRaises(ValueError):
            verify_archive(make_apk(extra_lib=True))
    def test_missing_manifest(self):
        with self.assertRaises(ValueError):
            verify_archive(make_apk(missing_manifest=True))
    def test_expected_permissions(self):
        verify_permissions(permissions_text(ALLOWED))
    def test_network_permission(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED|{"android.permission.INTERNET"}))
    def test_broad_storage_denied(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED|{"android.permission.MANAGE_EXTERNAL_STORAGE"}))
    def test_live_location_denied(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED|{"android.permission.ACCESS_FINE_LOCATION"}))
    def test_biometric_permission_required(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED-{"android.permission.USE_BIOMETRIC"}))
    def test_wallpaper_permission_required(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED-{"android.permission.SET_WALLPAPER"}))
    def test_missing_permission(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED-{"android.permission.READ_MEDIA_IMAGES"}))

if __name__ == "__main__":
    unittest.main()
