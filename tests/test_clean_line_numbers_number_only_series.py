# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Number-only text does not supply evidence of a numbering gutter."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from clean_line_numbers import process_file


class NumberOnlyTextTests(unittest.TestCase):
    def test_sequential_values_without_text_are_not_removed_or_backed_up(self):
        for original in (b"1\n2\n3\n4\n5\n", b"1  \r\n2  \r\n3  \r\n4  \r\n5  \r\n"):
            with self.subTest(original=original), TemporaryDirectory() as work:
                path = Path(work) / "synthetic-values.txt"
                path.write_bytes(original)
                self.assertFalse(process_file(path, dry_run=True)[0])
                self.assertFalse(process_file(path, dry_run=False)[0])
                self.assertEqual(path.read_bytes(), original)
                self.assertEqual(list(Path(work).iterdir()), [path])

    def test_verified_gutter_preserves_number_only_payload(self):
        original = b"1  17\r\n2  28\r\n3  39\r\n4  40\r\n5  51\r\n"
        with TemporaryDirectory() as work:
            path = Path(work) / "synthetic-gutter.txt"
            path.write_bytes(original)
            self.assertTrue(process_file(path, dry_run=False)[0])
            self.assertEqual(path.read_bytes(), b"17\r\n28\r\n39\r\n40\r\n51\r\n")
            self.assertEqual(path.with_name(path.name + ".bak").read_bytes(), original)


if __name__ == "__main__":
    unittest.main()
