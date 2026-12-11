# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Check partial success when a batch cannot replace an existing backup."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class CleanupBackupCollisionTests(unittest.TestCase):
    def test_existing_backup_returns_failure_without_undoing_other_copy(self):
        script = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"
        numbered = b"1  a\n2  b\n3  c\n4  d\n5  e\n"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            local_script = root / script.name
            shutil.copyfile(script, local_script)
            blocked = root / "blocked.txt"
            available = root / "available.txt"
            for path in (blocked, available):
                path.write_bytes(numbered)
            prior_backup = blocked.with_suffix(".txt.bak")
            sentinel = b"Keep this earlier backup exactly as written.\n"
            prior_backup.write_bytes(sentinel)

            result = subprocess.run(
                [sys.executable, str(local_script), "--write"],
                cwd=root, capture_output=True, encoding="utf-8", timeout=10,
            )

            self.assertEqual(result.returncode, 1)
            self.assertIn("blocked.txt: Backup already exists", result.stdout)
            self.assertIn("Summary: scanned=2, candidates=1, errors=1", result.stdout)
            self.assertEqual(blocked.read_bytes(), numbered)
            self.assertEqual(prior_backup.read_bytes(), sentinel)
            self.assertEqual(available.read_bytes(), b"a\nb\nc\nd\ne\n")
            self.assertEqual(available.with_suffix(".txt.bak").read_bytes(), numbered)
