# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


VERIFY = Path(__file__).resolve().parents[1] / ".github/actions/android-ci-shared-pr/verify.sh"
REVISION = "a" * 40
FILES = ("app-debug.apk", "app-test.apk", "pades-test.apk", "revision.txt")


class SharedApkTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.directory = Path(temp.name)
        for name in FILES[:-1]:
            (self.directory / name).write_bytes(name.encode())
        (self.directory / "revision.txt").write_text(REVISION + "\n")
        self.write_manifest(FILES)

    def write_manifest(self, names):
        with (self.directory / "SHA256SUMS").open("w") as manifest:
            for name in names:
                digest = hashlib.sha256((self.directory / name).read_bytes()).hexdigest()
                manifest.write(f"{digest}  {name}\n")

    def verify(self, revision=REVISION):
        return subprocess.run(
            ["bash", VERIFY, self.directory],
            env={**os.environ, "GITHUB_SHA": revision},
            capture_output=True, text=True,
        )

    def test_unlisted_entries_cannot_bypass_manifest(self):
        for name in ("extra.apk", ".old.apk", "old builds"):
            with self.subTest(name=name):
                extra = self.directory / name
                if name == "old builds":
                    extra.mkdir()
                else:
                    extra.write_bytes(b"old")
                result = self.verify()
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Unexpected entry", result.stderr)
                extra.rmdir() if extra.is_dir() else extra.unlink()

    def test_malformed_revision_rejected_even_when_files_agree(self):
        for revision in ("", "a" * 39, "a" * 41, "g" * 40, "a" * 40 + "\nextra"):
            with self.subTest(revision=revision):
                (self.directory / "revision.txt").write_text(revision + "\n")
                self.write_manifest(FILES)
                result = self.verify(revision)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("commit SHA", result.stderr)

    def test_invalid_manifest_skips_hashing(self):
        manifest = self.directory / "SHA256SUMS"
        valid = manifest.read_bytes()
        with tempfile.TemporaryDirectory() as tools:
            marker = Path(tools) / "called"
            stub = Path(tools) / "sha256sum"
            stub.write_text('#!/bin/sh\ntouch "$MARKER"\nexit 1\n')
            stub.chmod(0o755)
            for data in (valid[:-1], b"z" + valid[1:], valid.replace(b"app-test", b"app-fake")):
                with self.subTest(data=data[:8]):
                    manifest.write_bytes(data)
                    result = subprocess.run(
                        ["bash", VERIFY, self.directory],
                        env={**os.environ, "GITHUB_SHA": REVISION, "MARKER": str(marker),
                             "PATH": tools + os.pathsep + os.environ["PATH"]},
                        capture_output=True, text=True,
                    )
                    self.assertNotEqual(result.returncode, 0)
                    self.assertFalse(marker.exists())
            manifest.write_bytes(valid)
            subprocess.run(
                ["bash", VERIFY, self.directory],
                env={**os.environ, "GITHUB_SHA": REVISION, "MARKER": str(marker),
                     "PATH": tools + os.pathsep + os.environ["PATH"]},
                capture_output=True,
            )
            self.assertTrue(marker.exists())

    def test_complete_set_for_current_revision_is_accepted(self):
        result = self.verify()
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_each_member_requires_its_own_checksum_even_if_present(self):
        for omitted in FILES:
            with self.subTest(omitted=omitted):
                self.write_manifest(name for name in FILES if name != omitted)
                self.assertNotEqual(self.verify().returncode, 0)

    def test_manifest_order_is_fixed_but_file_creation_order_is_not(self):
        for name in FILES[:-1]:
            (self.directory / name).unlink()
        for name in reversed(FILES[:-1]):
            (self.directory / name).write_bytes(name.encode())
        self.write_manifest(FILES)
        accepted = self.verify()
        self.assertEqual(accepted.returncode, 0, accepted.stderr)

        self.write_manifest(tuple(reversed(FILES)))
        rejected = self.verify()
        self.assertNotEqual(rejected.returncode, 0)
        self.assertIn("Invalid shared APK checksum record for app-debug.apk.", rejected.stderr)
        self.write_manifest(FILES)
        self.assertEqual(self.verify().returncode, 0)

    def test_duplicate_cannot_replace_another_member(self):
        self.write_manifest(("app-test.apk", "app-test.apk", "pades-test.apk", "revision.txt"))
        self.assertNotEqual(self.verify().returncode, 0)

    def test_unexpected_manifest_member_is_rejected(self):
        (self.directory / "extra.apk").write_bytes(b"extra")
        self.write_manifest((*FILES, "extra.apk"))
        self.assertNotEqual(self.verify().returncode, 0)

    def test_link_cannot_substitute_for_an_apk(self):
        apk = self.directory / "app-test.apk"
        apk.rename(self.directory / "other.apk")
        apk.symlink_to("other.apk")
        self.assertNotEqual(self.verify().returncode, 0)

    def test_empty_apk_is_rejected_even_with_matching_checksum(self):
        (self.directory / "pades-test.apk").write_bytes(b"")
        self.write_manifest(FILES)
        self.assertNotEqual(self.verify().returncode, 0)

    def test_modified_apk_is_rejected(self):
        (self.directory / "app-debug.apk").write_bytes(b"changed")
        self.assertNotEqual(self.verify().returncode, 0)

    def test_different_revision_is_rejected_even_with_matching_checksums(self):
        self.assertNotEqual(self.verify("b" * 40).returncode, 0)


    def test_revision_requires_one_lf_even_if_manifest_was_regenerated(self):
        revision_file = self.directory / "revision.txt"
        for ending in (b"", b"\r\n", b"\n\n"):
            with self.subTest(ending=ending):
                revision_file.write_bytes(REVISION.encode() + ending)
                self.write_manifest(FILES)
                result = self.verify()
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Shared APK revision does not match GITHUB_SHA.", result.stderr)
        revision_file.write_bytes(REVISION.encode() + b"\n")
        self.write_manifest(FILES)
        accepted = self.verify()
        self.assertEqual(accepted.returncode, 0, accepted.stderr)


if __name__ == "__main__":
    unittest.main()
