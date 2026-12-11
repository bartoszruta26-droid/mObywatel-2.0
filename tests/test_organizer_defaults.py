# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Regression for the local organizer's default directories."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class OrganizerDefaultsTests(unittest.TestCase):
    def test_implicit_output_is_relative_to_the_invoking_directory(self):
        script = Path(__file__).resolve().parents[1] / "organize_files.py"
        payload = b"neutral fixture\n"
        for explicit_source in (False, True):
            with self.subTest(explicit_source=explicit_source):
                with tempfile.TemporaryDirectory() as directory:
                    cwd = Path(directory).resolve()
                    source = cwd / "input" if explicit_source else cwd
                    source.mkdir(exist_ok=True)
                    fixture = source / "group__example.txt"
                    fixture.write_bytes(payload)
                    arguments = [str(source)] if explicit_source else []

                    result = subprocess.run(
                        [sys.executable, str(script), *arguments],
                        cwd=cwd, capture_output=True, text=True, timeout=10,
                    )

                    output = cwd / "organized"
                    self.assertEqual(result.returncode, 0, result.stderr)
                    self.assertIn("Processed: 1", result.stdout)
                    self.assertIn(f"Output: {output}", result.stdout)
                    self.assertEqual((output / "group" / "example.txt").read_bytes(), payload)
                    self.assertEqual(fixture.read_bytes(), payload)
                    if explicit_source:
                        self.assertFalse((source / "organized").exists())
