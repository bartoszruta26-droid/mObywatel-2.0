# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Verify the organizer's CLI result when all inputs are excluded."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class OrganizerExcludedInputsTests(unittest.TestCase):
    def test_cli_reports_zero_copies_and_leaves_existing_output_untouched(self):
        script = Path(__file__).resolve().parents[1] / "organize_files.py"
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "input"
            output = root / "output"
            source.mkdir()
            output.mkdir()
            marker = output / "existing.txt"
            marker.write_bytes(b"existing output")
            (source / ".hidden.txt").write_bytes(b"excluded")
            (source / "_manifest.txt").write_bytes(b"excluded")
            nested = source / "nested"
            nested.mkdir()
            (nested / "ignored.txt").write_bytes(b"excluded")

            result = subprocess.run(
                [sys.executable, str(script), str(source), str(output)],
                capture_output=True, text=True, timeout=10,
            )

            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(result.stderr, "")
            self.assertEqual(
                result.stdout.splitlines(),
                ["Processed: 0; skipped: 3", f"Output: {output}"],
            )
            self.assertEqual(list(output.iterdir()), [marker])
            self.assertEqual(marker.read_bytes(), b"existing output")


if __name__ == "__main__":
    unittest.main()
