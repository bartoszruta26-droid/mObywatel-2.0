# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import os
import struct
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts import inspect_qwen_gguf_header as header


class HeaderReadOffsetTest(unittest.TestCase):
    def test_regular_file_does_not_read_ahead(self):
        original = header.inspect_header
        offsets = []

        def observe(stream):
            result = original(stream)
            offsets.append(os.lseek(stream.fileno(), 0, os.SEEK_CUR))
            return result

        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "fixture.gguf"
            raw = struct.pack("<4sIQQ", b"GGUF", 3, 5, 7) + b"x" * 65536
            path.write_bytes(raw)
            with patch.object(header, "inspect_header", side_effect=observe):
                self.assertEqual("HEADER_OBSERVED", header.inspect_file(path)["result"])
            self.assertEqual([header.HEADER_SIZE], offsets)
            self.assertEqual(raw, path.read_bytes())


if __name__ == "__main__":
    unittest.main()
