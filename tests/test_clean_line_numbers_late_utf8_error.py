# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""A late decoder error must not rewrite text or create a backup."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from clean_line_numbers import is_text_file


class LateUtf8ErrorTests(unittest.TestCase):
    def test_bad_utf8_after_probe_does_not_overwrite_the_original(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / "clean_line_numbers.py"
            shutil.copyfile(Path(__file__).resolve().parents[1] / script.name, script)
            bad = root / "bad.txt"
            bad_data = b"1    " + b"a" * 32768 + b"\xff\n2    b\n3    c\n4    d\n5    e\n"
            bad.write_bytes(bad_data)
            self.assertTrue(is_text_file(bad), "the initial text probe must pass")
            good = root / "good.txt"
            good_data = b"1    one\n2    two\n3    three\n4    four\n5    five\n"
            good.write_bytes(good_data)

            result = subprocess.run(
                [sys.executable, str(script), "--write"],
                capture_output=True, text=True, timeout=10,
            )

            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn("bad.txt: Error:", result.stdout)
            self.assertEqual(bad.read_bytes(), bad_data)
            self.assertFalse(bad.with_suffix(".txt.bak").exists())
            self.assertEqual(good.read_bytes(), b"one\ntwo\nthree\nfour\nfive\n")
            self.assertEqual(good.with_suffix(".txt.bak").read_bytes(), good_data)
