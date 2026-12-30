"""Validate paired Rust host timings without changing the historical CSV."""
import csv
import pathlib
import sys

SIZES = (1000, 10000)
PHASES = ("decode_and_catalog", "search_name", "sort_name", "header_json", "sort_name_shuffled")

def parse(text):
    rows = {}
    for line in text.splitlines():
        pos = line.find("GALLERY_AB,")
        if pos < 0:
            continue
        fields = line[pos:].strip().split(",")
        if len(fields) != 7:
            raise ValueError("Malformed paired benchmark")
        n, phase = int(fields[1]), fields[2]
        old, new, old_max, new_max = map(int, fields[3:])
        key = n, phase
        if key in rows or n not in SIZES or phase not in PHASES or not (0 <= old <= old_max and 0 <= new <= new_max):
            raise ValueError("Invalid or duplicate paired timing")
        rows[key] = old, new, old_max, new_max
    if set(rows) != {(n, p) for n in SIZES for p in PHASES}:
        raise ValueError("Incomplete paired benchmark")
    return rows

def main():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: performance_ab_report.py INPUT OUTPUT")
    rows = parse(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))
    with pathlib.Path(sys.argv[2]).open("w", newline="", encoding="utf-8") as stream:
        w = csv.writer(stream)
        w.writerow(("records", "phase", "reference_median_us", "candidate_median_us", "reference_max_us", "candidate_max_us", "median_reduction_percent"))
        for n in SIZES:
            for phase in PHASES:
                old, new, old_max, new_max = rows[n, phase]
                reduction = "" if not old else f"{100*(old-new)/old:.2f}"
                w.writerow((n, phase, old, new, old_max, new_max, reduction))
    print("Paired Rust performance CSV generated (host only)")

if __name__ == "__main__":
    main()
