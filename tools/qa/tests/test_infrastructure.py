"""Unit tests for QA tooling itself; fixtures are deliberately synthetic, never release JARs."""
import hashlib
import io
import json
import os
import socket
import struct
import tempfile
import unittest
import zipfile
import urllib.request
from pathlib import Path
from unittest.mock import patch
from tools.qa.common import compatibility, qa_config, sha256, REGISTRY, validate_dependency
from tools.qa.static import pack_check, validate_jar
from tools.qa.server import Rcon, scenario_steps, play, install_dependency
from tools.qa import server as qa_server
from tools.qa.bundle import build
from tools.qa.client_approval import approved_candidates
from tools.qa.crash import analyze
from tools.qa.dashboard import render
from tools import plan_builds

class StaticTests(unittest.TestCase):
    def test_pack_formats(self):
        mc=REGISTRY["minecraft"]["26.3"]
        with self.assertRaisesRegex(ValueError,"excludes"):
            pack_check({"pack":{"min_format":[97,1],"max_format":[97,1]}},mc,["data/x/tags/block/a.json"])
        pack_check({"pack":{"min_format":[97,1],"max_format":[121,0]}},mc,["data/x/tags/block/a.json","assets/x/a.json"])
    def jar(self,path,bad=None):
        pack={"pack":{"min_format":[97,1],"max_format":[121,0]}}
        meta={"id":"testmod","version":"1.0.0","depends":{"minecraft":"26.3","fabricloader":">=0.19.5"}}
        with zipfile.ZipFile(path,"w") as z:
            z.writestr("pack.mcmeta",json.dumps(pack))
            z.writestr("fabric.mod.json",json.dumps(meta))
            z.writestr("testmod/Fixture.class",b"\xca\xfe\xba\xbe"+struct.pack(">HH",0,70 if bad=="java" else 69))
            z.writestr("data/testmod/tags/"+("blocks" if bad=="layout" else "block")+"/fixture.json", "{" if bad=="json" else '{"values":["minecraft:glass"]}')
    def test_final_jar_static(self):
        p={"slug":"testmod","version":"1.0.0","minecraft":"26.3","loader":"fabric"}
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)/"testmod-fabric-mc26.3-1.0.0.jar"
            self.jar(path)
            self.assertEqual(validate_jar(path,p)["sha256"],sha256(path))
            for bad in ("java","layout","json"):
                with self.subTest(bad=bad):
                    self.jar(path,bad)
                    with self.assertRaises(ValueError):validate_jar(path,p)
    def test_new_profile_cannot_skip_policy(self):
        with self.assertRaisesRegex(ValueError,"New project"):
            qa_config({"project_dir":"projects/never-enrolled-test-fixture"})
    def test_unsupported_pair(self):
        with self.assertRaises(ValueError):compatibility({"minecraft":"26.3","loader":"quilt"})

