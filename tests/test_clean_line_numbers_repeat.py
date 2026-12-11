# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""A second write should not turn successful cleanup into a backup collision."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class RepeatCleanupTests(unittest.TestCase):
    def test_repeat_write_leaves_cleaned_file_and_first_backup_untouched(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / "clean_line_numbers.py"
            shutil.copyfile(Path(__file__).resolve().parents[1] / script.name, script)
            source = root / "fixture.txt"
            backup = root / "fixture.txt.bak"
            original = b"1    alpha\n2    beta\n3    gamma\n4    delta\n5    epsilon\n"
            cleaned = b"alpha\nbeta\ngamma\ndelta\nepsilon\n"
            source.write_bytes(original)

            command = [sys.executable, str(script), "--write"]
            first = subprocess.run(command, capture_output=True, text=True, timeout=10)
            self.assertEqual(first.returncode, 0, first.stdout + first.stderr)
            self.assertEqual(source.read_bytes(), cleaned)
            self.assertEqual(backup.read_bytes(), original)

            second = subprocess.run(command, capture_output=True, text=True, timeout=10)
            self.assertEqual(second.returncode, 0, second.stdout + second.stderr)
            self.assertEqual(source.read_bytes(), cleaned)
            self.assertEqual(backup.read_bytes(), original)
            self.assertEqual(set(root.iterdir()), {script, source, backup})
