# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise the byte budget of the offline scalar metadata inspector."""
import io
import struct
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def size_prefixed(raw):
    return struct.pack("<Q", len(raw)) + raw


def string_entry(key, value):
    return size_prefixed(key) + struct.pack("<I", 8) + size_prefixed(value)


class MetadataTextBudgetTests(unittest.TestCase):
    def setUp(self):
        text = ("ż" * 5500).encode("utf-8")
        header = struct.pack("<4sIQQ", b"GGUF", 3, 0, 2)
        architecture = string_entry(b"general.architecture", b"qwen2")
        unreported = string_entry(b"general.name", text)
        self.raw = header + architecture + unreported
        self.text_start = len(self.raw) - len(text)

    def test_exact_budget_consumes_complete_text_but_not_trailing_bytes(self):
        stream = io.BytesIO(self.raw + b"outside the metadata")
        with patch.object(metadata, "MAX_BYTES", len(self.raw)):
            report = metadata.inspect_metadata(stream)
        self.assertEqual("ALL_ENTRIES", report["stopReason"])
        self.assertEqual(2, report["entriesObserved"])
        self.assertEqual({"general.architecture": "qwen2"}, report["observed"])
        self.assertEqual(len(self.raw), report["bytesRead"])
        self.assertEqual(len(self.raw), stream.tell())

    def test_one_byte_short_stops_before_reading_any_unreported_text(self):
        stream = io.BytesIO(self.raw)
        with patch.object(metadata, "MAX_BYTES", len(self.raw) - 1):
            report = metadata.inspect_metadata(stream)
        self.assertEqual("BYTE_LIMIT", report["stopReason"])
        self.assertEqual(1, report["entriesObserved"])
        self.assertEqual({"general.architecture": "qwen2"}, report["observed"])
        self.assertEqual(self.text_start, report["bytesRead"])
        self.assertEqual(self.text_start, stream.tell())


if __name__ == "__main__":
    unittest.main()
