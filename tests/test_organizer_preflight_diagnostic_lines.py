# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Rejected source or destination paths stay on one diagnostic line."""
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


@unittest.skipUnless(os.name == "posix", "Control characters in POSIX paths")
class PreflightDiagnosticTests(unittest.TestCase):
    def run_rejected(self, source, output, label, shown):
        result = subprocess.run(
            [sys.executable, str(SCRIPT), str(source), str(output)],
            text=True, capture_output=True, timeout=5,
        )
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertEqual(result.stdout, "")
        self.assertEqual(result.stderr.splitlines(),
                         ["Error: " + label + ": " + repr(str(shown.resolve()))])

    def test_missing_and_non_directory_sources_are_identifiable(self):
        for exists in (False, True):
            with self.subTest(exists=exists), tempfile.TemporaryDirectory() as work:
                root = Path(work)
                source = root / "synthetic\nsource"
                output = root / "output"
                if exists:
                    source.write_bytes(b"fixture")
                label = "Source path is not a directory" if exists else "Source directory does not exist"
                self.run_rejected(source, output, label, source)
                self.assertFalse(output.exists())
                if exists:
                    self.assertEqual(source.read_bytes(), b"fixture")

    def test_non_directory_destination_preserves_existing_bytes(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            source = root / "source"
            source.mkdir()
            (source / "fixture.txt").write_bytes(b"example")
            output = root / "synthetic\rdestination"
            output.write_bytes(b"stay")
            self.run_rejected(source, output, "Output path is not a directory", output)
            self.assertEqual(output.read_bytes(), b"stay")
            self.assertEqual((source / "fixture.txt").read_bytes(), b"example")


if __name__ == "__main__":
    unittest.main()
