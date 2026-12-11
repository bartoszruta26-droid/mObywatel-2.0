# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Isolated CLI coverage for backup names with mixed-case extensions."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class BackupSuffixTests(unittest.TestCase):
    def test_write_ignores_backup_names_regardless_of_extension_case(self):
        source = b"1  item A\n2  item B\n3  item C\n4  item D\n5  item E\n"
        script = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            shutil.copyfile(script, root / script.name)
            candidates = [root / name for name in ("original.txt.BAK", "old.txt.BaK")]
            for path in candidates:
                path.write_bytes(source)
            ordinary = root / "notes.txt"
            ordinary.write_bytes(source)
            result = subprocess.run(
                [sys.executable, str(root / script.name), "--write"],
                check=True,
                capture_output=True,
                text=True,
            )
            for path in candidates:
                with self.subTest(name=path.name):
                    self.assertEqual(path.read_bytes(), source)
                    self.assertFalse(path.with_name(path.name + ".bak").exists())
            self.assertEqual(ordinary.read_bytes(), b"item A\nitem B\nitem C\nitem D\nitem E\n")
            self.assertEqual(ordinary.with_suffix(".txt.bak").read_bytes(), source)
            self.assertIn("candidates=1, errors=0", result.stdout)
