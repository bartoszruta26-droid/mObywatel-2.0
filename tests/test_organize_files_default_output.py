# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026
"""Verify where the standalone organizer writes when output is omitted."""

from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


class DefaultOutputTests(unittest.TestCase):
    def run_organizer(self, cwd, *args):
        result = subprocess.run(
            [sys.executable, str(SCRIPT), *map(str, args)],
            cwd=cwd, capture_output=True, text=True, check=True, timeout=10,
        )
        self.assertEqual(result.stderr, "")
        self.assertIn(f"Output: {cwd / 'organized'}", result.stdout.splitlines())
        return result.stdout

    def test_explicit_source_does_not_move_default_output_from_working_directory(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            work, source = root / "working area", root / "input area"
            work.mkdir()
            source.mkdir()
            original = source / "notes__example.txt"
            original.write_bytes(b"alpha\r\nbeta\r\n")
            (work / "unrelated.txt").write_bytes(b"not from the source")

            out = self.run_organizer(work, source)

            self.assertIn("Processed: 1; skipped: 0", out)
            self.assertEqual((work / "organized/notes/example.txt").read_bytes(),
                             b"alpha\r\nbeta\r\n")
            self.assertFalse((work / "organized/unrelated.txt").exists())
            self.assertFalse((source / "organized").exists())
            self.assertEqual(original.read_bytes(), b"alpha\r\nbeta\r\n")

    def test_without_arguments_input_and_default_output_are_relative_to_working_directory(self):
        with TemporaryDirectory() as tmp:
            work = Path(tmp).resolve()
            original = work / "notes__example.txt"
            original.write_bytes(b"demo\n")

            out = self.run_organizer(work)

            self.assertIn("Processed: 1; skipped: 0", out)
            self.assertEqual((work / "organized/notes/example.txt").read_bytes(), b"demo\n")
            self.assertEqual(original.read_bytes(), b"demo\n")
