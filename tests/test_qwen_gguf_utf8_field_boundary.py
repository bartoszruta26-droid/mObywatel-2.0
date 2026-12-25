# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise UTF-8 field boundaries in inert GGUF metadata."""
import io
import struct
import unittest

from scripts import inspect_qwen_gguf_metadata as metadata


def string(raw):
    return struct.pack("<Q", len(raw)) + raw


def entry(key, raw):
    return string(key.encode("ascii")) + struct.pack("<I", 8) + string(raw)


class MetadataUtf8FieldBoundaryTests(unittest.TestCase):
    def test_four_byte_character_may_cross_a_chunk_but_not_end_incomplete(self):
        glyph = "🟦".encode("utf-8")
        header = struct.pack("<4sIQQ", b"GGUF", 3, 0, 2)
        next_entry = entry("general.architecture", b"qwen2")
        tail = b"unexamined"
        for first_bytes in (1, 2, 3):
            prefix = b"x" * (8192 - first_bytes)
            with self.subTest(first_bytes=first_bytes, complete=True):
                first = entry("general.name", prefix + glyph)
                stream = io.BytesIO(header + first + next_entry + tail)
                result = metadata.inspect_metadata(stream)
                self.assertEqual(result["result"], "PREFIX_OBSERVED")
                self.assertEqual(result["observed"], {"general.architecture": "qwen2"})
                self.assertEqual(stream.read(), tail)
            with self.subTest(first_bytes=first_bytes, complete=False):
                first = entry("general.name", prefix + glyph[:3])
                stream = io.BytesIO(header + first + next_entry + tail)
                self.assertEqual(metadata.inspect_metadata(stream), {
                    "result": "INVALID_OR_TRUNCATED_METADATA",
                })
                self.assertEqual(stream.read(), next_entry + tail)
