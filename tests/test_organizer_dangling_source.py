# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""A missing link target is a skipped entry, not a failed copy batch."""
import tempfile
import unittest
from pathlib import Path

from organize_files import organize_files


class OrganizerDanglingSourceTest(unittest.TestCase):
    def test_dangling_link_is_skipped_between_regular_files(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source, output = root / "source", root / "output"
            source.mkdir()
            # The encoded names would otherwise share a destination folder.
            (source / "series__a.txt").write_bytes(b"first fixture\n")
            (source / "series__z.txt").write_bytes(b"last fixture\n")
            link = source / "series__m.txt"
            try:
                link.symlink_to("removed-fixture.txt")
            except (NotImplementedError, OSError):
                self.skipTest("Filesystem does not support fixture symlinks")
            self.assertFalse(link.exists())
            result = organize_files(str(source), str(output))
            self.assertEqual((result["processed"], result["skipped"]), (2, 1))
            copies = output / "series"
            self.assertEqual(sorted(path.name for path in copies.iterdir()), ["a.txt", "z.txt"])
            self.assertEqual((copies / "a.txt").read_bytes(), b"first fixture\n")
            self.assertEqual((copies / "z.txt").read_bytes(), b"last fixture\n")
            self.assertTrue(link.is_symlink())
            self.assertEqual(link.readlink(), Path("removed-fixture.txt"))
