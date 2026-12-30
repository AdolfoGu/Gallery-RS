import unittest
from performance_ab_report import parse, SIZES, PHASES, ADVANCED_PHASES

class PairedReportTest(unittest.TestCase):
    def fixture(self):
        return "\n".join(f"GALLERY_AB,{n},{p},100,80,120,110" for n in SIZES for p in PHASES)
    def test_complete(self):
        self.assertEqual(len(parse(self.fixture())), 10)
        self.assertEqual(parse(self.fixture())[(1000, "search_name")], (100,80,120,110))
    def test_advanced(self):
        fixture = '\n'.join(f'GALLERY_AB,{n},{p},100,80,120,110' for n in SIZES for p in ADVANCED_PHASES)
        self.assertEqual(len(parse(fixture, ADVANCED_PHASES)), 14)
        with self.assertRaises(ValueError):
            parse(fixture)
    def test_duplicate(self):
        with self.assertRaises(ValueError):
            parse(self.fixture()+"\n"+self.fixture().splitlines()[0])
    def test_incomplete(self):
        with self.assertRaises(ValueError):
            parse("\n".join(self.fixture().splitlines()[1:]))
    def test_invalid(self):
        with self.assertRaises(ValueError):
            parse(self.fixture().replace(",100,80,120,110", ",121,80,120,110", 1))

if __name__ == "__main__":
    unittest.main()