class ArtifactDependencyTests(unittest.TestCase):
    def dependency(self,name="worldlogic-neoforge-mc1.21.1-1.5.8.jar"):
        artifact={
            "id":123,
            "run_id":456,
            "head_sha":"a"*40,
            "name":"jar-worldlogic-1.21.1-neoforge-1.5.8-0",
            "repository_full_name":"MngkLrd/gradlejar"
        }
        return {
            "name":name,
            "url":"https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/123/zip",
            "sha256":"0"*64,
            "actions_artifact":artifact
        }

    def test_actions_artifact_is_pull_request_only_and_repo_pinned(self):
        dep=self.dependency()
        with patch.dict(os.environ,{"GITHUB_EVENT_NAME":"pull_request","GITHUB_REPOSITORY":"MngkLrd/gradlejar"},clear=False):
            validate_dependency(dep)
        with patch.dict(os.environ,{"GITHUB_EVENT_NAME":"push","GITHUB_REPOSITORY":"MngkLrd/gradlejar"},clear=False):
            with self.assertRaisesRegex(ValueError,"pull_request diagnostics"):
                validate_dependency(dep)
        with patch.dict(os.environ,{"GITHUB_EVENT_NAME":"pull_request","GITHUB_REPOSITORY":"other/repo"},clear=False):
            with self.assertRaisesRegex(ValueError,"current Build Hub repository"):
                validate_dependency(dep)

    def test_actions_artifact_url_must_match_exact_id(self):
        dep=self.dependency()
        dep["url"]="https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/999/zip"
        with patch.dict(os.environ,{"GITHUB_EVENT_NAME":"pull_request","GITHUB_REPOSITORY":"MngkLrd/gradlejar"},clear=False):
            with self.assertRaisesRegex(ValueError,"pinned artifact ID"):
                validate_dependency(dep)

    def test_install_dependency_checks_run_commit_and_jar_hash(self):
        dep=self.dependency()
        jar_buffer=io.BytesIO()
        with zipfile.ZipFile(jar_buffer,"w") as jar:
            jar.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\n")
        jar_bytes=jar_buffer.getvalue()
        dep["sha256"]=hashlib.sha256(jar_bytes).hexdigest()
        artifact_buffer=io.BytesIO()
        with zipfile.ZipFile(artifact_buffer,"w") as archive:
            archive.writestr(dep["name"],jar_bytes)
        metadata={
            "id":123,
            "name":dep["actions_artifact"]["name"],
            "expired":False,
            "archive_download_url":dep["url"],
            "workflow_run":{"id":456,"head_sha":"a"*40,"repository_id":1425630756,"head_repository_id":1425630756}
        }

        class FakeOpener:
            def __init__(self):
                self.responses=[json.dumps(metadata).encode(),artifact_buffer.getvalue()]
                self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(self.responses.pop(0))

        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,{"GITHUB_TOKEN":"test-token","GITHUB_REPOSITORY":"MngkLrd/gradlejar"},clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            mods=Path(tmp)/"mods"
            mods.mkdir()
            installed=install_dependency(dep,mods)
            self.assertEqual(installed.read_bytes(),jar_bytes)
        self.assertEqual(len(fake.requests),2)
        self.assertTrue(fake.requests[0].full_url.endswith("/actions/artifacts/123"))
        self.assertTrue(fake.requests[1].full_url.endswith("/actions/artifacts/123/zip"))
        for request in fake.requests:
            self.assertEqual(request.get_header("Authorization"),"Bearer test-token")
            self.assertEqual(request.get_header("Accept"),"application/vnd.github+json")

    def test_install_dependency_rejects_wrong_run_before_download(self):
        dep=self.dependency()
        metadata={
            "id":123,
            "name":dep["actions_artifact"]["name"],
            "expired":False,
            "archive_download_url":dep["url"],
            "workflow_run":{"id":999,"head_sha":"a"*40,"repository_id":1425630756,"head_repository_id":1425630756}
        }
        class FakeOpener:
            def __init__(self):
                self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(json.dumps(metadata).encode())
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,{"GITHUB_TOKEN":"test-token"},clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            with self.assertRaisesRegex(ValueError,"workflow run ID mismatch"):
                install_dependency(dep,Path(tmp)/"mods")
        self.assertEqual(len(fake.requests),1)

    def test_install_dependency_rejects_wrong_commit_before_download(self):
        dep=self.dependency()
        metadata={
            "id":123,
            "name":dep["actions_artifact"]["name"],
            "expired":False,
            "archive_download_url":dep["url"],
            "workflow_run":{"id":456,"head_sha":"b"*40,"repository_id":1425630756,"head_repository_id":1425630756}
        }
        class FakeOpener:
            def __init__(self):
                self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(json.dumps(metadata).encode())
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,{"GITHUB_TOKEN":"test-token"},clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            with self.assertRaisesRegex(ValueError,"source commit mismatch"):
                install_dependency(dep,Path(tmp)/"mods")
        self.assertEqual(len(fake.requests),1)

    def test_install_dependency_rejects_fork_artifact(self):
        dep=self.dependency()
        metadata={
            "id":123,
            "name":dep["actions_artifact"]["name"],
            "expired":False,
            "archive_download_url":dep["url"],
            "workflow_run":{"id":456,"head_sha":"a"*40,"repository_id":1425630756,"head_repository_id":999}
        }
        class FakeOpener:
            def __init__(self):
                self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(json.dumps(metadata).encode())
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,{"GITHUB_TOKEN":"test-token"},clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            with self.assertRaisesRegex(ValueError,"not a fork"):
                install_dependency(dep,Path(tmp)/"mods")
        self.assertEqual(len(fake.requests),1)

    def test_install_dependency_rejects_changed_jar_bytes(self):
        dep=self.dependency()
        jar_buffer=io.BytesIO()
        with zipfile.ZipFile(jar_buffer,"w") as jar:
            jar.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\\n")
        jar_bytes=jar_buffer.getvalue()
        artifact_buffer=io.BytesIO()
        with zipfile.ZipFile(artifact_buffer,"w") as archive:
            archive.writestr(dep["name"],jar_bytes)
        metadata={
            "id":123,
            "name":dep["actions_artifact"]["name"],
            "expired":False,
            "archive_download_url":dep["url"],
            "workflow_run":{"id":456,"head_sha":"a"*40,"repository_id":1425630756,"head_repository_id":1425630756}
        }
        class FakeOpener:
            def __init__(self):
                self.responses=[json.dumps(metadata).encode(),artifact_buffer.getvalue()]
            def open(self,request,timeout=30):
                return io.BytesIO(self.responses.pop(0))
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,{"GITHUB_TOKEN":"test-token"},clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            mods=Path(tmp)/"mods"
            mods.mkdir()
            with self.assertRaisesRegex(ValueError,"Dependency checksum mismatch"):
                install_dependency(dep,mods)
            self.assertFalse((mods/dep["name"]).exists())

    def test_runtime_environment_strips_artifact_token(self):
        with patch.dict(os.environ,{"GITHUB_TOKEN":"test-token","PATH":"/usr/bin"},clear=True):
            env=qa_server._runtime_environment()
            self.assertNotIn("GITHUB_TOKEN",env)
            self.assertEqual(env["PATH"],"/usr/bin")

    def test_authenticated_download_refuses_external_hosts(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(ValueError,"restricted to the GitHub API"):
                qa_server.download(
                    "https://example.com/artifact.zip",
                    Path(tmp)/"artifact.zip",
                    headers={"Authorization":"Bearer test-token"}
                )

    def test_cross_host_artifact_redirect_drops_authorization(self):
        request=urllib.request.Request(
            "https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/123/zip",
            headers={"Authorization":"Bearer test-token"}
        )
        redirected=qa_server._StripAuthorizationOnCrossHostRedirect().redirect_request(
            request,None,302,"Found",{},"https://objects.githubusercontent.com/signed-artifact"
        )
        self.assertIsNotNone(redirected)
        self.assertIsNone(redirected.get_header("Authorization"))


class ScenarioTests(unittest.TestCase):
    def test_no_vacuous_pass(self):
        with self.assertRaisesRegex(ValueError,"positive gameplay"):
            scenario_steps({"schema":1,"steps":[{"command":"list","expect":"players"}]},"fabric")
    def test_loader_filter(self):
        s={"schema":1,"steps":[{"command":"list","expect":"players","assertion":True,"loaders":["neoforge"]}]}
        with self.assertRaises(ValueError):scenario_steps(s,"fabric")
        self.assertEqual(len(scenario_steps(s,"neoforge")),1)
    def test_scenario_failure(self):
        class Fake:
            def cmd(self,c):return "Test failed"
        with self.assertRaisesRegex(ValueError,"Scenario assertion failed"):
            play(Fake(),[{"command":"execute if block 1 2 3 minecraft:air","expect":"Test passed","assertion":True}],{"checks":[]})
    def test_rcon_partial_read_and_packet(self):
        a,b=socket.socketpair()
        try:
            r=Rcon.__new__(Rcon);r.sock=a
            payload=struct.pack("<ii",2,0)+b"Test passed\0\0"
            b.sendall(struct.pack("<i",len(payload))+payload)
            self.assertEqual(r.receive(),(2,0,"Test passed"))
        finally:a.close();b.close()

class BundleTests(unittest.TestCase):
    def test_exact_cohort_and_checksum(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);reports=root/"reports";jars=root/"jars";reports.mkdir();jars.mkdir()
            targets=["forge-mc1.20.1","fabric-mc1.20.1"]
            for i,target in enumerate(targets):
                loader=target.split("-")[0];name=f"testmod-{target}-1.0.0.jar"
                with zipfile.ZipFile(jars/name,"w") as z:z.writestr("fixture","data")
                sha=sha256(jars/name)
                r={"schema":1,"mode":"server","slug":"testmod","version":"1.0.0","target":target,"loader":loader,"minecraft":"1.20.1","release_targets":targets,"run_id":"42","commit":"abc","qa_level":4,"eligible":True,"status":"passed","runtime":"production-jar","jar":name,"sha256":sha,"installed_sha256":sha}
                (reports/f"{i}.json").write_text(json.dumps(r))
            result=build(reports,jars,root/"good","42")
            self.assertEqual(result[0]["status"],"passed")
            with zipfile.ZipFile(root/"good"/result[0]["archive"]) as z:
                self.assertEqual(z.namelist(),[f"testmod-{t}-1.0.0.jar" for t in targets])
            with (jars/"testmod-fabric-mc1.20.1-1.0.0.jar").open("ab") as f:f.write(b"changed")
            self.assertEqual(build(reports,jars,root/"bad","42")[0]["status"],"incomplete")
            (reports/"1.json").unlink()
            self.assertEqual(build(reports,jars,root/"partial","42")[0]["status"],"incomplete")

class ClientApprovalTests(unittest.TestCase):
    def test_manual_candidate_hash_and_matrix(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);reports=root/"reports";jars=root/"jars";reports.mkdir();jars.mkdir()
            name="testmod-fabric-mc26.3-1.0.0.jar"
            with zipfile.ZipFile(jars/name,"w") as z:z.writestr("fixture","data")
            sha=sha256(jars/name)
            r={"schema":1,"mode":"client","slug":"testmod","version":"1.0.0","target":"fabric-mc26.3","loader":"fabric","minecraft":"26.3","release_targets":["fabric-mc26.3"],"run_id":"42","run_attempt":"1","commit":"abc","qa_level":2,"eligible":False,"status":"client-candidate-awaiting-validation","jar":name,"sha256":sha}
            (reports/"report.json").write_text(json.dumps(r))
            self.assertEqual(len(approved_candidates(reports,jars,"testmod",{name:sha},"42","1","abc")),1)
            with self.assertRaisesRegex(ValueError,"hash mismatch"):
                approved_candidates(reports,jars,"testmod",{name:"0"*64},"42","1","abc")
            with self.assertRaisesRegex(ValueError,"provenance"):
                approved_candidates(reports,jars,"testmod",{name:sha},"42","2","abc")
            r["release_targets"].append("neoforge-mc26.3")
            (reports/"report.json").write_text(json.dumps(r))
            with self.assertRaisesRegex(ValueError,"Incomplete"):
                approved_candidates(reports,jars,"testmod",{name:sha},"42","1","abc")

class PackTests(unittest.TestCase):
    def test_physics_pack_manifest(self):
        from tools.qa.pack import load_pack
        targets=load_pack("physics")
        self.assertEqual({t["id"] for t in targets},{"fabric-mc26.3","neoforge-mc26.3"})
        for t in targets:self.assertEqual({m["slug"] for m in t["members"]},{"fragileglass","naturalbuoyancy"})
    def test_pack_member_hash_and_provenance(self):
        from tools.qa.pack import resolve_members
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);m={"project":"projects/test","slug":"test","version":"1.0.0","key":"fabric-mc26.3--test","target":"fabric-mc26.3","scenario":"tools/test.json"}
            jar=root/"test.jar";jar.write_bytes(b"fixture")
            r=dict(m,jar=jar.name,sha256=sha256(jar),tree="tree",commit="abc",run_id="42",run_attempt="1")
            (root/"member.json").write_text(json.dumps(r))
            with patch("tools.qa.pack.project_tree",return_value="tree"):
                self.assertEqual(len(resolve_members({"members":[m]},root,"abc","42","1")[0]),1)
                with self.assertRaisesRegex(ValueError,"provenance"):
                    resolve_members({"members":[m]},root,"abc","42","2")
                jar.write_bytes(b"changed")
                with self.assertRaisesRegex(ValueError,"SHA-256"):
                    resolve_members({"members":[m]},root,"abc","42","1")
    def test_scenario_suite_cannot_inherit_previous_pass(self):
        class Fake:
            def cmd(self,c):return "Test passed"
        report={"checks":[{"assertion":True,"passed":True,"suite":"old"}]}
        with self.assertRaisesRegex(ValueError,"No scenario assertions"):
            play(Fake(),[{"command":"list","expect":"Test passed"}],report,"new")
    def test_pack_dashboard_scope(self):
        from tools.qa.dashboard import compatibility_inventory, render_compat
        rows=compatibility_inventory([])
        self.assertEqual({r["target"] for r in rows if r["pack"]=="physics"},{"fabric-mc26.3","neoforge-mc26.3"})
        self.assertTrue(all(r["status"]=="no-recent-evidence" for r in rows))
        self.assertIn("Exact modpack combinations",render_compat(rows,"owner/repo"))
    def test_graphics_diagnostic(self):
        self.assertEqual(analyze("Failed to create backend OpenGL: Couldn't find matching GLX visual")[0]["category"],"graphics")

