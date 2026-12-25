# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Nested text copies retain literal folder names and source bytes."""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from organize_files import organize_files


class NestedLiteralFolder(unittest.TestCase):
    def test_period_in_middle_folder_is_not_treated_as_an_extension(self):
        with TemporaryDirectory() as directory:
            root = Path(directory)
            source, target = root / "source", root / "target"
            source.mkdir()
            payload = "Fikcyjna notatka: żółć\r\n".encode()
            original = source / "Próby__wersja 1.2__tekst__notatka.txt"
            original.write_bytes(payload)
            result = organize_files(str(source), str(target))
            destination = target / "Próby" / "wersja 1.2" / "tekst" / "notatka.txt"
            self.assertEqual(result["processed"], 1)
            self.assertEqual(result["skipped"], 0)
            self.assertEqual(destination.read_bytes(), payload)
            self.assertEqual(original.read_bytes(), payload)
            self.assertEqual([path for path in target.rglob("*") if path.is_file()],
                             [destination])
