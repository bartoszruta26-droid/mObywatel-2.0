# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import tempfile
import unittest
import warnings
from unittest.mock import patch
import zipfile
from pathlib import Path
from android_ci_apk_payload import payload, verify


class ApkPayloadTest(unittest.TestCase):
    def make_apk(self, root, name, entries):
        path = Path(root) / name
        with zipfile.ZipFile(path, "w") as archive:
            for entry, content in entries:
                archive.writestr(entry, content)
        return path

    def test_signature_metadata_may_change_but_payload_must_not(self):
        with tempfile.TemporaryDirectory() as root:
            a = self.make_apk(root, "a.apk", [("classes.dex", b"dex"), ("META-INF/OLD.RSA", b"old")])
            b = self.make_apk(root, "b.apk", [("classes.dex", b"dex"), ("META-INF/NEW.RSA", b"new")])
            self.assertEqual(payload(a), payload(b))

    def test_invalid_pairs_do_not_pass_as_equal(self):
        with tempfile.TemporaryDirectory() as root:
            for entries in ([], [("AndroidManifest.xml", b"")], [("META-INF/A.SF", b"x")], [("classes.dex", b"d")]):
                apk = self.make_apk(root, "bad.apk", entries)
                with self.assertRaisesRegex(ValueError, "AndroidManifest"):
                    verify(apk, apk)

    def test_diagnostics_and_signature_changes(self):
        with tempfile.TemporaryDirectory() as root:
            manifest = [("AndroidManifest.xml", b"xml")]
            base = manifest + [("classes.dex", b"dex")]
            apk = self.make_apk(root, "original.apk", base)
            signed = self.make_apk(root, "signed.apk", base + [("META-INF/A.RSA", b"x")])
            verify(apk, signed)
            for reason, entries in [
                ("Removed", manifest),
                ("Added", base + [("assets/a", b"")]),
                ("content", manifest + [("classes.dex", b"new")]),
            ]:
                other = self.make_apk(root, "other.apk", entries)
                with self.assertRaisesRegex(ValueError, reason):
                    verify(apk, other)
            with zipfile.ZipFile(signed, "w", zipfile.ZIP_DEFLATED) as archive:
                for name, data in base:
                    archive.writestr(name, data)
            with self.assertRaisesRegex(ValueError, "compression"):
                verify(apk, signed)

    def test_size_mismatch_skips_all_hashes(self):
        with tempfile.TemporaryDirectory() as root:
            entries = [("AndroidManifest.xml", b"xml")]
            a = self.make_apk(root, "a.apk", entries + [("classes.dex", b"a")])
            b = self.make_apk(root, "b.apk", entries + [("classes.dex", b"ab")])
            with patch("android_ci_apk_payload._digest") as digest:
                with self.assertRaisesRegex(ValueError, "content"):
                    verify(a, b)
                digest.assert_not_called()

    def test_modified_entry_rejected(self):
        with tempfile.TemporaryDirectory() as root:
            a = self.make_apk(root, "a.apk", [("classes.dex", b"one")])
            b = self.make_apk(root, "b.apk", [("classes.dex", b"two")])
            self.assertNotEqual(payload(a), payload(b))

    def test_duplicate_entry_rejected(self):
        with tempfile.TemporaryDirectory() as root:
            with warnings.catch_warnings():
                warnings.simplefilter("ignore", UserWarning)
                a = self.make_apk(root, "a.apk", [("classes.dex", b"one"), ("classes.dex", b"two")])
            with self.assertRaises(ValueError):
                payload(a)


if __name__ == "__main__":
    unittest.main()
