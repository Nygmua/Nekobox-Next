"""Exercise release identity checks without Android build tools or real APKs."""

import contextlib
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

import verify_github_apks as verifier


class VerifyReleaseTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.apks = self.root / "apks"
        self.apks.mkdir()
        (self.root / "nb4a.properties").write_text(
            "PACKAGE_NAME=example.fork\nVERSION_NAME=1.6.0\nVERSION_CODE=60\n"
            f"GITHUB_SIGNING_SHA256={'a' * 64}\nGITHUB_VERSION_FLOOR=295\n",
            encoding="utf-8",
        )
        self.identities = {}
        for abi in verifier.ABIS:
            apk = self.apks / f"fork-{abi}.apk"
            apk.write_bytes(b"fake apk")
            self.identities[apk.name] = {
                "package": "example.fork", "version_code": 300,
                "version_name": "1.6.0", "abi": abi,
                "signer_sha256": "a" * 64, "debuggable": False,
            }

    def run_verifier(self, *extra):
        with patch.object(verifier, "__file__", str(self.root / "buildScript" / "verify_github_apks.py")), \
                patch.object(sys, "argv", ["verify", str(self.apks), "--build-tools", "unused", *extra]), \
                patch.object(verifier, "inspect_apk", side_effect=lambda apk, tools: self.identities[apk.name]), \
                contextlib.redirect_stdout(io.StringIO()):
            verifier.main()

    def previous(self, **overrides):
        apk = self.root / "previous.apk"
        apk.write_bytes(b"previous")
        self.identities[apk.name] = {
            **next(iter(self.identities.values())), "version_code": 299, **overrides,
        }
        return str(apk)

    def test_first_release_generates_manifest(self):
        self.run_verifier()
        manifest = json.loads((self.apks / "release-manifest.json").read_text())
        self.assertEqual(set(manifest["apks"]), verifier.ABIS)
        self.assertEqual(manifest["signer_sha256"], "a" * 64)

    def test_same_identity_upgrade(self):
        self.run_verifier("--previous-apk", self.previous())

    def test_previous_wrong_signer_or_package_rejected(self):
        for overrides in ({"signer_sha256": "b" * 64}, {"package": "old.app"}):
            with self.subTest(overrides=overrides), self.assertRaisesRegex(ValueError, "different package or signing"):
                self.run_verifier("--previous-apk", self.previous(**overrides))

    def test_non_increasing_version_rejected(self):
        with self.assertRaisesRegex(ValueError, "must be higher"):
            self.run_verifier("--previous-apk", self.previous(version_code=300))

    def test_wrong_signer_debug_or_package_rejected(self):
        name = next(iter(self.identities))
        original = self.identities[name].copy()
        for overrides in ({"signer_sha256": "b" * 64}, {"debuggable": True}, {"package": "old.app"}):
            self.identities[name] = {**original, **overrides}
            with self.subTest(overrides=overrides), self.assertRaisesRegex(ValueError, "Unexpected package"):
                self.run_verifier()

    def test_missing_abi_rejected(self):
        next(self.apks.glob("*.apk")).unlink()
        with self.assertRaisesRegex(ValueError, "Missing ABI"):
            self.run_verifier()


if __name__ == "__main__":
    unittest.main()
