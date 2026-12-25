# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Use a byte-bounded UTF-8 probe before batch diagnostics."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

from clean_line_numbers import is_text_file

SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


class Utf8ProbeBoundaryTests(unittest.TestCase):
    def test_batch_reports_bad_utf8_after_probe_and_keeps_adjacent_fixture(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            script = folder / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            next_rows = b"\n2  dwa\n3  trzy\n4  cztery\n5  piec\n"
            broken = b"1  " + b"a" * (4096 - 3) + b"\xff" + next_rows
            first = b"x" * (1023 - 3) + "🔎".encode("utf-8")
            good = b"1  " + first + next_rows
            bad_path, good_path = folder / "a.txt", folder / "b.txt"
            bad_path.write_bytes(broken)
            good_path.write_bytes(good)
            result = subprocess.run([sys.executable, str(script), "--write"],
                                    cwd=folder, capture_output=True, encoding="utf-8", timeout=10)
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn("a.txt: Error:", result.stdout)
            self.assertEqual(bad_path.read_bytes(), broken)
            self.assertFalse((folder / "a.txt.bak").exists())
            self.assertEqual((folder / "b.txt.bak").read_bytes(), good)
            self.assertEqual(good_path.read_bytes(),
                             first + b"\ndwa\ntrzy\ncztery\npiec\n")

    def test_invalid_lead_and_truncated_character_at_true_eof_fail_probe(self):
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "sample.txt"
            for data in (b"\xff" + b"x" * 2048, b"x" * 1023 + b"\xf0"):
                with self.subTest(length=len(data)):
                    path.write_bytes(data)
                    self.assertFalse(is_text_file(path))
