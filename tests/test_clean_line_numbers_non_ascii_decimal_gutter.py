# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check literal non-ASCII decimal digits in a synthetic text listing."""
from pathlib import Path
import tempfile
import unittest

from clean_line_numbers import process_file


class NonAsciiDecimalGutterTests(unittest.TestCase):
    def test_numbered_arabic_indic_gutter_leaves_polish_payload_and_original_backup(self):
        digits = "١٢٣٤٥٦"
        rows = ["Próba ١\n", "  Próbka ٢\n", "Trzeci znak ٣\n",
                "Czwarty znak ٤\n", "  Piąty znak ٥\n", "Koniec ٦"]
        original = "".join(f"{digit}  {row}" for digit, row in zip(digits, rows)).encode("utf-8")
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "tekst-próbny.txt"
            path.write_bytes(original)
            changed, msg = process_file(path, dry_run=False)
            self.assertTrue(changed, msg)
            self.assertEqual(path.read_bytes(), "".join(rows).encode("utf-8"))
            self.assertEqual(path.with_suffix(".txt.bak").read_bytes(), original)

    def test_nonsequential_arabic_indic_labels_are_preserved(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "tekst-próbny.txt"
            original = "".join(f"{digit}  Próbka\n" for digit in "١٢٤٥٦٧").encode("utf-8")
            path.write_bytes(original)
            self.assertFalse(process_file(path, dry_run=False)[0])
            self.assertEqual(path.read_bytes(), original)
            self.assertEqual(list(Path(directory).iterdir()), [path])


if __name__ == "__main__":
    unittest.main()
