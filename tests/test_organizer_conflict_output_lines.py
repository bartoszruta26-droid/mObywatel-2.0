# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors

"""Keep two ordinary file-conflict messages on a single readable line."""

import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


@unittest.skipUnless(os.name == "posix", "Control characters in file names require POSIX")
class OrganizerConflictOutputTests(unittest.TestCase):
    def test_existing_targets_and_blocked_parents_keep_the_literal_name(self):
        for parent in (False, True):
            with self.subTest(blocked_parent=parent), TemporaryDirectory() as work:
                root = Path(work).resolve()
                source, output = root / "input", root / "output"
                source.mkdir()
                output.mkdir()
                name = "próba\nz\todstępem"
                original = source / (name + ("__notes.txt" if parent else ".txt"))
                blocked = output / (name if parent else name + ".txt")
                original.write_bytes(b"synthetic new text")
                blocked.write_bytes(b"synthetic existing file")

                result = subprocess.run(
                    [sys.executable, str(SCRIPT), str(source), str(output)],
                    cwd=root, capture_output=True, encoding="utf-8", timeout=10,
                )
                self.assertEqual((result.returncode, result.stdout), (1, ""))
                lines = result.stderr.splitlines()
                self.assertEqual(len(lines), 1, repr(result.stderr))
                self.assertTrue(lines[0].isprintable(), repr(lines[0]))
                self.assertIn(repr(str(blocked)), lines[0])
                self.assertIn("Files fully copied before failure: 0.", lines[0])
                self.assertEqual(original.read_bytes(), b"synthetic new text")
                self.assertEqual(blocked.read_bytes(), b"synthetic existing file")
                self.assertEqual(list(output.iterdir()), [blocked])


if __name__ == "__main__":
    unittest.main()
