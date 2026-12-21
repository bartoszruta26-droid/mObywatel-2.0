# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


@unittest.skipUnless(os.name == "posix", "Fixture filenames contain a newline")
class LineCleanerDisplayNames(unittest.TestCase):
    def run_fixture(self, script, *args):
        return subprocess.run([sys.executable, str(script), *args], cwd=script.parent,
                              encoding="utf-8", capture_output=True, timeout=15)

    def test_repository_path_is_logged_on_one_line(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work) / "Próba\nkatalog"
            folder.mkdir()
            script = folder / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            preview = self.run_fixture(script)
            self.assertEqual(preview.returncode, 0, preview.stderr)
            self.assertIn("Processing repository: " + repr(str(folder.resolve())),
                          preview.stdout.splitlines())
            self.assertIn("Summary: scanned=0, candidates=0, errors=0",
                          preview.stdout.splitlines())

    def test_rename_preview_reports_both_literal_names_on_one_line(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            script = folder / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            source = "Notatka\npróbna.txt.html"
            target = source[:-5]
            marker = folder / source
            marker.write_text("Treść testowa\n", encoding="utf-8")
            preview = self.run_fixture(script, "--rename")
            self.assertEqual(preview.returncode, 0, preview.stderr)
            self.assertIn(repr(source) + " -> " + repr(target), preview.stdout.splitlines())
            self.assertTrue(marker.exists())

            self.assertFalse((folder / target).exists())
            apply = self.run_fixture(script, "--rename", "--write")
            self.assertEqual(apply.returncode, 0, apply.stderr)
            self.assertIn(repr(source) + " -> " + repr(target), apply.stdout.splitlines())
            self.assertFalse(marker.exists())
            self.assertEqual((folder / target).read_text(encoding="utf-8"), "Treść testowa\n")
