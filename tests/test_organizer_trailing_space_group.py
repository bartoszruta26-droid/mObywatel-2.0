# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Check meaningful terminal spaces in ordinary group names, where supported."""
import tempfile
import unittest
from pathlib import Path

from organize_files import organize_files


class OrganizerTrailingSpaceGroup(unittest.TestCase):
    def test_group_name_with_terminal_space_is_not_merged_with_plain_name(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            source, output, probe = root / "source", root / "output", root / "probe"
            source.mkdir()
            probe.mkdir()
            (probe / "notes").mkdir()
            try:
                (probe / "notes ").mkdir()
            except OSError:
                self.skipTest("temporary filesystem does not support distinct spaced directories")

            fixtures = {
                "próby__notes__opis.txt": b"ordinary synthetic note\n",
                "próby__notes __opis.txt": b"distinct synthetic note\n",
            }
            for name, content in fixtures.items():
                (source / name).write_bytes(content)

            result = organize_files(str(source), str(output))

            self.assertEqual((result["processed"], result["skipped"]), (2, 0))
            self.assertEqual(
                {path.name for path in (output / "próby").iterdir()}, {"notes", "notes "},
            )
            for name, content in fixtures.items():
                expected = output.joinpath(*name.split("__"))
                self.assertEqual(expected.read_bytes(), content)
                self.assertEqual((source / name).read_bytes(), content)
