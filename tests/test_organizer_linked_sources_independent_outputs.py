# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Two names sharing an original inode still produce independent copies."""
import errno
import os
from pathlib import Path
import tempfile
import unittest

from organize_files import organize_files


class OrganizerLinkedSourcesTests(unittest.TestCase):
    def test_existing_hardlinks_copy_to_independent_text_files(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            source, output = root / "incoming", root / "output"
            source.mkdir()
            first = source / "album A__notes.txt"
            second = source / "album B__notes.txt"
            original = b"fixture line\r\n"
            first.write_bytes(original)
            try:
                os.link(first, second)
            except OSError as error:
                if error.errno in {errno.ENOSYS, errno.ENOTSUP, errno.EPERM}:
                    self.skipTest("Fixture filesystem does not support hard links")
                raise
            self.assertTrue(first.samefile(second))

            result = organize_files(str(source), str(output))
            self.assertEqual((result["processed"], result["skipped"]), (2, 0))
            a = output / "album A" / "notes.txt"
            b = output / "album B" / "notes.txt"
            self.assertEqual((a.read_bytes(), b.read_bytes()), (original, original))
            self.assertFalse(a.samefile(b))
            self.assertFalse(a.samefile(first))
            self.assertFalse(b.samefile(second))

            a.write_bytes(b"edited output\n")
            self.assertEqual(b.read_bytes(), original)
            self.assertEqual(first.read_bytes(), original)
            self.assertEqual(second.read_bytes(), original)


if __name__ == "__main__":
    unittest.main()
