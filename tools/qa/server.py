"""Install an official loader and run the actual verified JAR in an isolated server."""
import hashlib
import json
import os
import re
import secrets
import shutil
import signal
import socket
import struct
import subprocess
import time
import urllib.request
import urllib.parse
import zipfile
from pathlib import Path
from .common import REGISTRY, ROOT, require, sha256, safe_path


def _runtime_environment():
    """Do not expose the short-lived artifact token to installers or mod code."""
    env=os.environ.copy()
    env.pop("GITHUB_TOKEN",None)
    return env

class _StripAuthorizationOnCrossHostRedirect(urllib.request.HTTPRedirectHandler):
    """Never forward the Actions token to GitHub's signed external artifact URL."""
    def redirect_request(self,req,fp,code,msg,headers,newurl):
        redirected=super().redirect_request(req,fp,code,msg,headers,newurl)
        if redirected is not None:
            source=urllib.parse.urlsplit(req.full_url)
            target=urllib.parse.urlsplit(newurl)
            if (source.scheme,source.netloc)!=(target.scheme,target.netloc):
                redirected.remove_header("Authorization")
                redirected.remove_header("authorization")
        return redirected

def _github_api_headers(token):
    return {
        "User-Agent":"MineMods-QA/2.0",
        "Accept":"application/vnd.github+json",
        "Authorization":"Bearer "+token,
        "X-GitHub-Api-Version":"2022-11-28"
    }

def _github_open(url,token,timeout=30):
    request=urllib.request.Request(url,headers=_github_api_headers(token))
    opener=urllib.request.build_opener(_StripAuthorizationOnCrossHostRedirect())
    return opener.open(request,timeout=timeout)

def download(url,path,expected=None,headers=None):
    require(url.startswith("https://"),"HTTPS required")
    path=Path(path)
    cache=None
    if expected and os.getenv("MINEMODS_DEP_CACHE"):
        cache=Path(os.environ["MINEMODS_DEP_CACHE"])/expected
        cache.parent.mkdir(parents=True,exist_ok=True)
        if cache.is_file() and sha256(cache)==expected and zipfile.is_zipfile(cache):
            shutil.copy2(cache,path)
            return path
    request_headers={"User-Agent":"MineMods-QA/2.0"}
    if headers:
        parsed_url=urllib.parse.urlsplit(url)
        require(parsed_url.scheme=="https" and parsed_url.netloc.lower()=="api.github.com",
                "Authenticated downloads are restricted to the GitHub API")
        request_headers.update(headers)
    request=urllib.request.Request(url,headers=request_headers)
    opener=(urllib.request.build_opener(_StripAuthorizationOnCrossHostRedirect())
            if headers else None)
    response=opener.open(request,timeout=90) if opener else urllib.request.urlopen(request,timeout=90)
    with response as r, path.open("wb") as f:
        shutil.copyfileobj(r,f)
    require(zipfile.is_zipfile(path),"Downloaded file is not a JAR: "+url)
    if expected:
        actual=sha256(path)
        require(actual==expected,"Dependency checksum mismatch: "+path.name+f" expected={expected} actual={actual}")
    if cache is not None: shutil.copy2(path,cache)
    return path

