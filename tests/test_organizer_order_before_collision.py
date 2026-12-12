# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Check deterministic partial results when directory entries arrive unsorted."""

import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from organize_files import organize_files


class OrganizerOrderBeforeCollisionTests(unittest.TestCase):
    def test_filename_order_controls_which_files_are_copied_before_collision(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            source, output = root / "input", root / "output"
            source.mkdir()
            output.mkdir()
            files = {
                "a-first.txt": b"first",
                "m-existing.txt": b"blocked",
                "z-last.txt": b"last",
            }
            for filename, data in files.items():
                (source / filename).write_bytes(data)
            occupied = output / "m-existing.txt"
            occupied.write_bytes(b"keep this")

            real_iterdir = Path.iterdir

            def reverse_source_entries(path):
                if path == source:
                    return iter(source / name for name in reversed(files))
                return real_iterdir(path)

            with patch.object(Path, "iterdir", new=reverse_source_entries):
                with self.assertRaises(FileExistsError):
                    organize_files(str(source), str(output))

            first_copy = output / "a-first.txt"
            self.assertTrue(first_copy.is_file(), "the first filename must be copied before the collision")
            self.assertEqual(first_copy.read_bytes(), files["a-first.txt"])
            self.assertEqual(occupied.read_bytes(), b"keep this")
            self.assertFalse((output / "z-last.txt").exists())
            self.assertEqual({path.name: path.read_bytes() for path in source.iterdir()}, files)
