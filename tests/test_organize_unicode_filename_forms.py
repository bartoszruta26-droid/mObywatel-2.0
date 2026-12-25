# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic local names that the filesystem can keep distinct."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unicodedata
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


class UnicodeFilenameFormsTests(unittest.TestCase):
    def assert_copies_preserve_spelling(self, vary_folder):
        first = unicodedata.normalize("NFC", "Próba")
        second = unicodedata.normalize("NFD", first)
        self.assertNotEqual(first, second)
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            probe = root / "probe"
            probe.mkdir()
            for name in (first, second):
                (probe / name).touch()
            if {p.name for p in probe.iterdir()} != {first, second}:
                self.skipTest("filesystem does not retain both filename forms")
            source = root / "in"
            output = root / "out"
            source.mkdir()
            cases = [
                (name, f"{name}/sample.txt" if vary_folder else f"notes/{name}.txt",
                 f"Fikcyjna linia {index}\n".encode("utf-8"))
                for index, name in enumerate((first, second), 1)
            ]
            for name, _, data in cases:
                encoded = f"{name}__sample.txt" if vary_folder else f"notes__{name}.txt"
                (source / encoded).write_bytes(data)
            before = {p.name: p.read_bytes() for p in source.iterdir()}
            run = subprocess.run([sys.executable, str(SCRIPT), str(source), str(output)],
                                 cwd=root, text=True, capture_output=True, timeout=10)
            self.assertEqual(run.returncode, 0, run.stderr)
            self.assertIn("Processed: 2; skipped: 0", run.stdout)
            self.assertEqual(run.stderr, "")
            self.assertEqual({p.relative_to(output).as_posix(): p.read_bytes()
                              for p in output.rglob("*.txt")},
                             {relative: data for _, relative, data in cases})
            self.assertEqual({p.name: p.read_bytes() for p in source.iterdir()}, before)

    def test_distinct_spellings_of_folder_segments_make_two_folders(self):
        self.assert_copies_preserve_spelling(vary_folder=True)

    def test_distinct_spellings_of_leaf_names_make_two_files(self):
        self.assert_copies_preserve_spelling(vary_folder=False)
