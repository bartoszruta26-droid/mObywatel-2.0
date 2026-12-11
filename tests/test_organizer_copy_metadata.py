# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Check that the local organizer preserves file modification times."""

import os
import tempfile
import unittest
from pathlib import Path

from organize_files import organize_files


class OrganizerCopyMetadataTests(unittest.TestCase):
    def test_nested_copy_preserves_source_modification_time(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            source = root / "source"
            output = root / "output"
            source.mkdir()
            original = source / "group__sample.txt"
            original.write_bytes(b"fixture\r\n")
            timestamp = 946684800
            os.utime(original, (timestamp, timestamp))
            expected_mtime_ns = original.stat().st_mtime_ns

            result = organize_files(str(source), str(output))

            copy = output / "group" / "sample.txt"
            self.assertEqual(result["processed"], 1)
            self.assertEqual(copy.read_bytes(), b"fixture\r\n")
            self.assertEqual(copy.stat().st_mtime_ns, expected_mtime_ns)
            self.assertEqual(original.stat().st_mtime_ns, expected_mtime_ns)
