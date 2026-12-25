# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify the documented retry uses a fresh output and preserves the first result."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


def files_under(directory):
    return {
        path.relative_to(directory).as_posix(): path.read_bytes()
        for path in directory.rglob("*")
        if path.is_file()
    }


class OrganizerRetryNewOutput(unittest.TestCase):
    def test_retry_after_output_collision_copies_all_files_without_changing_old_output(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            source, old, fresh = (root / name for name in ("source", "old", "new"))
            source.mkdir()
            (old / "m").mkdir(parents=True)
            fixtures = {"a.txt": b"first", "m__occupied.txt": b"second", "z.txt": b"third"}
            for name, content in fixtures.items():
                (source / name).write_bytes(content)
            (old / "m" / "occupied.txt").write_bytes(b"keep existing copy")

            def run(output):
                return subprocess.run(
                    [sys.executable, str(SCRIPT), str(source), str(output)],
                    cwd=root, capture_output=True, text=True, timeout=10,
                )

            failed = run(old)
            self.assertEqual(failed.returncode, 1, failed.stderr)
            self.assertIn("Files fully copied before failure: 1", failed.stderr)
            partial = {"a.txt": b"first", "m/occupied.txt": b"keep existing copy"}
            self.assertEqual(files_under(old), partial)

            retried = run(fresh)
            self.assertEqual(retried.returncode, 0, retried.stderr)
            self.assertIn("Processed: 3; skipped: 0", retried.stdout)
            self.assertEqual(files_under(fresh), {
                "a.txt": b"first", "m/occupied.txt": b"second", "z.txt": b"third",
            })
            self.assertEqual(files_under(old), partial)
            self.assertEqual(files_under(source), fixtures)
