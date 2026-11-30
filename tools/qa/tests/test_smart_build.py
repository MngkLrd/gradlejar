import unittest
from unittest.mock import patch
from tools.plan_builds import select_projects

class SmartBuildTests(unittest.TestCase):
    def test_explicit_changed_range(self):
        with patch("tools.plan_builds.diff",return_value=["docs/QA-V2.md"]) as diff:
            self.assertEqual(select_projects("@changed:"+"a"*40),[])
            diff.assert_called_once_with("a"*40)
    def test_invalid_ref_rejected(self):
        with self.assertRaisesRegex(ValueError,"exact base"):
            select_projects("@changed:main")
    def test_changed_one_project(self):
        path="projects/fragileglass-fabric-1.21.1"
        with patch("tools.plan_builds.diff",return_value=[path+"/src/main/java/example.java"]):
            self.assertEqual(select_projects("@changed:"+"b"*40),[path])

    def test_unrelated_product_changes_do_not_select_worldlogic(self):
        import tempfile
        from pathlib import Path
        import json
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            profiles={
                "projects/standalone-test":{"slug":"standalone","qa":{"scenario":"tools/qa/scenarios/standalone.json"}},
                "projects/worldlogic-test":{"slug":"worldlogic","qa":{"scenario":"tools/qa/scenarios/worldlogic.json"}},
            }
            for path,profile in profiles.items():
                directory=root/path
                directory.mkdir(parents=True)
                (directory/"build-profile.json").write_text(json.dumps(profile))
            with patch("tools.plan_builds.ROOT",root):
                self.assertEqual(select_projects("",["projects/standalone-test/src/A.java"]),["projects/standalone-test"])
                self.assertEqual(select_projects("",["tools/qa/scenarios/standalone.json"]),["projects/standalone-test"])
                self.assertEqual(select_projects("",["projects/worldlogic-test/src/A.java"]),["projects/worldlogic-test"])
                self.assertEqual(select_projects("",["tools/qa/gate.py"]),sorted(profiles))
