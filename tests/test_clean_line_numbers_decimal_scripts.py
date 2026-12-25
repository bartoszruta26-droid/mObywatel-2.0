# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Cover local text listings with decimal digits from different writing systems."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from clean_line_numbers import process_file


class DecimalScriptTests(unittest.TestCase):
    def test_strict_decimal_gutters_do_not_normalize_unicode_in_payloads(self):
        payloads = ("Fikcyjna ١", "Fikcyjna ２", "Fikcyjna ³", "Fikcyjna Č", "Fikcyjna ż")
        endings = ("\r\n", "\n", "\r", "\r\n", "")
        for digits in ("１２３４５", "١٢٣٤٥"):
            with self.subTest(digits=digits), TemporaryDirectory() as work:
                source = Path(work) / "fixture.txt"
                backup = source.with_name("fixture.txt.bak")
                original = "".join(
                    digit + "    " + payload + ending
                    for digit, payload, ending in zip(digits, payloads, endings, strict=True)
                ).encode("utf-8")
                cleaned = "".join(
                    payload + ending for payload, ending in zip(payloads, endings, strict=True)
                ).encode("utf-8")
                source.write_bytes(original)

                self.assertTrue(process_file(source, dry_run=True)[0])
                self.assertEqual(source.read_bytes(), original)
                self.assertFalse(backup.exists())
                self.assertTrue(process_file(source, dry_run=False)[0])
                self.assertEqual(source.read_bytes(), cleaned)
                self.assertEqual(backup.read_bytes(), original)

    def test_superscript_is_not_a_decimal_line_number(self):
        with TemporaryDirectory() as work:
            source = Path(work) / "fixture.txt"
            original = "".join(f"{n}    Fikcyjna linia\n" for n in "１２³４５").encode("utf-8")
            source.write_bytes(original)
            self.assertFalse(process_file(source, dry_run=False)[0])
            self.assertEqual(source.read_bytes(), original)
            self.assertFalse(source.with_name("fixture.txt.bak").exists())
