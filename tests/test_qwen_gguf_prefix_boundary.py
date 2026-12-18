# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check the metadata prefix budget with a small, entirely synthetic fixture."""
import io
import struct
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


class TracedBytes(io.BytesIO):
    def __init__(self, raw):
        super().__init__(raw)
        self.read_ends = []

    def read(self, size=-1):
        self.read_ends.append(self.tell() + size)
        return super().read(size)


def field(key, value):
    key = key.encode("ascii")
    return struct.pack("<Q", len(key)) + key + struct.pack("<II", 4, value)


def source(count, *fields):
    return struct.pack("<4sIQQ", b"GGUF", 3, 1, count) + b"".join(fields)


class PrefixByteLimitTests(unittest.TestCase):
    def setUp(self):
        self.first = field("qwen2.block_count", 4)
        self.second = field("qwen2.context_length", 128)
        self.limit = len(source(1, self.first))

    def inspect(self, raw, limit):
        stream = TracedBytes(raw)
        with patch.object(metadata, "MAX_BYTES", limit):
            result = metadata.inspect_metadata(stream)
        self.assertTrue(all(end <= limit for end in stream.read_ends), stream.read_ends)
        self.assertEqual(result["bytesRead"], stream.tell())
        return result

    def test_final_field_fits_the_budget_exactly(self):
        result = self.inspect(source(1, self.first) + b"not metadata", self.limit)
        self.assertEqual(result["stopReason"], "ALL_ENTRIES")
        self.assertEqual(result["bytesRead"], self.limit)
        self.assertEqual(result["observed"], {"qwen2.block_count": 4})

    def test_next_field_stays_unread_when_budget_is_exhausted(self):
        result = self.inspect(source(2, self.first, self.second), self.limit)
        self.assertEqual(result["stopReason"], "BYTE_LIMIT")
        self.assertEqual(result["bytesRead"], self.limit)
        self.assertEqual(result["entriesObserved"], 1)
        self.assertEqual(result["observed"], {"qwen2.block_count": 4})

    def test_field_missing_one_budget_byte_is_not_reported(self):
        result = self.inspect(source(1, self.first), self.limit - 1)
        self.assertEqual(result["stopReason"], "BYTE_LIMIT")
        self.assertEqual(result["bytesRead"], self.limit - 4)
        self.assertEqual(result["entriesObserved"], 0)
        self.assertEqual(result["observed"], {})


if __name__ == "__main__":
    unittest.main()