def install_dependency(dep,mods):
    """Install a SHA-pinned dependency from HTTPS or a verified PR-only Actions artifact."""
    name=dep["name"]
    target=Path(mods)/name
    artifact=dep.get("actions_artifact")
    if artifact is None:
        return download(dep["url"],target,dep["sha256"])

    require(isinstance(artifact,dict),"Invalid Actions artifact metadata")
    artifact_id=artifact.get("id")
    run_id=artifact.get("run_id")
    head_sha=artifact.get("head_sha","")
    artifact_name=artifact.get("name","")
    repository=artifact.get("repository_full_name","")
    require(type(artifact_id) is int and artifact_id>0,"Invalid Actions artifact ID")
    require(type(run_id) is int and run_id>0,"Invalid Actions artifact run ID")
    require(isinstance(head_sha,str) and re.fullmatch(r"[a-f0-9]{40}",head_sha) is not None,"Invalid Actions artifact head SHA")
    require(isinstance(artifact_name,str) and artifact_name.strip(),"Missing Actions artifact name")
    require(isinstance(repository,str) and re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+",repository) is not None,
            "Invalid Actions artifact repository")
    expected_url=f"https://api.github.com/repos/{repository}/actions/artifacts/{artifact_id}/zip"
    require(dep["url"]==expected_url,"Actions artifact URL does not match pinned artifact ID")
    token=os.getenv("GITHUB_TOKEN","")
    require(bool(token.strip()),"GITHUB_TOKEN is required to download Actions artifacts; grant actions: read")
    metadata_url=f"https://api.github.com/repos/{repository}/actions/artifacts/{artifact_id}"
    with _github_open(metadata_url,token) as response:
        metadata=json.load(response)
    require(isinstance(metadata,dict),"Invalid GitHub Actions artifact response")
    require(metadata.get("id")==artifact_id,"Actions artifact ID mismatch")
    require(metadata.get("name")==artifact_name,"Actions artifact name mismatch")
    require(metadata.get("expired") is False,"Actions artifact is expired or unavailable")
    require(metadata.get("archive_download_url")==dep["url"],"Actions artifact archive URL mismatch")
    workflow_run=metadata.get("workflow_run")
    require(isinstance(workflow_run,dict),"Actions artifact has no workflow-run provenance")
    require(workflow_run.get("id")==run_id,"Actions artifact workflow run ID mismatch")
    require(workflow_run.get("head_sha")==head_sha,"Actions artifact source commit mismatch")
    repository_id=workflow_run.get("repository_id")
    head_repository_id=workflow_run.get("head_repository_id")
    require(type(repository_id) is int and repository_id>0,"Actions artifact repository ID missing")
    require(head_repository_id==repository_id,
            "Actions artifact must originate from the pinned repository, not a fork")

    archive_path=Path(mods)/("."+name+".artifact.zip")
    try:
        download(dep["url"],archive_path,headers=_github_api_headers(token))
        with zipfile.ZipFile(archive_path) as archive:
            files=[entry for entry in archive.infolist() if not entry.is_dir()]
            jars=[entry for entry in files if entry.filename.endswith(".jar")]
            sidecars=[entry for entry in files if entry.filename==name+".sha256"]
            require(len(jars)==1,"Actions artifact must contain exactly one JAR")
            jar_entry=jars[0]
            require(jar_entry.filename==name,"Actions artifact JAR filename mismatch")
            require(jar_entry.file_size<=128*1024*1024,"Actions artifact JAR exceeds size limit")
            require(len(sidecars)<=1,"Actions artifact contains duplicate checksum sidecars")
            allowed={name}
            if sidecars:
                allowed.add(name+".sha256")
                sidecar=archive.read(sidecars[0]).decode("utf-8",errors="strict").strip().split()
                require(bool(sidecar) and sidecar[0]==dep["sha256"],
                        "Actions artifact checksum sidecar mismatch")
            require({entry.filename for entry in files}==allowed,
                    "Actions artifact contains unexpected files")
            target.write_bytes(archive.read(jar_entry))
        if not zipfile.is_zipfile(target):
            target.unlink(missing_ok=True)
            require(False,"Extracted dependency is not a JAR")
        if sha256(target)!=dep["sha256"]:
            target.unlink(missing_ok=True)
            require(False,"Dependency checksum mismatch: "+name)
        return target
    finally:
        archive_path.unlink(missing_ok=True)

