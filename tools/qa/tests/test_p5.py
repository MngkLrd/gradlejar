import hashlib
import io
import json
import tempfile
import unittest
from unittest.mock import patch
import zipfile
from pathlib import Path
from tools.qa.scaffold import generate
from tools.qa.common import qa_config
from tools.qa.scenario_gen import generate as gen_scenario
from tools.qa.compare_perf import differences
from tools.qa.release_prep import prepare
from tools.qa.port_plan import plan,duplicates

class P5Tests(unittest.TestCase):
    def test_all_draft_profiles(self):
        with tempfile.TemporaryDirectory() as tmp:
            out=Path(tmp)/"drafts"
            rows=generate({"id":"testmod","version":"0.1.0","name":"Test","description":"Draft","mode":"server"},out)
            self.assertEqual(len(rows),18)
            self.assertEqual(len({r["target"] for r in rows}),18)
            for row in rows:
                p=out/row["directory"]
                self.assertTrue((p/"build.gradle").is_file())
                self.assertTrue((p/"src/main/resources/pack.mcmeta").is_file())
                with self.assertRaisesRegex(ValueError,"Draft"):
                    qa_config(row["profile"])
            self.assertEqual(json.loads((out/"scenario-draft.json").read_text())["steps"],[])
            with self.assertRaises(ValueError):generate({"id":"testmod","version":"0.1.0","name":"Test","description":"Draft"},out)
    def test_legacy_loader_templates_and_java_split(self):
        with tempfile.TemporaryDirectory() as tmp:
            out=Path(tmp)/"drafts"
            rows=generate({
                "id":"legacytest","version":"0.1.0","name":"Legacy Test",
                "description":"Legacy build fixture","mode":"client",
                "targets":["forge-mc1.12.2","forge-mc1.16.5","fabric-mc1.16.5",
                           "forge-mc1.18.2","fabric-mc1.19.2"]
            },out)
            by_target={row["target"]:row for row in rows}
            p112=by_target["forge-mc1.12.2"]["profile"]
            self.assertEqual((p112["java"],p112["build_java"],p112["gradle"]),("8","8","5.6.4"))
            root112=out/by_target["forge-mc1.12.2"]["directory"]
            self.assertIn("ForgeGradle:3.+",(root112/"build.gradle").read_text())
            self.assertTrue((root112/"src/main/resources/META-INF/mcmod.info").is_file())
            self.assertFalse((root112/"src/main/resources/META-INF/mods.toml").exists())
            p116=by_target["fabric-mc1.16.5"]["profile"]
            self.assertEqual((p116["java"],p116["build_java"]),("8","21"))
            self.assertIn("options.release = 8",(out/by_target["fabric-mc1.16.5"]["directory"]/"build.gradle").read_text())
            self.assertNotIn("fabric-mc1.12.2",by_target)

    def test_build_jdk_is_separate_from_runtime_java(self):
        from tools.resolve_project import read_profile
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            project=root/"projects"/"runtime8-build21"
            project.mkdir(parents=True)
            (project/"settings.gradle").write_text("rootProject.name='fixture'")
            (project/"build.gradle").write_text("plugins { id 'java' }")
            profile={
                "slug":"fixture","version":"1.0.0","minecraft":"1.16.5","loader":"fabric",
                "java":"8","build_java":"21","gradle":"8.14.3",
                "jar_glob":"fixture-fabric-mc1.16.5-1.0.0.jar"
            }
            (project/"build-profile.json").write_text(json.dumps(profile))
            with patch("tools.resolve_project.REPO",root):
                resolved=read_profile("projects/runtime8-build21")
                self.assertEqual((resolved["java"],resolved["build_java"]),("8","21"))
                profile["java"]="17"
                profile["build_java"]="8"
                (project/"build-profile.json").write_text(json.dumps(profile))
                with self.assertRaisesRegex(ValueError,"older than the target runtime"):
                    read_profile("projects/runtime8-build21")

    def test_neoforge_1201_legacy_namespace_and_1211_metadata(self):
        with tempfile.TemporaryDirectory() as tmp:
            out=Path(tmp)/"drafts"
            rows=generate({
                "id":"neoforgetest","version":"0.1.0","name":"NeoForge Test",
                "description":"NeoForge generation fixture","mode":"client",
                "targets":["neoforge-mc1.20.1","neoforge-mc1.21.1"]
            },out)
            by_target={row["target"]:row for row in rows}
            old=out/by_target["neoforge-mc1.20.1"]["directory"]
            self.assertTrue((old/"src/main/resources/META-INF/mods.toml").is_file())
            self.assertFalse((old/"src/main/resources/META-INF/neoforge.mods.toml").exists())
            old_source=next((old/"src/main/java").rglob("EntryPoint.java")).read_text()
            self.assertIn("net.minecraftforge.fml.common.Mod",old_source)
            old_meta=(old/"src/main/resources/META-INF/mods.toml").read_text()
            self.assertIn('modId="forge"',old_meta)
            new=out/by_target["neoforge-mc1.21.1"]["directory"]
            self.assertTrue((new/"src/main/resources/META-INF/neoforge.mods.toml").is_file())
            self.assertFalse((new/"src/main/resources/META-INF/mods.toml").exists())
            new_source=next((new/"src/main/java").rglob("EntryPoint.java")).read_text()
            self.assertIn("net.neoforged.fml.common.Mod",new_source)
            new_meta=(new/"src/main/resources/META-INF/neoforge.mods.toml").read_text()
            self.assertIn('modId="neoforge"',new_meta)

    def test_scenario_no_empty_assertion(self):
        with self.assertRaisesRegex(ValueError,"No gameplay"):
            gen_scenario({"name":"test","operations":[{"type":"wait","seconds":1}]})
        s=gen_scenario({"name":"test","operations":[{"type":"assert_block","pos":[1,2,3],"block":"minecraft:air","name":"Break"}]})
        self.assertEqual(s["steps"][0]["command"],"execute if block 1 2 3 minecraft:air")
    def test_delta_missing_values(self):
        a={p:{"effective_tps":20,"mspt":None,"rss_mib_process_tree":500} for p in ("idle","loaded")}
        b={p:{"effective_tps":19,"mspt":2,"rss_mib_process_tree":510} for p in ("idle","loaded")}
        self.assertEqual(differences(a,b)["idle"],{"effective_tps":-1,"mspt":None,"rss_mib_process_tree":10})
    def test_port_plan_and_duplicate_report(self):
        p=plan("projects/fragileglass-fabric-1.21.1",["all"])
        self.assertEqual(len(p["targets"]),18)
        self.assertEqual(p["status"],"plan-only")
        r=duplicates(["projects/fragileglass-fabric-26.2","projects/fragileglass-fabric-26.3"])
        self.assertEqual(r["duplicated_bytes"],0) # shared 26.x source refactor
    def test_release_hash_and_no_drafts(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);reports=root/"reports";reports.mkdir()
            n="testmod-fabric-mc26.3-1.0.0.jar";buf=io.BytesIO()
            with zipfile.ZipFile(buf,"w") as z:z.writestr("fixture","data")
            b=buf.getvalue();h=hashlib.sha256(b).hexdigest()
            archive=root/"bundle.zip"
            with zipfile.ZipFile(archive,"w") as z:z.writestr(n,b)
            r={"slug":"testmod","version":"1.0.0","jar":n,"eligible":True,"qa_level":4,"status":"passed","runtime":"production-jar","sha256":h,"installed_sha256":h,"target":"fabric-mc26.3","minecraft":"26.3","loader":"fabric","release_targets":["fabric-mc26.3"],"commit":"abc","run_id":"42"}
            file=reports/"report.json";file.write_text(json.dumps(r))
            s={"slug":"testmod","version":"1.0.0","summary":"Test","changes":["Actual change"],"targets":["fabric-mc26.3"]}
            self.assertEqual(len(prepare(s,archive,reports,root/"good")),1)
            r["installed_sha256"]="0"*64;file.write_text(json.dumps(r))
            with self.assertRaisesRegex(ValueError,"runtime hash"):prepare(s,archive,reports,root/"bad")
            r["eligible"]=False;file.write_text(json.dumps(r))
            with self.assertRaisesRegex(ValueError,"Unapproved"):prepare(s,archive,reports,root/"draft")
