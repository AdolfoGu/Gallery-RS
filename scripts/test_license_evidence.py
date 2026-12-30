import io
import json
import pathlib
import tempfile
import unittest
import zipfile
from license_evidence import collect, digest, zip_notices, is_notice

class LicenseEvidenceTest(unittest.TestCase):
    def test_names(self):
        self.assertTrue(is_notice("META-INF/LICENSE.txt"))
        self.assertTrue(is_notice("LICENSE-MIT"))
        self.assertFalse(is_notice("LICENSEHelper.class"))
    def test_nested(self):
        inner = io.BytesIO()
        with zipfile.ZipFile(inner, "w") as z:
            z.writestr("META-INF/NOTICE", b"notice")
        outer = io.BytesIO()
        with zipfile.ZipFile(outer, "w") as z:
            z.writestr("classes.jar", inner.getvalue())
            z.writestr("../LICENSE", b"license")
        self.assertEqual(dict(zip_notices(outer)), {"classes.jar!/META-INF/NOTICE":b"notice","../LICENSE":b"license"})
    def test_collect(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            artifact = root/"example.jar"
            with zipfile.ZipFile(artifact, "w") as z:
                z.writestr("../LICENSE", b"sample")
            sha = digest(artifact.read_bytes())
            inv = {"source_commit":"fixture","components":[{"ecosystem":"Maven","name":"g:a","version":"1","scopes":["debugRuntime"],"licenses":[],"artifacts":[{"file":"example.jar","sha256":sha}]}]}
            report = collect({"packages":[]},[{"name":"g:a","version":"1","sha256":sha,"path":str(artifact)}],inv,root)
            self.assertEqual(report["with_text"],1)
            self.assertEqual(report["with_issues"],1)
            with zipfile.ZipFile(root/"LICENSE-EVIDENCE.zip") as z:
                self.assertFalse(any(".." in n for n in z.namelist()))
                self.assertEqual(z.read(report["components"][0]["texts"][0]["entry"]),b"sample")
            self.assertEqual(json.loads((root/"LICENSE-EVIDENCE.json").read_text())["status"],"manual_review_required")
