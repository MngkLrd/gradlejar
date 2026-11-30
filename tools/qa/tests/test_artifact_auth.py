"""Authentication and provenance tests for pinned GitHub Actions artifact dependencies."""
import hashlib
import io
import os
import tempfile
import unittest
import urllib.request
import zipfile
from pathlib import Path
from unittest.mock import patch

from tools.qa.server import _SafeArtifactRedirectHandler, download, install_dependency


class FakeOpener:
    def __init__(self, payload):
        self.payload = payload
        self.request = None
        self.timeout = None

    def open(self, request, timeout=90):
        self.request = request
        self.timeout = timeout
        return io.BytesIO(self.payload)


def zip_bytes(entries):
    data = io.BytesIO()
    with zipfile.ZipFile(data, "w", zipfile.ZIP_DEFLATED) as archive:
        for name, payload in entries.items():
            archive.writestr(name, payload)
    return data.getvalue()


class ActionsArtifactAuthTests(unittest.TestCase):
    def test_pinned_artifact_download_uses_read_token(self):
        payload = zip_bytes({"fixture.txt": b"verified"})
        fake = FakeOpener(payload)
        url = "https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/123/zip"
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp) / "artifact.zip"
            with patch("urllib.request.build_opener", return_value=fake):
                download(url, target, github_token="test-token")
            self.assertEqual(fake.request.get_header("Authorization"), "Bearer test-token")
            self.assertEqual(fake.request.get_header("Accept"), "application/vnd.github+json")
            self.assertEqual(fake.timeout, 90)
            self.assertTrue(zipfile.is_zipfile(target))

    def test_token_cannot_be_sent_to_an_arbitrary_host(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp) / "artifact.zip"
            with patch("urllib.request.build_opener") as build_opener:
                with self.assertRaisesRegex(ValueError, "only be used for a pinned Actions artifact"):
                    download("https://example.com/artifact.zip", target, github_token="secret")
                build_opener.assert_not_called()

    def test_cross_host_redirect_drops_authorization(self):
        handler = _SafeArtifactRedirectHandler()
        request = urllib.request.Request(
            "https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/123/zip",
            headers={"Authorization": "Bearer do-not-leak"},
        )
        redirected = handler.redirect_request(
            request, None, 302, "Found", {},
            "https://objects.githubusercontent.com/signed-artifact.zip",
        )
        self.assertIsNotNone(redirected)
        self.assertFalse(redirected.has_header("Authorization"))

    def test_install_dependency_extracts_exact_checksum_pinned_jar(self):
        jar_payload = zip_bytes({"fixture.class": b"\xca\xfe\xba\xbe"})
        jar_name = "worldlogic-neoforge-mc1.21.1-1.5.8.jar"
        artifact_payload = zip_bytes({jar_name: jar_payload})
        expected_sha = hashlib.sha256(jar_payload).hexdigest()
        dep = {
            "name": jar_name,
            "url": "https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/123/zip",
            "sha256": expected_sha,
            "actions_artifact": {
                "id": 123,
                "run_id": 456,
                "head_sha": "a" * 40,
                "name": "jar-worldlogic-1.21.1-neoforge-1.5.8-0",
                "repository_full_name": "MngkLrd/gradlejar",
            },
        }
        fake = FakeOpener(artifact_payload)
        with tempfile.TemporaryDirectory() as tmp:
            mods = Path(tmp) / "mods"
            mods.mkdir()
            with patch.dict(os.environ, {"GITHUB_TOKEN": "test-token"}):
                with patch("urllib.request.build_opener", return_value=fake):
                    installed = install_dependency(dep, mods)
            self.assertEqual(installed, mods / jar_name)
            self.assertTrue(zipfile.is_zipfile(installed))
            self.assertEqual(hashlib.sha256(installed.read_bytes()).hexdigest(), expected_sha)
            self.assertEqual(fake.request.get_header("Authorization"), "Bearer test-token")

    def test_install_dependency_requires_actions_read_token(self):
        dep = {
            "name": "worldlogic-neoforge-mc1.21.1-1.5.8.jar",
            "url": "https://api.github.com/repos/MngkLrd/gradlejar/actions/artifacts/123/zip",
            "sha256": "0" * 64,
            "actions_artifact": {
                "id": 123,
                "run_id": 456,
                "head_sha": "a" * 40,
                "name": "jar-worldlogic-1.21.1-neoforge-1.5.8-0",
                "repository_full_name": "MngkLrd/gradlejar",
            },
        }
        with tempfile.TemporaryDirectory() as tmp:
            mods = Path(tmp) / "mods"
            mods.mkdir()
            with patch.dict(os.environ, {"GITHUB_TOKEN": "", "GH_TOKEN": ""}):
                with self.assertRaisesRegex(ValueError, "GITHUB_TOKEN with actions:read"):
                    install_dependency(dep, mods)


if __name__ == "__main__":
    unittest.main()