class P4Tests(unittest.TestCase):
    def test_api_signature_diff(self):
        from tools.qa.api_diff import compare
        a={"super":"Base","interfaces":[],"access":1,"fields":[],"methods":[{"name":"fallOn","descriptor":"(F)V","access":1}]}
        b=dict(a,methods=[{"name":"fallOn","descriptor":"(D)V","access":1}])
        changes=compare({"X":a,"Old":a},{"X":b,"New":b})
        self.assertEqual({x["class"]:x["status"] for x in changes},{"New":"added","Old":"removed","X":"changed"})
        self.assertEqual(changes[2]["changes"]["methods"]["removed"],[("fallOn","(F)V",1)])
    def test_asset_missing_local_reference(self):
        from tools.qa.assets import inspect
        with tempfile.TemporaryDirectory() as tmp:
            jar=Path(tmp)/"test.jar"
            with zipfile.ZipFile(jar,"w") as z:
                z.writestr("assets/test/models/item/a.json",'{"parent":"minecraft:item/generated","textures":{"layer0":"test:item/missing","layer1":"external:item/example"}}')
            r=inspect(jar)
            self.assertEqual(len(r["errors"]),1)
            self.assertEqual(len(r["warnings"]),1)
    def test_performance_parser(self):
        from tools.qa.performance import parse_tick_query,summarize
        self.assertEqual(parse_tick_query("Target tick rate: 20.0\nAverage time per tick: 3.45 ms"),{"mspt":3.45,"target_tps":20.0})
        self.assertIsNone(parse_tick_query("unrecognized")["mspt"])
        self.assertEqual(summarize([{"effective_tps":19},{"effective_tps":21}])["effective_tps"],20)
    def test_known_incident(self):
        self.assertTrue(any(x.get("incident")=="FG-FABRIC-TAGS" for x in analyze("Unknown block tag 'fragileglass:fragile_blocks'")))
    def test_port_audit_read_only(self):
        from tools.qa.port_audit import audit
        r=audit("projects/fragileglass-fabric-1.21.1","26.3")
        self.assertFalse(r["automatic_changes"])
        self.assertTrue(any(x["rule"]=="MC-26-IDENTIFIER" for x in r["findings"]))

