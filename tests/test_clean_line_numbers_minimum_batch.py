# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 bartoszruta26-droid

"""Verify the minimum listing length in the actual cleanup CLI."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class MinimumListingBatchTests(unittest.TestCase):
    def test_preview_and_write_both_exclude_a_four_line_listing(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / "clean_line_numbers.py"
            shutil.copy2(Path(__file__).resolve().parents[1] / script.name, script)
            short_source = b"1    a\n2    b\n3    c\n4    d\n"
            long_source = short_source + b"5    e\n"
            short = root / "short.txt"
            long = root / "long.txt"
            short.write_bytes(short_source)
            long.write_bytes(long_source)

            preview = subprocess.run(
                [sys.executable, str(script)], cwd=root, capture_output=True, text=True, timeout=10,
            )
            self.assertEqual(preview.returncode, 0, preview.stderr)
            self.assertIn("scanned=2, candidates=1, errors=0", preview.stdout)
            self.assertEqual(short.read_bytes(), short_source)
            self.assertEqual(long.read_bytes(), long_source)
            self.assertEqual(list(root.glob("*.bak")), [])

            result = subprocess.run(
                [sys.executable, str(script), "--write"],
                cwd=root, capture_output=True, text=True, timeout=10,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertIn("scanned=2, candidates=1, errors=0", result.stdout)
            self.assertEqual(short.read_bytes(), short_source)
            self.assertEqual(long.read_bytes(), b"a\nb\nc\nd\ne\n")
            self.assertEqual([p.name for p in root.glob("*.bak")], ["long.txt.bak"])
            self.assertEqual((root / "long.txt.bak").read_bytes(), long_source)
