# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic bare rows in Unicode-decimal listings, preserving physical endings."""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from clean_line_numbers import process_file, remove_line_numbers


class NonAsciiEmptyRowsTests(unittest.TestCase):
    def test_bare_non_ascii_decimal_label_is_a_blank_physical_line(self):
        for labels in ("١٢٣٤٥", "１２３４５", "१२३४५"):
            with self.subTest(labels=labels), TemporaryDirectory() as work:
                source = Path(work) / "listing.txt"
                original = (
                    f"\ufeff{labels[0]}  próba\r\n{labels[1]}\r{labels[2]}  czwórka\n"
                    f"{labels[3]}  druga kolumna\r\n{labels[4]}  ostatni"
                ).encode("utf-8")
                cleaned = "\ufeffpróba\r\n\rczwórka\ndruga kolumna\r\nostatni".encode("utf-8")
                source.write_bytes(original)
                self.assertTrue(process_file(source, dry_run=True)[0])
                self.assertEqual(source.read_bytes(), original)
                self.assertFalse(source.with_suffix(".txt.bak").exists())
                self.assertTrue(process_file(source, dry_run=False)[0])
                self.assertEqual(source.read_bytes(), cleaned)
                self.assertEqual(source.with_suffix(".txt.bak").read_bytes(), original)

    def test_wrong_padded_or_non_decimal_bare_label_is_not_accepted(self):
        for label in ("٣", "٠٢", "02", "²", "๒๐", "２ "):
            with self.subTest(label=label):
                listing = f"١  alpha\n{label}\n٣  beta\n٤  gamma\n٥  delta"
                self.assertEqual(remove_line_numbers(listing), listing)

    def test_bare_multidigit_label_preserves_blank_line(self):
        labels = [str(n).translate(str.maketrans("0123456789","０１２３４５６７８９"))
                  for n in range(1,12)]
        lines = [f"{label}  payload" if i != 10 else label
                 for i,label in enumerate(labels,1)]
        expected = ["payload" if i != 10 else "" for i in range(1,12)]
        self.assertEqual(remove_line_numbers("\n".join(lines)), "\n".join(expected))


if __name__ == "__main__":
    unittest.main()
