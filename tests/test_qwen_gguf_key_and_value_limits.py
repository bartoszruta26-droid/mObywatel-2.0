# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise separate byte limits for keys and values in inert GGUF metadata."""
import io
import struct
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def string(value):
    data = value.encode("utf-8")
    return struct.pack("<Q", len(data)) + data


def entry(key, kind, body):
    return string(key) + struct.pack("<I", kind) + body


def header(count):
    return struct.pack("<4sIQQ", b"GGUF", 3, 0, count)


DIMENSION = entry("qwen2.block_count", 4, struct.pack("<I", 24))


class GgufKeyAndStringLimits(unittest.TestCase):
    def test_key_at_limit_is_read_and_one_extra_byte_is_not_consumed(self):
        key = "general.synthetic_note"
        limit = len(key.encode("ascii"))
        accepted = header(2) + DIMENSION + entry(key, 8, string("A"))
        refused = header(2) + DIMENSION + entry(key + "x", 8, string("A"))
        with patch.object(metadata, "MAX_KEY_BYTES", limit):
            good = metadata.inspect_metadata(io.BytesIO(accepted))
            self.assertEqual((good["stopReason"], good["entriesObserved"]), ("ALL_ENTRIES", 2))
            source = io.BytesIO(refused)
            stopped = metadata.inspect_metadata(source)
        self.assertEqual((stopped["stopReason"], stopped["entriesObserved"]), ("KEY_LIMIT", 1))
        self.assertEqual(stopped["bytesRead"], len(header(2) + DIMENSION) + 8)
        self.assertEqual(source.tell(), stopped["bytesRead"])
        self.assertTrue(source.read().startswith((key + "x").encode("ascii")))
        self.assertEqual(stopped["observed"], {"qwen2.block_count": 24})

    def test_value_uses_utf8_bytes_not_visible_characters(self):
        key = "general.note"
        location = header(2) + DIMENSION + string(key) + struct.pack("<I", 8)
        with patch.object(metadata, "MAX_STRING_BYTES", 4):
            good = metadata.inspect_metadata(io.BytesIO(location + string("ąŁ")))
            self.assertEqual((good["stopReason"], good["entriesObserved"]), ("ALL_ENTRIES", 2))
            source = io.BytesIO(location + string("ąŁX"))
            stopped = metadata.inspect_metadata(source)
        self.assertEqual((stopped["stopReason"], stopped["entriesObserved"]), ("STRING_LIMIT", 1))
        self.assertEqual(stopped["bytesRead"], len(location) + 8)
        self.assertEqual(source.tell(), stopped["bytesRead"])
        self.assertEqual(source.read(), "ąŁX".encode("utf-8"))
        self.assertEqual(stopped["observed"], {"qwen2.block_count": 24})


if __name__ == "__main__":
    unittest.main()
