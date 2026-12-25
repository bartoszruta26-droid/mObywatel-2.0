# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors

"""Distinguish Unicode paragraph separators from numbered physical rows."""

import tempfile
import unittest
from pathlib import Path

from clean_line_numbers import process_file


class NumberedPhysicalRowsTests(unittest.TestCase):
    def test_internal_paragraph_separator_survives_write_and_backup(self):
        original = "1  Alfa\u2029Drugi akapit\n2  Beta\n3  Gamma\n4  Delta\n5  Epsilon"
        expected = "Alfa\u2029Drugi akapit\nBeta\nGamma\nDelta\nEpsilon"
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "próba.txt"
            path.write_bytes(original.encode())
            self.assertTrue(process_file(path, dry_run=False)[0])
            self.assertEqual(path.read_bytes(), expected.encode())
            self.assertEqual(path.with_suffix(".txt.bak").read_bytes(), original.encode())

    def test_unicode_separators_alone_do_not_create_five_numbered_rows(self):
        with tempfile.TemporaryDirectory() as work:
            for index, separator in enumerate(("\u2028", "\u2029", "\u0085")):
                with self.subTest(separator=ascii(separator)):
                    path = Path(work) / f"próba-{index}.txt"
                    original = separator.join(f"{i}  Przykład {i}" for i in range(1, 6)).encode()
                    path.write_bytes(original)
                    changed, _ = process_file(path, dry_run=False)
                    self.assertFalse(changed)
                    self.assertEqual(path.read_bytes(), original)
                    self.assertFalse(path.with_suffix(".txt.bak").exists())


if __name__ == "__main__":
    unittest.main()
