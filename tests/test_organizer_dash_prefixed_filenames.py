# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Keep leading hyphens literal in local organizer filenames."""

from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


class DashPrefixedFilenameTests(unittest.TestCase):
    def test_literal_names_do_not_become_help_or_missing_files(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            source, output = folder / "input", folder / "output"
            source.mkdir()
            entries = [
                ("--help", "--help", b"first synthetic note\n"),
                ("--notes__-plan.txt", "--notes/-plan.txt", b"second synthetic note\r\n"),
                ("draft__--help", "draft/--help", b"third synthetic note\n"),
            ]
            for name, _, content in entries:
                (source / name).write_bytes(content)
            outcome = subprocess.run(
                [sys.executable, str(SCRIPT), str(source), str(output)],
                cwd=folder, capture_output=True, text=True, timeout=10,
            )

            self.assertEqual(outcome.returncode, 0, outcome.stderr)
            self.assertEqual(outcome.stderr, "")
            self.assertIn("Processed: 3; skipped: 0", outcome.stdout)
            self.assertNotIn("Usage:", outcome.stdout)
            self.assertEqual(
                {path.relative_to(output).as_posix() for path in output.rglob("*") if path.is_file()},
                {relative for _, relative, _ in entries},
            )
            for name, relative, content in entries:
                with self.subTest(name=name):
                    self.assertEqual((source / name).read_bytes(), content)
                    self.assertEqual((output / relative).read_bytes(), content)
