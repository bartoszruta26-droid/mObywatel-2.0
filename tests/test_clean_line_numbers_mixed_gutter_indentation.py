# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import tempfile
import unittest
from pathlib import Path

from clean_line_numbers import process_file


class MixedGutterIndentationTests(unittest.TestCase):
    def test_shared_gutter_preserves_mixed_payload_indentation_byte_for_byte(self):
        original = (
            b"1\t \t alpha\r\n"
            b"2 \tbeta\r\n"
            b"3\t\t    gamma\r\n"
            b"4  delta\r\n"
            b"5 \t \tepsilon"
        )
        expected = b"\t alpha\r\nbeta\r\n    gamma\r\ndelta\r\n \tepsilon"
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "sample.txt"
            backup = source.with_suffix(".txt.bak")
            source.write_bytes(original)

            changed, message = process_file(source, dry_run=True)
            self.assertTrue(changed, message)
            self.assertEqual(source.read_bytes(), original)
            self.assertFalse(backup.exists())

            changed, message = process_file(source, dry_run=False)
            self.assertTrue(changed, message)
            self.assertEqual(source.read_bytes(), expected)
            self.assertEqual(backup.read_bytes(), original)