def install(p,q,root,log):
    mc,l,v=p["minecraft"],p["loader"],q["loader_version"]
    if l=="fabric":
        url=f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{v}/{REGISTRY['fabric_installer']}/server/jar"
        download(url,root/"fabric-server-launch.jar")
        return ["java","-Xmx2G","-jar","fabric-server-launch.jar","nogui"]
    if l=="forge" and mc=="1.12.2":
        coord=f"{mc}-{v}"; artifact="forge"; group="net/minecraftforge/forge"
        repo="https://maven.minecraftforge.net"
        installer=download(f"{repo}/{group}/{coord}/{artifact}-{coord}-installer.jar",root/"installer.jar")
        with (log/"installer.log").open("w") as out:
            subprocess.run(["java","-jar",str(installer),"--installServer"],cwd=root,stdout=out,stderr=subprocess.STDOUT,check=True,timeout=420,env=_runtime_environment())
        universal=root/f"forge-{coord}-universal.jar"
        require(universal.is_file(),"Forge 1.12.2 installer did not produce its universal server JAR")
        return ["java","-Xmx2G","-jar",universal.name,"nogui"]
    if l=="forge":
        coord=f"{mc}-{v}"; artifact="forge"; group="net/minecraftforge/forge"
        repo="https://maven.minecraftforge.net"
    elif mc=="1.20.1":
        coord=f"{mc}-{v}"; artifact="forge"; group="net/neoforged/forge"
        repo="https://maven.neoforged.net/releases"
    else:
        coord=v; artifact="neoforge"; group="net/neoforged/neoforge"
        repo="https://maven.neoforged.net/releases"
    installer=download(f"{repo}/{group}/{coord}/{artifact}-{coord}-installer.jar",root/"installer.jar")
    with (log/"installer.log").open("w") as out:
        subprocess.run(["java","-jar",str(installer),"--installServer"],cwd=root,stdout=out,stderr=subprocess.STDOUT,check=True,timeout=420,env=_runtime_environment())
    # The official installer writes run.sh and its version-specific argument file.
    args=root/"libraries"/group/coord/"unix_args.txt"
    if args.is_file(): return ["java","-Xmx2G","@"+str(args.relative_to(root)),"nogui"]
    run=root/"run.sh"
    require(run.is_file(),"Installer did not produce a dedicated server launcher")
    (root/"user_jvm_args.txt").write_text("-Xmx2G\n",encoding="utf-8")
    return ["bash","run.sh","nogui"]

def free_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1",0))
        return s.getsockname()[1]

class Rcon:
    def __init__(self,port,password):
        self.sock=socket.create_connection(("127.0.0.1",port),timeout=5)
        self.sock.settimeout(15)
        try:
            self.send(1,3,password)
            i,t,_=self.receive()
            if t!=2 and i!=-1: i,t,_=self.receive()
            require(i==1 and t==2,"RCON auth failed")
        except BaseException:
            self.close()
            raise
    def exact(self,n):
        data=bytearray()
        while len(data)<n:
            chunk=self.sock.recv(n-len(data))
            if not chunk: raise EOFError("RCON closed")
            data.extend(chunk)
        return bytes(data)
    def send(self,i,t,body):
        b=struct.pack("<ii",i,t)+body.encode()+b"\0\0"
        self.sock.sendall(struct.pack("<i",len(b))+b)
    def receive(self):
        n=struct.unpack("<i",self.exact(4))[0]
        require(10<=n<=4*1024*1024,"Bad RCON packet length")
        b=self.exact(n)
        i,t=struct.unpack("<ii",b[:8])
        return i,t,b[8:-2].decode(errors="replace")
    def cmd(self,command):
        self.send(2,2,command)
        i,t,result=self.receive()
        require(i==2,"RCON request ID mismatch")
        return result
    def close(self):
        self.sock.close()

