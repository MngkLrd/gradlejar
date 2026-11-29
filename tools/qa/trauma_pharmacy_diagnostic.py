import hashlib, io, json, os, pathlib, subprocess, zipfile
from tools.qa import server

PINS=[[15307789434,"jar-worldlogic_trauma-1.21.1-neoforge-0.10.0-0","worldlogic_trauma-neoforge-mc1.21.1-0.10.0.jar","b4c8c676acde8d7900bc9fe86e6ceef579cc1459ae840e674cc6fecf39e8bf77"],[15254721484,"jar-worldlogic-1.21.1-neoforge-1.5.1-0","worldlogic-neoforge-mc1.21.1-1.5.1.jar","a966fb939988e794586cd6a1ea18fafe340296447b67ef8a9827963328e20548"],[15255520963,"terrarian-1.8.0-core-1.5.1-NOT-RELEASE","worldlogicterrain-neoforge-mc1.21.1-1.8.0.jar","b4ec185cd6d24a6d42789c1222b7b8f873b2f9fc0e37c88e3b671e84f7dbd71b"],[15302288821,"jar-worldlogic_thermal-1.21.1-neoforge-0.13.0-0","worldlogic_thermal-neoforge-mc1.21.1-0.13.0.jar","325c22ae43db67c2fa4771e1ca37e62ecab1d976d9a4b7edf3f2fbefb892b6b3"],[15255207253,"qa-candidate-NOT-RELEASE-0-1","hydration-neoforge-mc1.21.1-0.6.0.jar","b9a46895804d5fcba39d9df0107900c1c6544f1a6e07356bf04b1eb85dc2982c"]]
kind=os.environ["PHARMACY_PEERS"]
assert kind in ("botany","all")
root=pathlib.Path("pharmacy-peer-candidates")
root.mkdir()
report={"kind":"trauma-pharmacy-peer-diagnostic","eligible":False,"status":"failed","peers":kind,"checks":[],"pins":[]}
repo=os.environ["GITHUB_REPOSITORY"]

def gh(path):
    return subprocess.check_output(["gh","api",path])

def get(pin):
    aid,artifact_name,jar_name,digest=pin
    meta=json.loads(gh(f"repos/{repo}/actions/artifacts/{aid}"))
    assert meta["id"]==aid and meta["name"]==artifact_name and not meta["expired"],meta
    data=gh(f"repos/{repo}/actions/artifacts/{aid}/zip")
    if meta.get("digest"):
        assert hashlib.sha256(data).hexdigest()==meta["digest"].removeprefix("sha256:")
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        matches=[n for n in z.namelist() if pathlib.PurePosixPath(n).name==jar_name]
        assert len(matches)==1,(jar_name,matches)
        dest=root/jar_name
        dest.write_bytes(z.read(matches[0]))
    assert hashlib.sha256(dest.read_bytes()).hexdigest()==digest,jar_name
    report["pins"].append({"artifact":aid,"jar":jar_name,"sha256":digest,"head":meta.get("workflow_run",{}).get("head_sha")})
    return dest

try:
    jars=[get(pin) for pin in PINS[:4 if kind=="botany" else 5]]
    profile=json.loads(pathlib.Path("projects/worldlogic-trauma-1.21.1-neoforge/build-profile.json").read_text())
    qa=dict(profile["qa"])
    qa.pop("dependencies",None)
    suites=[("pharmacy","tools/qa/scenarios/trauma-pharmacy-peer-diagnostic.json")]
    if kind=="all":
        suites.append(("hydration-reverse","tools/qa/scenarios/trauma-pharmacy-hydration-diagnostic.json"))
    server.run(profile,qa,jars[0],"pharmacy-peer-runtime",report,extra_jars=jars[1:],scenarios=suites)
    report["status"]="passed-diagnostic-only"
finally:
    pathlib.Path("pharmacy-peer-report.json").write_text(json.dumps(report,indent=2))
