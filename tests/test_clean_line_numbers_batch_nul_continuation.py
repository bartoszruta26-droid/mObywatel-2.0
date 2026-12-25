# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Verify batch continuation after a NUL-containing numbered-looking file."""

from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


class CleanupBatchNulContinuationTests(unittest.TestCase):
    def test_skipped_file_does_not_hide_the_next_valid_candidate(self):
        for arguments in ([], ["--write"]):
            with self.subTest(arguments=arguments), tempfile.TemporaryDirectory() as work:
                root = Path(work)
                script = root / "clean_line_numbers.py"
                shutil.copyfile(Path(__file__).resolve().parents[1] / script.name, script)
                suspect = root / "01-fixture.txt"
                valid = root / "02-notatka.txt"
                suspect_bytes = b"1  " + b"a" * 1100 + b"\x00\n2  b\n3  c\n4  d\n5  e"
                numbered = "1  łąka\r\n2  brzeg\r\n3  las\r\n4  rzeka\r\n5  żwir".encode()
                suspect.write_bytes(suspect_bytes)
                valid.write_bytes(numbered)

                run = subprocess.run(
                    [sys.executable, str(script), *arguments], cwd=root,
                    capture_output=True, encoding="utf-8", timeout=10,
                )
                self.assertEqual(run.returncode, 0, run.stderr)
                self.assertIn("01-fixture.txt: Skipped input containing a NUL byte", run.stdout)
                self.assertIn("Summary: scanned=2, candidates=1, errors=0", run.stdout)
                self.assertEqual(suspect.read_bytes(), suspect_bytes)
                self.assertFalse(suspect.with_name(suspect.name + ".bak").exists())
                backup = valid.with_name(valid.name + ".bak")
                if arguments:
                    self.assertEqual(valid.read_bytes(), "łąka\r\nbrzeg\r\nlas\r\nrzeka\r\nżwir".encode())
                    self.assertEqual(backup.read_bytes(), numbered)
                else:
                    self.assertEqual(valid.read_bytes(), numbered)
                    self.assertFalse(backup.exists())
