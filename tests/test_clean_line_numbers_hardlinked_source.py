# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
import os
import tempfile
import unittest
from pathlib import Path

from clean_line_numbers import process_file


class HardLinkedSourceTest(unittest.TestCase):
    def test_cleaning_one_name_does_not_rewrite_its_other_hard_link(self):
        original = b"1  alpha\r\n2  beta\r\n3  gamma\r\n4  delta\r\n5  epsilon\r\n"
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / "working.txt"
            sibling = Path(folder) / "unchanged.txt"
            backup = source.with_name("working.txt.bak")
            source.write_bytes(original)
            os.link(source, sibling)
            self.assertTrue(source.samefile(sibling))

            self.assertTrue(process_file(source, dry_run=True)[0])
            self.assertTrue(source.samefile(sibling))
            self.assertEqual(source.read_bytes(), original)
            self.assertFalse(backup.exists())

            result = process_file(source, dry_run=False)
            self.assertTrue(result[0], result[1])
            self.assertEqual(source.read_bytes(), b"alpha\r\nbeta\r\ngamma\r\ndelta\r\nepsilon\r\n")
            self.assertEqual(sibling.read_bytes(), original)
            self.assertEqual(backup.read_bytes(), original)
            self.assertFalse(source.samefile(sibling))
