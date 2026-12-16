# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Keep ordinary numeric columns distinct from a line-number gutter."""
from pathlib import Path
import tempfile
import unittest

from clean_line_numbers import process_file


class PlainDecimalTableTest(unittest.TestCase):
    def test_decimal_and_scientific_row_labels_are_not_line_numbers(self):
        for suffix in (".0", "e0"):
            with self.subTest(suffix=suffix), tempfile.TemporaryDirectory() as work:
                path = Path(work) / "fikcyjna-tabela.txt"
                original = "".join(f"{i}{suffix}  próba {i}\n" for i in range(1, 7)).encode()
                path.write_bytes(original)
                self.assertFalse(process_file(path)[0])
                self.assertFalse(process_file(path, dry_run=False)[0])
                self.assertEqual(path.read_bytes(), original)
                self.assertEqual(list(Path(work).iterdir()), [path])

    def test_numbered_listing_keeps_numeric_text_after_the_gutter(self):
        values = ("1.0", "2e0", "-3.5e1", "0.0", "4E-2", "6.0")
        lines = [f"{value}  próbka\n" for value in values]
        original = "".join(f"{i}  {row}" for i, row in enumerate(lines, 1)).encode()
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "fikcyjny-listing.txt"
            path.write_bytes(original)
            changed, message = process_file(path, dry_run=False)
            self.assertTrue(changed, message)
            self.assertEqual(path.read_bytes(), "".join(lines).encode())
            self.assertEqual(path.with_suffix(".txt.bak").read_bytes(), original)
