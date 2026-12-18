# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0
"""Preview reports an existing backup without writing or changing its exit status."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


class PreviewExistingBackup(unittest.TestCase):
    def test_preview_identifies_backup_that_would_block_write(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            script = folder / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            target = folder / "synthetic.txt"
            backup = folder / "synthetic.txt.bak"
            original = b"1  alpha\n2  beta\n3  gamma\n4  delta\n5  epsilon\n"
            target.write_bytes(original)
            backup.write_bytes(b"fixture backup")
            def run(*args):
                return subprocess.run([sys.executable, str(script), *args],
                                      cwd=folder, capture_output=True, text=True, timeout=5)
            preview = run()
            self.assertEqual(preview.returncode, 0, preview.stderr)
            self.assertIn("synthetic.txt: Write blocked by existing backup: synthetic.txt.bak", preview.stdout)
            self.assertIn("candidates=1, errors=0", preview.stdout)
            write = run("--write")
            self.assertEqual(write.returncode, 1)
            self.assertIn("Backup already exists", write.stdout)
            self.assertEqual(target.read_bytes(), original)
            self.assertEqual(backup.read_bytes(), b"fixture backup")


if __name__ == "__main__":
    unittest.main()
