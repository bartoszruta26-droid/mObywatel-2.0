# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Keep source exclusions distinct from decoded text filenames."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from organize_files import organize_files


class OrganizerNestedDotNameTests(unittest.TestCase):
    def test_literal_dot_name_is_kept_only_after_a_directory_segment(self):
        with TemporaryDirectory() as work:
            root = Path(work)
            source, output = root / "input", root / "output"
            source.mkdir()
            entries = {
                ".notatka.txt": b"excluded top-level text",
                "Grupa__.notatka.txt": "Fikcyjna notatka\r\n".encode("utf-8"),
                "Grupa__notatka.txt": b"separate plain text\n",
            }
            for name, payload in entries.items():
                (source / name).write_bytes(payload)

            result = organize_files(str(source), str(output))

            self.assertEqual((result["processed"], result["skipped"]), (2, 1))
            self.assertEqual(
                {p.relative_to(output).as_posix(): p.read_bytes()
                 for p in output.rglob("*") if p.is_file()},
                {"Grupa/.notatka.txt": entries["Grupa__.notatka.txt"],
                 "Grupa/notatka.txt": entries["Grupa__notatka.txt"]},
            )
            self.assertEqual(
                {p.name: p.read_bytes() for p in source.iterdir()}, entries,
            )


if __name__ == "__main__":
    unittest.main()
