# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise reporting and backup names for a fictitious local listing."""

from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


class UnicodePathTest(unittest.TestCase):
    def test_preview_write_and_backup_keep_the_exact_relative_path(self):
        relative = Path("Próby tekstu") / "Zażółć 01.txt"
        original = b"1  alpha\n2  beta\n3  gamma\n4  delta\n5  epsilon\n"
        expected = b"alpha\nbeta\ngamma\ndelta\nepsilon\n"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            shutil.copyfile(SCRIPT, root / SCRIPT.name)
            path = root / relative
            path.parent.mkdir()
            path.write_bytes(original)
            backup = path.with_name(path.name + ".bak")

            def run(*flags):
                return subprocess.run(
                    [sys.executable, "-X", "utf8", str(root / SCRIPT.name), *flags],
                    cwd=root, capture_output=True, encoding="utf-8", check=True,
                )

            preview = run()
            self.assertIn(f"{relative}: Would clean", preview.stdout)
            self.assertEqual(path.read_bytes(), original)
            self.assertFalse(backup.exists())

            written = run("--write")
            self.assertIn(f"{relative}: Cleaned", written.stdout)
            self.assertEqual(path.read_bytes(), expected)
            self.assertEqual(backup.read_bytes(), original)
            self.assertCountEqual(
                (entry.name for entry in path.parent.iterdir()),
                [path.name, backup.name],
            )
