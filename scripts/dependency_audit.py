"""Local dependency inventory and optional OSV query. No runtime app networking."""
import csv
import datetime
import json
import os
import pathlib
import sys
import urllib.request

def inventory(cargo, gradle):
    result = []
    for p in cargo["packages"]:
        if p.get("source") is None:
            continue
        if not p["source"].startswith("registry+https://github.com/rust-lang/crates.io-index"):
            raise ValueError("Unexpected Cargo dependency source")
        result.append(dict(ecosystem="crates.io", name=p["name"], version=p["version"],
                           scopes=["cargo-lock-all-targets"], licenses=[p["license"]] if p.get("license") else [],
                           license_file=p.get("license_file"), evidence="Cargo metadata"))
    for p in gradle["components"]:
        result.append(dict(ecosystem="Maven", name=p["name"], version=p["version"],
                           scopes=sorted(p["scopes"]), licenses=[x["name"] for x in p["licenses"] if x["name"]],
                           license_urls=[x["url"] for x in p["licenses"] if x["url"]],
                           evidence=p["pomStatus"], artifacts=p["artifacts"]))
    result.sort(key=lambda p:(p["ecosystem"],p["name"],p["version"]))
    keys=[(p["ecosystem"],p["name"],p["version"]) for p in result]
    if not result or len(keys)!=len(set(keys)):
        raise ValueError("Empty or duplicate inventory")
    if not any(p["ecosystem"]=="crates.io" for p in result) or not any("debugRuntime" in p["scopes"] for p in result):
        raise ValueError("Missing runtime scope")
    if not any("buildTools" in p["scopes"] for p in result):
        raise ValueError("Missing Gradle build tools scope")
    return result

def query_batch(queries):
    data=json.dumps({"queries":queries}).encode("utf-8")
    request=urllib.request.Request("https://api.osv.dev/v1/querybatch", data=data,
                                  headers={"Content-Type":"application/json","User-Agent":"Gallery-RS-local-audit/1"})
    with urllib.request.urlopen(request,timeout=40) as response:
        raw=response.read(8*1024*1024+1)
    if len(raw)>8*1024*1024:
        raise ValueError("Oversized OSV response")
    return json.loads(raw)

def scan(components, request=query_batch):
    results=[]
    for start in range(0,len(components),100):
        batch=components[start:start+100]
        queries=[{"package":{"ecosystem":p["ecosystem"],"name":p["name"]},"version":p["version"]} for p in batch]
        pending=list(range(len(batch)))
        ids=[set() for _ in batch]
        tokens=[set() for _ in batch]
        for _ in range(100):
            if not pending: break
            response=request([queries[i] for i in pending])
            rows=response.get("results")
            if not isinstance(rows,list) or len(rows)!=len(pending): raise ValueError("Incomplete OSV batch")
            next_pending=[]
            for i,row in zip(pending,rows):
                if not isinstance(row,dict) or "error" in row: raise ValueError("Invalid OSV result")
                vulns=row.get("vulns",[])
                if not isinstance(vulns,list): raise ValueError("Invalid advisory list")
                for v in vulns:
                    if not isinstance(v,dict) or not isinstance(v.get("id"),str) or not v["id"]: raise ValueError("Invalid advisory ID")
                    ids[i].add(v["id"])
                token=row.get("next_page_token")
                if token:
                    if not isinstance(token,str) or token in tokens[i]: raise ValueError("Repeated page token")
                    tokens[i].add(token)
                    queries[i]["page_token"]=token
                    next_pending.append(i)
            pending=next_pending
        if pending: raise ValueError("Unfinished OSV pagination")
        for p,advisories in zip(batch,ids):
            results.append(dict(ecosystem=p["ecosystem"],name=p["name"],version=p["version"],advisories=sorted(advisories)))
    return results

def main():
    if len(sys.argv)!=4: raise SystemExit("dependency_audit.py CARGO_METADATA GRADLE_INVENTORY OUTPUT")
    cargo,gradle=(json.loads(pathlib.Path(x).read_text(encoding="utf-8")) for x in sys.argv[1:3])
    dest=pathlib.Path(sys.argv[3])
    components=inventory(cargo,gradle)
    def write(name,data):
        (dest/name).write_text(json.dumps(data,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    write("DEPENDENCIES.json",{"source_commit":os.environ.get("GALLERY_SOURCE_COMMIT","unknown"),"docker_image":os.environ.get("GALLERY_DOCKER_IMAGE","unknown"),"components":components})
    with (dest/"LICENSES.csv").open("w",newline="",encoding="utf-8") as f:
        w=csv.writer(f);w.writerow(["ecosystem","name","version","scopes","declared_licenses","evidence"])
        for p in components:
            w.writerow([p["ecosystem"],p["name"],p["version"],";".join(p["scopes"]),";".join(p["licenses"]) or "REVIEW REQUIRED",p["evidence"]])
    report={"source":"https://api.osv.dev/v1/querybatch","source_commit":os.environ.get("GALLERY_SOURCE_COMMIT","unknown"),"utc":datetime.datetime.now(datetime.timezone.utc).isoformat(),"status":"not_run","coverage":"Cargo registry packages (all lock targets) and resolved Maven runtime/build scopes only; not OS, SDK, cargo-ndk or app source","components":len(components),"results":[]}
    if os.environ.get("GALLERY_AUDIT_ONLINE")=="1":
        try:
            report["results"]=scan(components)
            report["status"]="complete"
            report["packages_with_advisories"]=sum(bool(p["advisories"]) for p in report["results"])
        except Exception as e:
            report["status"]="incomplete"
            report["error_type"]=type(e).__name__
            print("WARNING: OSV scan incomplete; release review required",file=sys.stderr)
    write("VULNERABILITIES.json",report)
    print(f"Inventory: {len(components)} components; OSV status: {report['status']}. Review licenses and advisories before release.")

if __name__=="__main__": main()
