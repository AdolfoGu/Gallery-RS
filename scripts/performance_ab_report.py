"""Validate paired Rust host timings without changing the historical CSV."""
import csv
import pathlib
import sys

SIZES = (1000, 10000)
PHASES = ("decode_and_catalog", "search_name", "sort_name", "header_json", "sort_name_shuffled")

ADVANCED_PHASES = ("warm_search", "warm_sort", "warm_album", "warm_combined", "cold_catalog", "all_pages", "reconcile_json")

def parse(text, phases=PHASES):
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
        if key in rows or n not in SIZES or phase not in phases or not (0 <= old <= old_max and 0 <= new <= new_max):
            raise ValueError("Invalid or duplicate paired timing")
        rows[key] = old, new, old_max, new_max
    if set(rows) != {(n, p) for n in SIZES for p in phases}:
        raise ValueError("Incomplete paired benchmark")
    return rows

def main():
    if len(sys.argv) not in (3, 4) or (len(sys.argv) == 4 and sys.argv[3] != "--advanced"):
        raise SystemExit("Usage: performance_ab_report.py INPUT OUTPUT [--advanced]")
    phases = ADVANCED_PHASES if len(sys.argv) == 4 else PHASES
    rows = parse(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"), phases)
    with pathlib.Path(sys.argv[2]).open("w", newline="", encoding="utf-8") as stream:
        w = csv.writer(stream)
        w.writerow(("records", "phase", "reference_median_us", "candidate_median_us", "reference_max_us", "candidate_max_us", "median_reduction_percent"))
        for n in SIZES:
            for phase in phases:
                old, new, old_max, new_max = rows[n, phase]
                reduction = "" if not old else f"{100*(old-new)/old:.2f}"
                w.writerow((n, phase, old, new, old_max, new_max, reduction))
    print("Paired Rust performance CSV generated (host only)")

if __name__ == "__main__":
    main()
