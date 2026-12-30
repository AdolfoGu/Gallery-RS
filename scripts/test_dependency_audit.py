import unittest
from dependency_audit import scan, inventory

class AuditTests(unittest.TestCase):
    def setUp(self):
        self.items=[{"ecosystem":"crates.io","name":"x","version":"1.0.0"},{"ecosystem":"Maven","name":"a:b","version":"2"}]
    def test_complete(self):
        r=scan(self.items,lambda q: {"results":[{},{"vulns":[{"id":"TEST-1"}]}]})
        self.assertEqual(r[0]["advisories"],[])
        self.assertEqual(r[1]["advisories"],["TEST-1"])
    def test_pagination(self):
        def request(q):
            if len(q)==2: return {"results":[{"next_page_token":"next","vulns":[{"id":"A"}]},{}]}
            self.assertEqual(q[0]["page_token"],"next")
            return {"results":[{"vulns":[{"id":"B"}]}]}
        self.assertEqual(scan(self.items,request)[0]["advisories"],["A","B"])
    def test_incomplete(self):
        with self.assertRaises(ValueError): scan(self.items,lambda q: {"results":[{}]})
    def test_repeated_token(self):
        with self.assertRaises(ValueError): scan(self.items[:1],lambda q: {"results":[{"next_page_token":"same"}]})
    def test_scope(self):
        with self.assertRaises(ValueError): inventory({"packages":[]},{"components":[]})
