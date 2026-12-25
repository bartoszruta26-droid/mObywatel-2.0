# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify nonbreaking spacing stays part of a fictional local text file."""
from pathlib import Path
import tempfile
import unittest

from clean_line_numbers import has_line_numbers, process_file


class NonbreakingTextTests(unittest.TestCase):
    def test_body_spacing_survives_removal_of_an_ascii_gutter(self):
        lines = ["Półka\u00a0A", "Próba 1\u202f234", "Próba\u00a0\u202fB",
                 "Część\u202fC", "Sygnał\u00a0D"]
        clean = ("\n".join(lines) + "\n").encode("utf-8")
        numbered = ("\n".join(f"{i}  {line}" for i, line in enumerate(lines, 1)) + "\n").encode("utf-8")
        with tempfile.TemporaryDirectory() as folder:
            file = Path(folder) / "fikcyjna-proba.txt"
            file.write_bytes(numbered)
            self.assertTrue(process_file(file, dry_run=True)[0])
            self.assertEqual(file.read_bytes(), numbered)
            self.assertFalse(file.with_suffix(".txt.bak").exists())
            self.assertTrue(process_file(file, dry_run=False)[0])
            self.assertEqual(file.read_bytes(), clean)
            self.assertEqual(file.with_suffix(".txt.bak").read_bytes(), numbered)

    def test_nonbreaking_text_separator_is_not_an_ascii_gutter(self):
        for space in ("\u00a0", "\u202f"):
            with self.subTest(space=ord(space)):
                text = "\n".join(f"{i}{space}{space}etykieta" for i in range(1, 6))
                self.assertFalse(has_line_numbers(text))


if __name__ == "__main__":
    unittest.main()
