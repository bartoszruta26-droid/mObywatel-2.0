# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""A UTF-8 signature is not permission to discard a second data marker."""

import codecs
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class DoubleUtf8MarkTests(unittest.TestCase):
    def test_batch_cleans_single_signature_but_preserves_double_marker(self):
        script = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"
        numbered = b"1  alpha\n2  beta\n3  gamma\n4  delta\n5  epsilon"
        cleaned = b"alpha\nbeta\ngamma\ndelta\nepsilon"
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            isolated = Path(shutil.copyfile(script, folder / script.name))
            single = folder / "single.txt"
            double = folder / "double.txt"
            original_single = codecs.BOM_UTF8 + numbered
            original_double = codecs.BOM_UTF8 * 2 + numbered
            single.write_bytes(original_single)
            double.write_bytes(original_double)
            result = subprocess.run(
                [sys.executable, str(isolated), "--write"],
                cwd=folder, capture_output=True, text=True, encoding="utf-8", timeout=10,
            )

            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(double.read_bytes(), original_double, "a second marker is content")
            self.assertFalse(double.with_suffix(".txt.bak").exists())
            self.assertEqual(single.read_bytes(), codecs.BOM_UTF8 + cleaned)
            self.assertEqual(single.with_suffix(".txt.bak").read_bytes(), original_single)
            self.assertIn("Summary: scanned=2, candidates=1, errors=0", result.stdout)
