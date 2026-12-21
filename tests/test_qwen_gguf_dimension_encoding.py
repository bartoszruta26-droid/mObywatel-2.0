# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic metadata describing dimensions, not model tensors."""
import io
import struct
import unittest

from scripts.inspect_qwen_gguf_metadata import inspect_metadata


def entry(name, kind, value):
    key = name.encode("ascii")
    return struct.pack("<Q", len(key)) + key + struct.pack("<I", kind) + value


def fixture(dimension_type, dimension_bytes):
    header = struct.pack("<4sIQQ", b"GGUF", 3, 0, 2)
    architecture = entry("general.architecture", 8, struct.pack("<Q", 5) + b"qwen2")
    dimension = entry("qwen2.attention.head_count", dimension_type, dimension_bytes)
    return header + architecture + dimension


class DimensionEncodingTest(unittest.TestCase):
    def test_only_positive_unsigned_integer_encodings_are_observed(self):
        for kind, packing in ((4, "<I"), (10, "<Q")):
            with self.subTest(kind=kind):
                raw = fixture(kind, struct.pack(packing, 12))
                stream = io.BytesIO(raw + b"unread synthetic tail")
                report = inspect_metadata(stream)
                self.assertEqual(report["result"], "PREFIX_OBSERVED")
                self.assertEqual(report["observed"]["qwen2.attention.head_count"], 12)
                self.assertEqual(stream.tell(), len(raw))

    def test_same_numeric_value_in_signed_or_float_encoding_is_not_a_dimension(self):
        for kind, packing in ((5, "<i"), (11, "<q"), (6, "<f"), (12, "<d")):
            with self.subTest(kind=kind):
                self.assertEqual(inspect_metadata(io.BytesIO(fixture(kind, struct.pack(packing, 12)))),
                                 {"result": "INVALID_OR_TRUNCATED_METADATA"})

    def test_zero_unsigned_dimension_is_invalid_not_a_missing_field(self):
        for kind, packing in ((4, "<I"), (10, "<Q")):
            with self.subTest(kind=kind):
                self.assertEqual(inspect_metadata(io.BytesIO(fixture(kind, struct.pack(packing, 0)))),
                                 {"result": "INVALID_OR_TRUNCATED_METADATA"})
