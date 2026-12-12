# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 bartoszruta26-droid

"""Check that valid zero-byte placeholders are copied and counted."""

import tempfile
import unittest
from pathlib import Path

from organize_files import organize_files


class OrganizerEmptyFileTests(unittest.TestCase):
    def test_empty_regular_input_is_copied_not_counted_as_skipped(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "source"
            output = root / "output"
            source.mkdir()
            empty = source / "group__placeholder.txt"
            empty.touch()
            (source / "group__text.txt").write_bytes(b"synthetic\n")

            result = organize_files(str(source), str(output))

            self.assertEqual((result["processed"], result["skipped"]), (2, 0))
            self.assertEqual((output / "group" / "placeholder.txt").read_bytes(), b"")
            self.assertEqual((output / "group" / "text.txt").read_bytes(), b"synthetic\n")
            self.assertEqual(empty.read_bytes(), b"")
