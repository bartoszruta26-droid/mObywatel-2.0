# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""The local organizer restores separators, not URL or form encodings."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from organize_files import organize_files


class OrganizerLocalPunctuationTest(unittest.TestCase):
    def test_literal_percent_plus_and_space_remain_distinct(self):
        names = {
            "grupa+1__próba%20A.txt": ("grupa+1", "próba%20A.txt", b"percent"),
            "grupa+1__próba+A.txt": ("grupa+1", "próba+A.txt", b"plus"),
            "grupa+1__próba A.txt": ("grupa+1", "próba A.txt", b"space"),
        }
        with TemporaryDirectory() as work:
            root = Path(work)
            source, output = root / "source", root / "output"
            source.mkdir()
            for encoded, (_, _, payload) in names.items():
                (source / encoded).write_bytes(payload)

            result = organize_files(str(source), str(output))

            self.assertEqual((result["processed"], result["skipped"]), (3, 0))
            self.assertEqual(
                {p.relative_to(output).parts: p.read_bytes()
                 for p in output.rglob("*") if p.is_file()},
                {(directory, name): payload for directory, name, payload in names.values()},
            )
            self.assertEqual(
                {p.name: p.read_bytes() for p in source.iterdir()},
                {key: value[2] for key, value in names.items()},
            )
