# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"
PAYLOAD = b"1  alpha\n2  beta\n3  gamma\n4  delta\n5  epsilon\n"
CLEANED = b"alpha\nbeta\ngamma\ndelta\nepsilon\n"


class RenamedExtensionFilterTests(unittest.TestCase):
    def test_write_filters_the_new_suffix_case_insensitively_after_rename(self):
        for suffix in (".pdf", ".PDF"):
            with self.subTest(suffix=suffix), tempfile.TemporaryDirectory() as work:
                root = Path(work)
                script = root / SCRIPT.name
                shutil.copyfile(SCRIPT, script)
                folder = root / "synthetic input"
                folder.mkdir()
                excluded = folder / ("sample" + suffix)
                (folder / (excluded.name + ".html")).write_bytes(PAYLOAD)
                notes = folder / "notes.txt"
                (folder / (notes.name + ".html")).write_bytes(PAYLOAD)

                run = subprocess.run(
                    [sys.executable, str(script), "--write", "--rename"],
                    cwd=root, capture_output=True, encoding="utf-8", timeout=10,
                )

                self.assertEqual(run.returncode, 0, run.stderr)
                self.assertEqual(run.stderr, "")
                self.assertIn("Rename summary: renamed=2", run.stdout)
                self.assertIn("Summary: scanned=1, candidates=1, errors=0", run.stdout)
                backup = folder / "notes.txt.bak"
                self.assertEqual(set(folder.iterdir()), {excluded, notes, backup})
                self.assertEqual(excluded.read_bytes(), PAYLOAD)
                self.assertEqual(notes.read_bytes(), CLEANED)
                self.assertEqual(backup.read_bytes(), PAYLOAD)
