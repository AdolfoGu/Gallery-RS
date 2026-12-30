"""Collect upstream license/notice evidence locally; not a legal clearance report."""
import hashlib
import io
import json
import os
import pathlib
import re
import sys
import zipfile

MAX_TEXT = 1024 * 1024
MAX_NESTED = 32 * 1024 * 1024
MAX_MEMBERS = 100000
MAX_TOTAL = 64 * 1024 * 1024

def is_notice(name):
    base = name.rsplit("/", 1)[-1]
    return bool(re.match(r"^(licen[cs]es?|notice|copying|copyright|unlicense|third[-_ ]party[-_ ](?:licenses?|notices?))(?:[._ -].*)?$", base, re.I))

def digest(data):
    return hashlib.sha256(data).hexdigest()

def archive_hash(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(65536), b""):
            h.update(block)
    return h.hexdigest()

def zip_notices(archive, nested=True):
    """Read selected entries as bytes; never extract archive-controlled paths."""
    with zipfile.ZipFile(archive) as z:
        infos = z.infolist()
        if len(infos) > MAX_MEMBERS:
            raise ValueError("archive member limit")
        for info in infos:
            if info.is_dir():
                continue
            if is_notice(info.filename):
                if info.file_size > MAX_TEXT:
                    raise ValueError("license text exceeds limit")
                with z.open(info) as f:
                    data = f.read(MAX_TEXT + 1)
                if len(data) > MAX_TEXT:
                    raise ValueError("license text exceeds limit")
                yield info.filename, data
            elif nested and info.filename.lower().endswith(".jar"):
                if info.file_size > MAX_NESTED:
                    raise ValueError("nested jar exceeds limit")
                with z.open(info) as f:
                    data = f.read(MAX_NESTED + 1)
                if len(data) > MAX_NESTED:
                    raise ValueError("nested jar exceeds limit")
                for name, content in zip_notices(io.BytesIO(data), False):
                    yield info.filename + "!/" + name, content

def cargo_notices(pkg):
    root = pathlib.Path(pkg["manifest_path"]).parent.resolve()
    paths = {p for p in root.iterdir() if p.is_file() and is_notice(p.name)}
    for sub in ("LICENSES", "licenses"):
        d = root / sub
        if d.is_dir():
            paths.update(p for p in d.iterdir() if p.is_file())
    if pkg.get("license_file"):
        paths.add(root / pkg["license_file"])
    for p in sorted(paths):
        resolved = p.resolve()
        if not resolved.is_relative_to(root) or not resolved.is_file():
            raise ValueError("license path outside crate")
        if resolved.stat().st_size > MAX_TEXT:
            raise ValueError("license text exceeds limit")
        yield resolved.relative_to(root).as_posix(), resolved.read_bytes()

def collect(cargo, artifacts, inventory, dest):
    components = inventory["components"]
    registry = {(p["name"], p["version"]): p for p in cargo["packages"] if p.get("source")}
    local = {}
    for a in artifacts:
        local.setdefault((a["name"], a["version"], a["sha256"]), pathlib.Path(a["path"]))
    report = {"source_commit": inventory.get("source_commit", "unknown"),
              "status": "manual_review_required",
              "coverage": "all resolved Maven scopes and all Cargo lock targets; not proof of APK contents or complete license compliance",
              "components": []}
    total = 0
    with zipfile.ZipFile(dest / "LICENSE-EVIDENCE.zip", "w", zipfile.ZIP_DEFLATED) as out:
        for index, p in enumerate(components):
            row = {k:p[k] for k in ("ecosystem","name","version","scopes","licenses")}
            row.update(texts=[], issues=[])
            seen = set()
            def add(origin, data):
                nonlocal total
                if not data:
                    return
                sha = digest(data)
                if sha in seen:
                    return
                if total + len(data) > MAX_TOTAL:
                    raise ValueError("total evidence limit")
                seen.add(sha)
                total += len(data)
                # Generated ZIP entry names only, never upstream paths.
                target = f"components/{index:03d}/{len(row['texts']):03d}-{sha[:16]}.txt"
                out.writestr(target, data)
                row["texts"].append({"origin": origin, "entry": target, "sha256": sha})
            if p["ecosystem"] == "crates.io":
                try:
                    for name, data in cargo_notices(registry[p["name"],p["version"]]):
                        add(name, data)
                except (OSError, ValueError, KeyError) as e:
                    row["issues"].append("crate evidence: " + type(e).__name__)
            else:
                for a in p["artifacts"]:
                    try:
                        path = local[p["name"],p["version"],a["sha256"]]
                        if archive_hash(path) != a["sha256"]:
                            raise ValueError("artifact digest mismatch")
                        if zipfile.is_zipfile(path):
                            for name, data in zip_notices(path):
                                add(a["file"] + "!/" + name, data)
                    except (OSError, ValueError, KeyError, zipfile.BadZipFile, RuntimeError, NotImplementedError) as e:
                        row["issues"].append(a["file"] + ": " + type(e).__name__)
            if not row["texts"]:
                row["issues"].append("No embedded/local license text found; inspect upstream source or parent POM")
            if not row["licenses"]:
                row["issues"].append("No explicit license declaration in inventory; verify upstream")
            report["components"].append(row)
        report["with_text"] = sum(bool(p["texts"]) for p in report["components"])
        report["without_text"] = len(components) - report["with_text"]
        report["with_issues"] = sum(bool(p["issues"]) for p in report["components"])
        encoded = json.dumps(report, ensure_ascii=False, indent=2) + "\n"
        out.writestr("INDEX.json", encoded)
    (dest / "LICENSE-EVIDENCE.json").write_text(encoded, encoding="utf-8")
    return report

def main():
    if len(sys.argv) != 5:
        raise SystemExit("license_evidence.py CARGO_METADATA LOCAL_ARTIFACTS DEPENDENCIES OUTPUT")
    cargo, artifacts, inventory = (json.loads(pathlib.Path(x).read_text(encoding="utf-8")) for x in sys.argv[1:4])
    report = collect(cargo, artifacts, inventory, pathlib.Path(sys.argv[4]))
    print(f"License evidence: {report['with_text']} with local texts, {report['without_text']} without; manual review required")

if __name__ == "__main__":
    main()
