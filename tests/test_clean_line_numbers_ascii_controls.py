# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import tempfile
import unittest
from pathlib import Path

from clean_line_numbers import process_file


class AsciiControlsInText(unittest.TestCase):
    def test_form_feed_and_vertical_tab_inside_text_survive_cleanup(self):
        payloads = (b"alpha\f2  nested", b"beta\v3  nested", b"gamma", b"delta", b"epsilon")
        original = b"".join(str(i).encode() + b"  " + row + b"\n"
                            for i, row in enumerate(payloads, 1))
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "fixture.txt"
            path.write_bytes(original)
            changed, message = process_file(path, dry_run=False)
            self.assertTrue(changed, message)
            self.assertEqual(path.read_bytes(), b"\n".join(payloads) + b"\n")
            self.assertEqual(path.with_suffix(".txt.bak").read_bytes(), original)

    def test_non_horizontal_whitespace_is_not_a_number_gutter(self):
        for separator in (b"\f ", b"\v "):
            with self.subTest(separator=separator), tempfile.TemporaryDirectory() as directory:
                path = Path(directory) / "fixture.txt"
                original = b"".join(str(i).encode() + separator + b"synthetic\n"
                                    for i in range(1, 6))
                path.write_bytes(original)
                changed, _ = process_file(path, dry_run=False)
                self.assertFalse(changed)
                self.assertEqual(path.read_bytes(), original)
                self.assertFalse(path.with_suffix(".txt.bak").exists())