class OtherTests(unittest.TestCase):
    def test_diagnostics(self):
        self.assertEqual(analyze("Caused by: org.spongepowered.asm.mixin.injection.throwables.InvalidInjectionException: target")[0]["category"],"mixin")
        self.assertEqual(analyze("java.lang.UnsupportedClassVersionError: A")[0]["category"],"java")
    def test_dashboard_escaping(self):
        s=render([{"slug":"<script>alert(1)</script>","project":"projects/x","version":"1","minecraft":"26.3","loader":"fabric","mode":"server","status":"no-recent-evidence","qa_level":None}],[],"owner/repo")
        self.assertIn("&lt;script&gt;",s)
        self.assertNotIn("<script>alert(1)",s)
    def test_push_range(self):
        with patch.object(plan_builds,"event_payload",return_value={"before":"a"*40}),patch.object(plan_builds,"diff",return_value=["projects/a/build.gradle","projects/b/build.gradle"]) as diff,patch.dict(os.environ,{"GITHUB_EVENT_NAME":"push"}):
            self.assertEqual(plan_builds.changed_paths_from_push(),["projects/a/build.gradle","projects/b/build.gradle"])
            diff.assert_called_once_with("a"*40)
    def test_infra_only_does_not_build_fieldkit(self):
        with patch.object(plan_builds,"known_profiles",return_value=[]):
            self.assertEqual(plan_builds.select_projects("",["tools/qa/crash.py"]),[])
    def test_scenario_watch(self):
        with patch.object(plan_builds,"known_profiles",return_value=[("projects/test",{"qa":{"scenario":"tools/qa/scenarios/test.json"}})]):
            self.assertEqual(plan_builds.select_projects("",["tools/qa/scenarios/test.json"]),["projects/test"])

