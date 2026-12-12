# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 bartoszruta26-droid

"""Keep backups of identically named inputs in their own directories."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class CleanupSiblingCopyTests(unittest.TestCase):
    def test_equal_basenames_get_separate_original_backups(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / "clean_line_numbers.py"
            shutil.copyfile(Path(__file__).resolve().parents[1] / script.name, script)
            cases = []
            for group in ("first", "second"):
                sibling = root / group
                sibling.mkdir()
                path = sibling / "sample.txt"
                plain = [f"{group} item {i}" for i in range(1, 6)]
                source = "".join(f"{i}  {line}\n" for i, line in enumerate(plain, 1)).encode()
                path.write_bytes(source)
                cases.append((path, source, ("\n".join(plain) + "\n").encode()))

            result = subprocess.run(
                [sys.executable, str(script), "--write"],
                cwd=root, capture_output=True, encoding="utf-8", timeout=10,
            )

            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("scanned=2, candidates=2, errors=0", result.stdout)
            self.assertFalse((root / "sample.txt.bak").exists())
            for path, source, cleaned in cases:
                with self.subTest(path=path):
                    self.assertEqual(path.read_bytes(), cleaned)
                    self.assertEqual(path.with_suffix(".txt.bak").read_bytes(), source)
