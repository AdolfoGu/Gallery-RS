"""Local RC8 acceptance ledger. Arithmetic and evidence presence, not certification."""
import argparse
import hashlib
import json
import math
import pathlib
import re
import statistics

VIEWS = ("gallery", "albums", "favorites", "search", "viewer", "video",
         "editor", "metadata", "vault", "trash", "cleaner", "settings")
AXES = ("clarity", "interaction", "consistency", "accessibility")
METRICS = ("cold_start_ms", "scroll_jank_percent", "peak_pss_kib", "viewer_return_ms")
REVIEWS = ("lint_triage", "upgrade_same_signature", "permissions", "privacy",
           "compatibility", "accessibility", "local_license_review",
           "advisory_review", "host_performance")
REPORTS = ("GRADLE-REPORT.txt", "APK-SIGNATURE.txt", "APK-ALIGNMENT.txt",
           "APK-PERMISSIONS.txt", "APK-VERIFICATION.txt", "PERFORMANCE.csv",
           "DEPENDENCIES.json", "LICENSE-EVIDENCE.json", "VULNERABILITIES.json")

def artifact_identity(folder):
    folder = pathlib.Path(folder)
    info = dict(line.split("=", 1) for line in (folder / "BUILD-INFO.txt").read_text(encoding="utf-8").splitlines() if "=" in line)
    commit = info.get("source_commit", "")
    if not re.fullmatch(r"[0-9a-f]{40}", commit) or info.get("artifact_class") != "private_debug":
        raise ValueError("Missing candidate provenance")
    with (folder / "Gallery-RS.apk").open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    recorded = (folder / "Gallery-RS.apk.sha256").read_text(encoding="utf-8").split()
    if not recorded or recorded[0] != digest:
        raise ValueError("APK hash does not match build report")
    return {"commit": commit, "apk_sha256": digest, "class": "private_debug"}

def template(identity):
    return {
        "candidate": identity, "evaluator": "", "device": "", "android": "", "abi": "",
        "scores": {v: {**{a: None for a in AXES}, "evidence": ""} for v in VIEWS},
        "participants": [{"id": "P%02d" % (i+1), "tasks": {v: None for v in VIEWS}, "evidence": ""} for i in range(5)],
        "open_p0": None, "open_p1": None, "originals_lost": None,
        "original_integrity_evidence": "",
        "reviews": {r: {"passed": None, "evidence": ""} for r in REVIEWS},
        "performance": [{"records": n, "same_device_and_fixture": None, "baseline_commit": "",
                         "evidence": "", "regression_review": "",
                         "metrics": {m: {"baseline": [], "candidate": []} for m in METRICS}}
                        for n in (1000, 10000)]
    }

def nonempty(value):
    return isinstance(value, str) and bool(value.strip())

def numeric(value, low, high):
    return type(value) in (int, float) and math.isfinite(value) and low <= value <= high

def evaluate(data, folder):
    errors = []
    def require(ok, message):
        if not ok:
            errors.append(message)
    identity = artifact_identity(folder)
    require(data["candidate"] == identity, "Candidate identity mismatch")
    folder = pathlib.Path(folder)
    for name in REPORTS:
        path = folder / name
        require(path.is_file() and path.stat().st_size > 0, "Missing build evidence: " + name)
    for key in ("evaluator", "device", "android", "abi"):
        require(nonempty(data[key]), "Missing metadata: " + key)
    scores = data["scores"]
    require(set(scores) == set(VIEWS), "Expected exactly twelve views")
    means = {}
    for view in VIEWS:
        row = scores.get(view, {})
        valid = all(numeric(row.get(a), 0, 10) for a in AXES)
        require(valid and nonempty(row.get("evidence")), "Missing ratings/evidence: " + view)
        if valid:
            means[view] = statistics.mean(row[a] for a in AXES)
            require(means[view] >= 9, "View below 9: " + view)
    average = statistics.mean(means.values()) if len(means) == len(VIEWS) else None
    require(average is not None and average >= 9.5, "Overall rating below 9.5 or incomplete")
    participants = data["participants"]
    require(len(participants) >= 5, "At least five participants required")
    seen = set()
    passed = total = 0
    for person in participants:
        pid = person["id"]
        require(nonempty(pid) and pid not in seen, "Missing or repeated participant ID")
        seen.add(pid)
        tasks = person["tasks"]
        require(set(tasks) == set(VIEWS) and nonempty(person.get("evidence")), "Incomplete participant evidence: " + str(pid))
        for v in VIEWS:
            status = tasks.get(v)
            require(status in ("unassisted", "assisted", "failed"), "Missing task result: " + str(pid) + "/" + v)
            total += 1
            passed += status == "unassisted"
    rate = passed / total if total else 0
    require(total >= 60 and rate >= .95, "Unassisted task completion below 95% or incomplete")
    for key in ("open_p0", "open_p1", "originals_lost"):
        require(type(data[key]) is int and data[key] == 0, "Must verify zero: " + key)
    require(nonempty(data["original_integrity_evidence"]), "Missing before/after original integrity evidence")
    for review in REVIEWS:
        row = data["reviews"].get(review, {})
        require(row.get("passed") is True and nonempty(row.get("evidence")), "Pending review: " + review)
    rows = data["performance"]
    require(sorted(row["records"] for row in rows) == [1000, 10000], "Need exactly 1k and 10k Android comparisons")
    for row in rows:
        n = row["records"]
        require(row["same_device_and_fixture"] is True and nonempty(row["evidence"]) and
                bool(re.fullmatch(r"[0-9a-f]{40}", row["baseline_commit"])) and row["baseline_commit"] != identity["commit"],
                "Missing comparable baseline: " + str(n))
        regression = False
        for metric in METRICS:
            pair = row["metrics"].get(metric, {})
            before, after = pair.get("baseline", []), pair.get("candidate", [])
            high = 100 if metric == "scroll_jank_percent" else 1e12
            if not all(isinstance(v, list) and len(v) >= 3 and all(numeric(x, 0, high) for x in v) for v in (before, after)):
                errors.append("Missing repetitions: %s/%s" % (n, metric))
                continue
            regression |= statistics.median(after) > statistics.median(before)
        require(not regression or nonempty(row["regression_review"]), "Investigate regression: " + str(n))
    return {"private_acceptance": not errors, "public_release": False,
            "public_blocker": "Neural weights redistribution review and release signing remain separate",
            "ux_average": average, "unassisted": passed, "tasks": total, "blockers": errors}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=("init", "check"))
    parser.add_argument("ledger", type=pathlib.Path)
    parser.add_argument("--artifacts", type=pathlib.Path, required=True)
    args = parser.parse_args()
    try:
        if args.mode == "init":
            with args.ledger.open("x", encoding="utf-8") as out:
                json.dump(template(artifact_identity(args.artifacts)), out, indent=2)
                out.write("\n")
        else:
            report = evaluate(json.loads(args.ledger.read_text(encoding="utf-8")), args.artifacts)
            print(json.dumps(report, indent=2, ensure_ascii=False))
            if not report["private_acceptance"]:
                raise SystemExit(1)
    except (OSError, ValueError, TypeError, KeyError, AttributeError) as error:
        raise SystemExit("Invalid/incomplete RC8 evidence: " + str(error))

if __name__ == "__main__":
    main()