if __name__=="__main__":unittest.main()


class LegacyForge1122Tests(unittest.TestCase):
    def test_mcmod_info_and_required_tfc_dependency(self):
        import json, struct, tempfile, zipfile
        from pathlib import Path
        from tools.qa.common import sha256
        from tools.qa.static import validate_jar
        with tempfile.TemporaryDirectory() as tmp:
            jar=Path(tmp)/"legacyfixture-forge-mc1.12.2-1.0.0.jar"
            info=[{
                "modid":"legacyfixture",
                "name":"Legacy Fixture",
                "description":"QA fixture",
                "version":"1.0.0",
                "mcversion":"1.12.2",
                "license":"All Rights Reserved",
                "dependencies":[
                    "required-after:forge@[14.23.5.2838,)",
                    "required-after:tfc@[1.7.23.181,)"
                ]
            }]
            with zipfile.ZipFile(jar,"w") as z:
                z.writestr("pack.mcmeta",json.dumps({"pack":{"pack_format":3,"description":"fixture"}}))
                z.writestr("mcmod.info",json.dumps(info))
                z.writestr("legacyfixture/Fixture.class",b"\xca\xfe\xba\xbe"+struct.pack(">HH",0,52))
                z.writestr("assets/legacyfixture/lang/en_us.lang","")
            profile={"slug":"legacyfixture","version":"1.0.0","minecraft":"1.12.2","loader":"forge",
                     "required_mod_dependencies":["tfc"]}
            self.assertEqual(validate_jar(jar,profile)["sha256"],sha256(jar))

    def test_mcmod_info_rejects_optional_tfc(self):
        import json, struct, tempfile, zipfile
        from pathlib import Path
        from tools.qa.static import validate_jar
        with tempfile.TemporaryDirectory() as tmp:
            jar=Path(tmp)/"legacyfixture-forge-mc1.12.2-1.0.0.jar"
            info=[{
                "modid":"legacyfixture","name":"Legacy Fixture","version":"1.0.0","mcversion":"1.12.2",
                "license":"All Rights Reserved","dependencies":["required-after:forge@[14.23.5.2838,)"]
            }]
            with zipfile.ZipFile(jar,"w") as z:
                z.writestr("pack.mcmeta",json.dumps({"pack":{"pack_format":3,"description":"fixture"}}))
                z.writestr("mcmod.info",json.dumps(info))
                z.writestr("legacyfixture/Fixture.class",b"\xca\xfe\xba\xbe"+struct.pack(">HH",0,52))
                z.writestr("assets/legacyfixture/lang/en_us.lang","")
            profile={"slug":"legacyfixture","version":"1.0.0","minecraft":"1.12.2","loader":"forge",
                     "required_mod_dependencies":["tfc"]}
            with self.assertRaisesRegex(ValueError,"mandatory dependency tfc"):
                validate_jar(jar,profile)

    def test_forge_1122_uses_universal_server_jar(self):
        import tempfile
        from pathlib import Path
        from unittest.mock import patch
        from tools.qa import server as qa_server
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)/"server"; root.mkdir()
            logs=Path(tmp)/"logs"; logs.mkdir()
            def fake_download(url,path,expected=None,headers=None):
                Path(path).write_bytes(b"installer")
                return Path(path)
            def fake_installer(args,cwd,stdout,stderr,check,timeout,env):
                (Path(cwd)/"forge-1.12.2-14.23.5.2838-universal.jar").write_bytes(b"server")
            with patch.object(qa_server,"download",side_effect=fake_download), patch.object(qa_server.subprocess,"run",side_effect=fake_installer):
                command=qa_server.install(
                    {"minecraft":"1.12.2","loader":"forge"},
                    {"loader_version":"14.23.5.2838"},root,logs
                )
            self.assertEqual(command,["java","-Xmx2G","-jar","forge-1.12.2-14.23.5.2838-universal.jar","nogui"])


