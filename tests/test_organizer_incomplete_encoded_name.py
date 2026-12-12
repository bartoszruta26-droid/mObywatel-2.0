# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""An incomplete encoded filename should be diagnosed, not shortened."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class OrganizerIncompleteEncodedNameTests(unittest.TestCase):
    def test_trailing_separator_does_not_create_an_output_file(self):
        script = Path(__file__).resolve().parents[1] / "organize_files.py"
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source, output = root / "input", root / "output"
            source.mkdir()
            fixture = source / "group__note__"
            fixture.write_bytes(b"fictional notes")

            result = subprocess.run(
                [sys.executable, str(script), str(source), str(output)],
                capture_output=True, encoding="utf-8", timeout=10,
            )
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn("group__note__", result.stderr)
            self.assertIn("Unsafe encoded path", result.stderr)
            self.assertEqual(fixture.read_bytes(), b"fictional notes")
            self.assertEqual(list(output.rglob("*")), [])
