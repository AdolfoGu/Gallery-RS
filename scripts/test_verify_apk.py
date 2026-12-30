import io
import hashlib
from unittest.mock import patch
import struct
import unittest
import zipfile
from verify_apk import ALLOWED, EXPECTED, NATIVE, MODEL_PATH, verify_archive, verify_permissions

def make_apk(wrong_abi=False, extra_lib=False, missing_manifest=False, missing_model=False, wrong_model=False, missing_runtime=False):
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,"w") as z:
        if not missing_manifest:
            z.writestr("AndroidManifest.xml",b"test")
        z.writestr("classes.dex",b"test")
        if not missing_model:
            z.writestr(MODEL_PATH,b"bad" if wrong_model else b"test model")
        for lib in sorted(NATIVE):
            if missing_runtime and lib.endswith("libonnxruntime.so"): continue
            abi=lib.split("/")[1]
            cls,machine=EXPECTED[abi]
            h=bytearray(20)
            h[:4]=b"\x7fELF"
            h[4]=cls; h[5]=1
            struct.pack_into("<H",h,18,0 if wrong_abi else machine)
            z.writestr(lib,h)
        if extra_lib:
            z.writestr("lib/arm64-v8a/extra.so",b"unexpected")
    buf.seek(0)
    return buf

def permissions_text(values):
    return "\n".join("uses-permission: name='"+p+"'" for p in sorted(values))

class VerifyApkTest(unittest.TestCase):
    def setUp(self):
        p=patch("verify_apk.MODEL_SHA",hashlib.sha256(b"test model").hexdigest())
        p.start();self.addCleanup(p.stop)
    def test_missing_neural_model(self):
        with self.assertRaises(ValueError): verify_archive(make_apk(missing_model=True))
    def test_corrupt_neural_model(self):
        with self.assertRaises(ValueError): verify_archive(make_apk(wrong_model=True))
    def test_missing_neural_runtime(self):
        with self.assertRaises(ValueError): verify_archive(make_apk(missing_runtime=True))
    def test_public_model_free_archive(self):
        verify_archive(make_apk(missing_model=True), public_release=True)
    def test_public_rejects_embedded_model(self):
        with self.assertRaises(ValueError): verify_archive(make_apk(), public_release=True)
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
    def test_required_export_permissions(self):
        for name in ('WAKE_LOCK','FOREGROUND_SERVICE','FOREGROUND_SERVICE_DATA_SYNC','FOREGROUND_SERVICE_MEDIA_PROCESSING','POST_NOTIFICATIONS'):
            with self.subTest(name=name), self.assertRaises(ValueError):
                verify_permissions(permissions_text(ALLOWED-{'android.permission.'+name}))
    def test_missing_permission(self):
        with self.assertRaises(ValueError):
            verify_permissions(permissions_text(ALLOWED-{"android.permission.READ_MEDIA_IMAGES"}))

if __name__ == "__main__":
    unittest.main()
