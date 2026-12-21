# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors

"""Blank numbered rows must not dictate the width of the numeric gutter."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from clean_line_numbers import process_file


class CleanupPaddedBlankRowsTests(unittest.TestCase):
    def test_blank_rows_do_not_narrow_the_gutter_or_lose_their_extra_spaces(self):
        original = b"1  \r\n2    alpha\n3      \r\n4      beta\r\n5     "
        expected = b"\r\nalpha\n  \r\n  beta\r\n "
        with TemporaryDirectory() as work:
            source = Path(work) / "padded-fixture.txt"
            backup = source.with_name(source.name + ".bak")
            source.write_bytes(original)

            self.assertTrue(process_file(source)[0])
            self.assertEqual(source.read_bytes(), original)
            self.assertFalse(backup.exists())
            self.assertTrue(process_file(source, dry_run=False)[0])
            self.assertEqual(source.read_bytes(), expected)
            self.assertEqual(backup.read_bytes(), original)
