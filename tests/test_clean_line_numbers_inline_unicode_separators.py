# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Preserve Unicode separators in the content of physical text lines."""
from pathlib import Path
import tempfile
import unittest

from clean_line_numbers import process_file


class InlineUnicodeSeparatorTest(unittest.TestCase):
    def test_preview_and_write_preserve_separators_inside_physical_lines(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for index, separator in enumerate(("\u2028", "\u2029", "\u0085")):
                with self.subTest(codepoint=f"U+{ord(separator):04X}"):
                    source = root / f"próba-{index}.txt"
                    backup = source.with_name(source.name + ".bak")
                    payload = ["Początek", f"Przed{separator}po", "Trzeci", "Czwarty", "Koniec"]
                    ends = ["\r\n", "\n", "\r\n", "\n", ""]
                    numbered = "".join(f"{row}  {body}{end}"
                                       for row, (body, end) in enumerate(zip(payload, ends), 1))
                    plain = "".join(body + end for body, end in zip(payload, ends))
                    original = numbered.encode("utf-8")
                    source.write_bytes(original)

                    self.assertTrue(process_file(source)[0])
                    self.assertEqual(source.read_bytes(), original)
                    self.assertFalse(backup.exists())

                    self.assertTrue(process_file(source, dry_run=False)[0])
                    self.assertEqual(source.read_bytes(), plain.encode("utf-8"))
                    self.assertEqual(backup.read_bytes(), original)


if __name__ == "__main__":
    unittest.main()