def scenario_steps(scenario,loader):
    require(isinstance(scenario,dict) and scenario.get("schema")==1,"Invalid scenario schema")
    steps=scenario.get("steps")
    require(isinstance(steps,list) and 1<=len(steps)<=250,"Scenario must contain 1..250 steps")
    active=[]
    for step in steps:
        require(isinstance(step,dict),"Invalid scenario step")
        if "loaders" in step and loader not in step["loaders"]: continue
        if "wait" in step:
            require(set(step)<={"wait","loaders"} and isinstance(step["wait"],(int,float)) and 0<=step["wait"]<=30,"Invalid wait")
        else:
            require(isinstance(step.get("command"),str) and 0<len(step["command"])<=1000 and "\n" not in step["command"],"Invalid RCON command")
            require(step["command"].split()[0].lower() not in ("stop","op","deop","ban","pardon","whitelist"),"Command not allowed in QA scenario")
            for key in ("expect","reject"):
                if key in step: re.compile(step[key],re.I)
            require("expect" in step or "reject" in step,"Every command needs an explicit expectation")
        active.append(step)
    require(sum("expect" in s and s.get("assertion",False) for s in active)>=1,"Scenario needs positive gameplay assertions for this loader")
    require(sum(s.get("wait",0) for s in active)<=150,"Scenario wait budget exceeded")
    return active

def play(rcon,steps,report,suite=None):
    start=len(report['checks'])
    for step in steps:
        if "wait" in step:
            time.sleep(step["wait"])
            continue
        result=rcon.cmd(step["command"])
        ok=("expect" not in step or re.search(step["expect"],result,re.I)) and ("reject" not in step or not re.search(step["reject"],result,re.I))
        row={"name":step.get("name",step["command"]),"command":step["command"],"result":result[:1500],"passed":bool(ok),"assertion":bool(step.get("assertion",False))}
        if suite is not None: row["suite"]=suite
        report["checks"].append(row)
        print("QA",row["name"],"=>",result,flush=True)
        require(ok,"Scenario assertion failed: "+row["name"]+" => "+result)
    require(any(c.get("assertion") and c["passed"] for c in report["checks"][start:]),"No scenario assertions executed")

