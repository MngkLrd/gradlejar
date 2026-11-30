import tempfile
import subprocess
import unittest
from pathlib import Path
from tools.qa.project_scope import assess, changed_paths, parse_scope, profiles_at, pr_range


class ProjectScopeTests(unittest.TestCase):
    def setUp(self):
        self.wl = "projects/worldlogic-1.21.1-neoforge"
        self.new = "projects/independent-mod"
        self.scenario = "tools/qa/scenarios/independent.json"
        self.branch = "product/independent-mod/feature"

    def test_independent_project_and_own_scenario(self):
        result = assess(self.branch, "", [self.new+"/src/Main.java", self.scenario],
                        [(self.new, {"qa":{"scenario":self.scenario}})])
        self.assertEqual(result["violations"], [])
        self.assertEqual(result["touched"], [self.new])

    def test_other_project_and_shared_infra_block(self):
        result = assess(self.branch, "", [self.wl+"/src/Core.java", "tools/qa/gate.py"])
        self.assertEqual(len(result["violations"]), 2)

    def test_root_fieldkit_separate(self):
        self.assertEqual(assess("product/_root/fix", "", ["src/Main.java","build.gradle"])["violations"], [])
        self.assertEqual(len(assess(self.branch,"",["build.gradle","src/Main.java"])["violations"]),2)

    def test_base_owner_preserved_and_no_watch_grants(self):
        profiles = [(self.wl, {"qa":{"scenario":self.scenario}}),
                    (self.new, {"qa":{"scenario":self.scenario,"watch_paths":["tools/qa/**"]}})]
        result = assess(self.branch,"",[self.scenario,"tools/qa/gate.py"],profiles)
        self.assertEqual(len(result["violations"]),2)
        self.assertIn(self.wl,result["touched"])

    def test_missing_scenario_owner_blocks(self):
        self.assertEqual(len(assess(self.branch,"",[self.scenario])["violations"]),1)

    def test_integration_only_explicit_projects(self):
        body = "Need: shared API\nProject-Scope: "+self.new+", "+self.wl
        self.assertEqual(assess("integration/api",body,[self.new+"/A.java",self.wl+"/B.java"])["violations"],[])
        self.assertEqual(len(assess("integration/api",body,["projects/unrelated/A.java"])["violations"]),1)
        for malformed in ("", "Project-Scope: projects/../", "Project-Scope: projects/a, projects/a",
                          "Project-Scope: projects/a\nProject-Scope: projects/b"):
            with self.assertRaises(ValueError):
                parse_scope("integration/api",malformed)

    def test_infrastructure_no_product_mutation(self):
        self.assertEqual(assess("infra/qa","",["tools/qa/gate.py","AGENTS.md"])["violations"],[])
        self.assertEqual(len(assess("infra/qa","",[self.wl+"/A.java"])["violations"]),1)

    def test_legacy_mixed_is_advisory(self):
        result=assess("worldlogic-core-old","",[self.wl+"/A.java",self.new+"/B.java","AGENTS.md"])
        self.assertTrue(result["mixed"])
        self.assertEqual(result["violations"],[])
        self.assertEqual(result["mode"],"advisory")

    def test_reserved_malformed_product_scope(self):
        for branch in ("product","product/../fix","product//fix","product/a/"):
            with self.assertRaises(ValueError):
                parse_scope(branch)

    def test_real_git_diff_checks_both_rename_paths_and_base_profiles(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            def run(*args):
                return subprocess.check_output(["git",*args],cwd=root,text=True).strip()
            run("init","-q")
            run("config","user.name","QA")
            run("config","user.email","qa@example.invalid")
            src=root/self.wl/"Old.java"
            src.parent.mkdir(parents=True)
            src.write_text("original")
            (src.parent/"build-profile.json").write_text('{"qa":{"scenario":"'+self.scenario+'"}}')
            run("add",".")
            run("commit","-qm","base")
            base=run("rev-parse","HEAD")
            dst=root/self.new/"New.java"
            dst.parent.mkdir(parents=True)
            run("mv",str(src),str(dst))
            run("commit","-qm","move")
            head=run("rev-parse","HEAD")
            payload={"pull_request":{"base":{"sha":base},"head":{"sha":head}}}
            self.assertEqual(pr_range(root,payload),(base,head))
            paths=changed_paths(root,base,head)
            self.assertCountEqual(paths,[self.wl+"/Old.java",self.new+"/New.java"])
            self.assertEqual(len(assess(self.branch,"",paths)["violations"]),1)
            self.assertEqual(list(profiles_at(root,base))[0][0],self.wl)
