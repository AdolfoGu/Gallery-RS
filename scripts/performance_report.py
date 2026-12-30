"""Validate and convert local Rust benchmark markers. No external dependencies."""
import csv
import pathlib
import sys

PHASES = ("decode_and_catalog", "search_name", "sort_name", "header_json", "all_pages_json", "reconcile_10pct_changed")
SIZES = (1000, 10000)

def parse(text):
    timings, sizes, rss = {}, {}, None
    for line in text.splitlines():
        # Rust test harness may prefix the first marker with the test name.
        for tag in ("GALLERY_BENCH,", "GALLERY_SIZE,", "GALLERY_PEAK_RSS_KIB,"):
            pos = line.find(tag)
            if pos < 0:
                continue
            fields = line[pos:].strip().split(",")
            if tag == "GALLERY_BENCH,":
                if len(fields) != 5:
                    raise ValueError("Malformed timing")
                n, phase, median, maximum = int(fields[1]), fields[2], int(fields[3]), int(fields[4])
                key = (n, phase)
                if key in timings or n not in SIZES or phase not in PHASES or not 0 <= median <= maximum:
                    raise ValueError("Invalid or duplicate timing")
                timings[key] = (median, maximum)
            elif tag == "GALLERY_SIZE,":
                if len(fields) != 4 or fields[2] != "input_json_bytes":
                    raise ValueError("Malformed size")
                n, size = int(fields[1]), int(fields[3])
                if n not in SIZES or n in sizes or size <= 0:
                    raise ValueError("Invalid or duplicate size")
                sizes[n] = size
            else:
                if len(fields) != 2 or rss is not None:
                    raise ValueError("Malformed or duplicate RSS")
                rss = int(fields[1])
                if rss <= 0:
                    raise ValueError("Invalid RSS")
    if set(timings) != {(n,p) for n in SIZES for p in PHASES} or set(sizes) != set(SIZES):
        raise ValueError("Incomplete benchmark")
    return timings, sizes, rss

def main():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: performance_report.py INPUT OUTPUT")
    timings, sizes, rss = parse(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))
    with pathlib.Path(sys.argv[2]).open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(("records", "phase", "median_us", "max_us", "input_json_bytes", "host_process_peak_rss_kib"))
        for n in SIZES:
            for p in PHASES:
                w.writerow((n,p,*timings[n,p],sizes[n],""))
        w.writerow(("", "whole_benchmark_process_peak_rss", "", "", "", "" if rss is None else rss))
    print("Performance baseline CSV generated (host only)")

if __name__ == "__main__":
    main()