FATAL=re.compile(r"Failed to load registries|Errors in currently selected data packs|Exception in server tick loop|A critical error occurred|MixinApplyError|InvalidInjectionException|Failed to start the minecraft server",re.I)
def run(p,q,jar,work,report,*,extra_jars=(),scenarios=None,after_suites=None,diagnostic_baseline=None):
    work=Path(work).resolve()
    work.mkdir(parents=True,exist_ok=True)
    root=work/"server"
    require(not root.exists(),"QA server directory already exists; use a fresh directory")
    root.mkdir()
    logs=work/"logs"; logs.mkdir()
    if scenarios is None:
        scenarios=[(p["slug"],q["scenario"])]
    suites=[(label,scenario_steps(json.loads(safe_path(ROOT,path).read_text("utf-8")),p["loader"])) for label,path in scenarios]
    require(suites and len({label for label,_ in suites})==len(suites),"Missing or duplicate scenario suites")
    require(diagnostic_baseline in (None,"vanilla","loader-only"),"Invalid diagnostic baseline")
    if diagnostic_baseline:
        require(jar is None and not extra_jars and not q.get("dependencies"),"Baseline must not install any mods or dependencies")
        require(report.get("kind")=="p5-benchmark-phase" and report.get("eligible") is False,"Baseline cannot be used for release certification")
    else:
        require(jar is not None,"Production JAR required")
    if diagnostic_baseline=="vanilla":
        from .api_diff import official
        official_jar,official_sha1=official(p["minecraft"],work/"official-cache")
        shutil.copy2(official_jar,root/"vanilla-server.jar")
        report["official_server_sha1"]=official_sha1
        cmd=["java","-Xmx2G","-jar","vanilla-server.jar","nogui"]
    else:
        cmd=install(p,q,root,logs)
    mods=root/"mods"; mods.mkdir(exist_ok=True)
    installed={}
    if jar is not None:
        shutil.copy2(jar,mods/Path(jar).name)
        require(sha256(mods/Path(jar).name)==sha256(jar),"Installed JAR checksum mismatch")
        installed[Path(jar).name]=sha256(jar)
    for extra in extra_jars:
        extra=Path(extra)
        require(extra.is_file() and extra.name.endswith(".jar") and extra.name not in installed,"Missing or duplicate pack JAR")
        shutil.copy2(extra,mods/extra.name)
        require(sha256(mods/extra.name)==sha256(extra),"Installed pack JAR checksum mismatch")
        installed[extra.name]=sha256(extra)
    dependency_provenance=[]
    for dep in q.get("dependencies",[]):
        require(dep["name"] not in installed,"Duplicate dependency JAR: "+dep["name"])
        installed_path=install_dependency(dep,mods)
        installed[dep["name"]]=sha256(installed_path)
        if dep.get("actions_artifact"):
            dependency_provenance.append({
                "name":dep["name"],
                "sha256":installed[dep["name"]],
                "artifact_id":dep["actions_artifact"]["id"],
                "run_id":dep["actions_artifact"]["run_id"],
                "head_sha":dep["actions_artifact"]["head_sha"],
                "artifact_name":dep["actions_artifact"]["name"],
                "repository_full_name":dep["actions_artifact"]["repository_full_name"]
            })
    report["installed_jars"]=installed
    if dependency_provenance:
        report["dependency_provenance"]=dependency_provenance
    # The token is needed only for artifact retrieval, never by loader/mod/player subprocesses.
    os.environ.pop("GITHUB_TOKEN",None)
    password=secrets.token_hex(18); port=free_port(); rport=free_port()
    while port==rport: rport=free_port()
    (root/"eula.txt").write_text("eula=true\n")
    level_type="FLAT" if p["minecraft"]=="1.12.2" else "minecraft:flat"
    (root/"server.properties").write_text("\n".join([
        "online-mode=false","server-ip=127.0.0.1",f"server-port={port}","enable-rcon=true",f"rcon.port={rport}",f"rcon.password={password}",
        "level-name=qa-world","level-seed=824681",f"level-type={level_type}","view-distance=3","simulation-distance=3",
        "spawn-protection=0","max-tick-time=-1","white-list=false","motd=MineMods isolated CI world",""
    ]))
    log=logs/"server.log"
    conn=None
    with log.open("w") as out:
        proc=subprocess.Popen(cmd,cwd=root,stdin=subprocess.DEVNULL,stdout=out,stderr=subprocess.STDOUT,start_new_session=True,env=_runtime_environment())
        try:
            deadline=time.monotonic()+240
            while time.monotonic()<deadline:
                contents=log.read_text(errors="replace")
                if proc.poll() is not None: raise RuntimeError("Server exited before startup: "+str(proc.returncode))
                if FATAL.search(contents): raise RuntimeError("Fatal Minecraft startup log; inspect server.log")
                if "Done (" in contents:
                    try: conn=Rcon(rport,password);break
                    except (OSError,EOFError): pass
                time.sleep(1)
            require(conn is not None,"Production server or RCON did not start")
            report["qa_level"]=3
            report["runtime"]=diagnostic_baseline or "production-jar"
            if jar is not None: report["installed_sha256"]=sha256(mods/Path(jar).name)
            for label,steps in suites:
                play(conn,steps,report,label)
            if after_suites is not None:
                after_suites(conn,port,proc,report,work)
            require(not FATAL.search(log.read_text(errors="replace")),"Fatal Minecraft error during scenario")
            try: conn.cmd("stop")
            except (OSError,EOFError): pass
            conn.close();conn=None
            proc.wait(timeout=40)
            require(proc.returncode==0,"Server failed clean shutdown")
            require(not FATAL.search(log.read_text(errors="replace")),"Fatal Minecraft error during shutdown")
            report["qa_level"]=0 if diagnostic_baseline else 4
        finally:
            if conn is not None:
                try: conn.cmd("stop")
                except Exception: pass
                conn.close()
            if proc.poll() is None:
                os.killpg(proc.pid,signal.SIGTERM)
                try: proc.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    os.killpg(proc.pid,signal.SIGKILL);proc.wait()
            print(log.read_text(errors="replace")[-12000:],flush=True)
