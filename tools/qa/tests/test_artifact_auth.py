"""Authentication and provenance tests for pinned GitHub Actions artifact dependencies."""
import hashlib
import io
import json
import os
import tempfile
import unittest
import urllib.request
import zipfile
from pathlib import Path
from unittest.mock import patch

from tools.qa.common import validate_dependency
from tools.qa.server import install_dependency
from tools.qa import server as qa_server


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

    def runtime_env(self):
        return {
            "GITHUB_TOKEN":"test-token",
            "GITHUB_EVENT_NAME":"pull_request",
            "GITHUB_REPOSITORY":"MngkLrd/gradlejar"
        }

    def test_actions_artifact_is_pull_request_only_and_repo_pinned(self):
        dep=self.dependency()
        with patch.dict(os.environ,self.runtime_env(),clear=True):
            validate_dependency(dep)
        with patch.dict(os.environ,{**self.runtime_env(),"GITHUB_EVENT_NAME":"push"},clear=True):
            with self.assertRaisesRegex(ValueError,"pull_request diagnostics"):
                validate_dependency(dep)
        with patch.dict(os.environ,{**self.runtime_env(),"GITHUB_REPOSITORY":"other/repo"},clear=True):
            with self.assertRaisesRegex(ValueError,"current Build Hub repository"):
                validate_dependency(dep)

    def test_direct_https_dependency_remains_supported(self):
        dep={"name":"plain-dependency.jar","url":"https://example.org/plain.jar","sha256":"0"*64}
        with patch.dict(os.environ,{"GITHUB_EVENT_NAME":"push"},clear=True):
            validate_dependency(dep)

    def test_actions_artifact_url_must_match_exact_id(self):
        dep=self.dependency()
        dep["url"]="https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/999/zip"
        with patch.dict(os.environ,self.runtime_env(),clear=True):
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
            os.environ,self.runtime_env(),clear=True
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
            def __init__(self): self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(json.dumps(metadata).encode())
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,self.runtime_env(),clear=True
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
            def __init__(self): self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(json.dumps(metadata).encode())
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,self.runtime_env(),clear=True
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
            def __init__(self): self.requests=[]
            def open(self,request,timeout=30):
                self.requests.append(request)
                return io.BytesIO(json.dumps(metadata).encode())
        fake=FakeOpener()
        with tempfile.TemporaryDirectory() as tmp, patch.dict(
            os.environ,self.runtime_env(),clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            with self.assertRaisesRegex(ValueError,"not a fork"):
                install_dependency(dep,Path(tmp)/"mods")
        self.assertEqual(len(fake.requests),1)

    def test_install_dependency_rejects_changed_jar_bytes(self):
        dep=self.dependency()
        jar_buffer=io.BytesIO()
        with zipfile.ZipFile(jar_buffer,"w") as jar:
            jar.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\n")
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
            os.environ,self.runtime_env(),clear=True
        ), patch("tools.qa.server.urllib.request.build_opener",return_value=fake):
            mods=Path(tmp)/"mods"
            mods.mkdir()
            with self.assertRaisesRegex(ValueError,"Dependency checksum mismatch"):
                install_dependency(dep,mods)
            self.assertFalse((mods/dep["name"]).exists())

    def test_runtime_environment_strips_artifact_tokens(self):
        with patch.dict(os.environ,{"GITHUB_TOKEN":"test-token","GH_TOKEN":"gh-token","PATH":"/usr/bin"},clear=True):
            env=qa_server._runtime_environment()
            self.assertNotIn("GITHUB_TOKEN",env)
            self.assertNotIn("GH_TOKEN",env)
            self.assertEqual(env["PATH"],"/usr/bin")

    def test_authenticated_download_refuses_external_hosts(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(ValueError,"pinned GitHub Actions artifact ZIPs"):
                qa_server.download(
                    "https://example.com/artifact.zip",
                    Path(tmp)/"artifact.zip",
                    headers={"Authorization":"Bearer test-token"}
                )

    def test_authenticated_download_refuses_other_github_api_paths(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(ValueError,"pinned GitHub Actions artifact ZIPs"):
                qa_server.download(
                    "https://api.github.com/repos/MngkLrd/gradlejar/issues",
                    Path(tmp)/"api-response.zip",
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


if __name__ == "__main__":
    unittest.main()
