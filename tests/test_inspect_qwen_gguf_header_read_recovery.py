# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Read failures must close the stream and not poison later inspection."""
import struct
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts import inspect_qwen_gguf_header as header


class HeaderReadRecoveryTest(unittest.TestCase):
    def test_io_error_closes_stream_and_retry_observes_unchanged_header(self):
        opened = []

        def fail_while_reading(stream):
            self.assertFalse(stream.closed)
            opened.append(stream)
            raise OSError("synthetic read interruption")

        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "fixture.gguf"
            raw = struct.pack("<4sIQQ", b"GGUF", 3, 0, 0)
            path.write_bytes(raw)

            with patch.object(header, "inspect_header", side_effect=fail_while_reading):
                self.assertEqual(header.inspect_file(path), {"result": "IO_ERROR"})
            self.assertEqual(len(opened), 1)
            self.assertTrue(opened[0].closed)

            self.assertEqual(header.inspect_file(path), {
                "result": "HEADER_OBSERVED", "version": 3,
                "tensorCount": 0, "metadataCount": 0,
            })
            self.assertEqual(path.read_bytes(), raw)


if __name__ == "__main__":
    unittest.main()