class LegacyJavaProfileTests(unittest.TestCase):
    def test_java8_is_scoped_to_forge_1122_and_gradle_4103(self):
        from tools.resolve_project import validate_toolchain
        validate_toolchain({
            "java": "8",
            "minecraft": "1.12.2",
            "loader": "forge",
            "gradle": "4.10.3"
        })
        with self.assertRaisesRegex(ValueError, "only for Minecraft 1.12.2 Forge"):
            validate_toolchain({
                "java": "8",
                "minecraft": "1.20.1",
                "loader": "forge",
                "gradle": "8.14.3"
            })
        with self.assertRaisesRegex(ValueError, "only for Minecraft 1.12.2 Forge"):
            validate_toolchain({
                "java": "8",
                "minecraft": "1.12.2",
                "loader": "forge",
                "gradle": "9.7.0"
            })


class ProjectScopeTests(unittest.TestCase):
    def test_pr_merge_ref_with_advanced_base_uses_exact_event_range(self):
        from tools.qa import project_scope
        base = "a" * 40
        advanced_base = "b" * 40
        head = "c" * 40
        payload = {"pull_request": {"base": {"sha": base}, "head": {"sha": head}}}
        from subprocess import CalledProcessError
        with patch("tools.qa.project_scope.git", side_effect=[
            f"mergecommit {advanced_base} {head}",
            CalledProcessError(128, ["git", "merge-base"]),
            "",
            "d" * 40
        ]) as mocked:
            self.assertEqual(
                project_scope.pr_range(Path("."), payload),
                ("d" * 40, head)
            )
        self.assertEqual(mocked.call_args_list[2].args[1:], ("fetch", "--no-tags", "--depth=1", "origin", base))

    def test_pr_merge_ref_exact_parents_keeps_fast_path(self):
        from tools.qa import project_scope
        base = "a" * 40
        head = "c" * 40
        payload = {"pull_request": {"base": {"sha": base}, "head": {"sha": head}}}
        with patch("tools.qa.project_scope.git", return_value=f"mergecommit {base} {head}"):
            self.assertEqual(project_scope.pr_range(Path("."), payload), (base, "HEAD"))
