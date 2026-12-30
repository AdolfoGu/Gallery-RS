import hashlib
import pathlib
import tempfile
import unittest

import rc8_evidence as rc

class EvidenceTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.folder = pathlib.Path(self.tmp.name)
        self.apk = self.folder / "Gallery-RS.apk"
        self.apk.write_bytes(b"synthetic test fixture, not an APK")
        (self.folder / "Gallery-RS.apk.sha256").write_text(hashlib.sha256(self.apk.read_bytes()).hexdigest()+"  Gallery-RS.apk\n")
        (self.folder / "BUILD-INFO.txt").write_text("source_commit="+"a"*40+"\nartifact_class=private_debug\n")
        for name in rc.REPORTS:
            (self.folder / name).write_text("synthetic test evidence")
        self.data = rc.template(rc.artifact_identity(self.folder))

    def complete(self):
        d = self.data
        for key in ("evaluator", "device", "android", "abi", "original_integrity_evidence"):
            d[key] = "synthetic test"
        for row in d["scores"].values():
            row.update({a: 10 for a in rc.AXES}, evidence="synthetic test")
        for p in d["participants"]:
            p["tasks"] = {v: "unassisted" for v in rc.VIEWS}
            p["evidence"] = "synthetic test"
        for key in ("open_p0", "open_p1", "originals_lost"):
            d[key] = 0
        for row in d["reviews"].values():
            row.update(passed=True, evidence="synthetic test")
        for row in d["performance"]:
            row.update(same_device_and_fixture=True, baseline_commit="b"*40, evidence="synthetic test")
            for pair in row["metrics"].values():
                pair.update(baseline=[10,10,10], candidate=[9,9,9])

    def result(self):
        return rc.evaluate(self.data, self.folder)

    def test_blank_is_blocked(self):
        self.assertFalse(self.result()["private_acceptance"])

    def test_complete_synthetic(self):
        self.complete()
        result = self.result()
        self.assertTrue(result["private_acceptance"])
        self.assertFalse(result["public_release"])
        self.assertEqual(result["tasks"], 60)

    def test_view_floor(self):
        self.complete()
        self.data["scores"]["gallery"]["clarity"] = 5
        self.assertFalse(self.result()["private_acceptance"])

    def test_task_threshold(self):
        self.complete()
        for key in rc.VIEWS[:3]:
            self.data["participants"][0]["tasks"][key] = "failed"
        self.assertTrue(self.result()["private_acceptance"])
        self.data["participants"][0]["tasks"][rc.VIEWS[3]] = "assisted"
        self.assertFalse(self.result()["private_acceptance"])

    def test_regression_requires_review(self):
        self.complete()
        self.data["performance"][0]["metrics"]["cold_start_ms"]["candidate"] = [11,11,11]
        self.assertFalse(self.result()["private_acceptance"])

    def test_missing_report(self):
        self.complete()
        (self.folder / rc.REPORTS[0]).unlink()
        self.assertFalse(self.result()["private_acceptance"])

    def test_mismatched_commit(self):
        self.complete()
        self.data["candidate"]["commit"] = "b"*40
        self.assertFalse(self.result()["private_acceptance"])

    def test_tampered_apk(self):
        self.apk.write_bytes(b"changed")
        with self.assertRaises(ValueError):
            self.result()

    def test_original_loss(self):
        self.complete()
        self.data["originals_lost"] = 1
        self.assertFalse(self.result()["private_acceptance"])

if __name__ == "__main__":
    unittest.main()
