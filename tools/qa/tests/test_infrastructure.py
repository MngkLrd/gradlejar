"""Unit tests for QA tooling itself; fixtures are deliberately synthetic, never release JARs."""
import hashlib
import json
import os
import socket
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch
from tools.qa.common import compatibility, qa_config, sha256, REGISTRY
from tools.qa.static import pack_check, validate_jar
from tools.qa.server import Rcon, scenario_steps, play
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
    def test_patchouli_book_namespace_does_not_claim_peer_textures(self):
        from tools.qa.assets import inspect
        with tempfile.TemporaryDirectory() as tmp:
            jar=Path(tmp)/"addon.jar"
            metadata='[[mods]]\nmodId="addon"\n[[dependencies.addon]]\nmodId="core"\ntype="optional"\n'
            with zipfile.ZipFile(jar,"w") as z:
                z.writestr("META-INF/neoforge.mods.toml",metadata)
                z.writestr("assets/core/","")
                z.writestr("assets/core/patchouli_books/field_guide/en_us/entries/addon/start.json","{}")
                z.writestr("assets/addon/models/item/pebble.json",'{"textures":{"layer0":"core:block/limestone","layer1":"addon:item/missing"}}')
                z.writestr("assets/unrelated/patchouli_books/book/en_us/entries/x.json","{}")
                z.writestr("assets/addon/models/item/negative.json",'{"textures":{"layer0":"unrelated:item/missing"}}')
            r=inspect(jar)
            self.assertEqual(len(r["errors"]),2)
            self.assertEqual(len(r["warnings"]),1)
            self.assertIn("assets/core/textures/block/limestone.png",r["warnings"][0]["reason"])
            with zipfile.ZipFile(jar,"a") as z:
                z.writestr("assets/core/models/item/local.json",'{}')
            r=inspect(jar)
            self.assertEqual(len(r["errors"]),3)
            self.assertEqual(len(r["warnings"]),0)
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
