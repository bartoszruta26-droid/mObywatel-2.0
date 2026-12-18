# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Offline scalar alignment checks using only synthetic GGUF header bytes."""
import io
import struct
import unittest

from scripts.inspect_qwen_gguf_metadata import inspect_metadata


def packed_string(value):
    data = value.encode("utf-8")
    return struct.pack("<Q", len(data)) + data


def entry(key, kind, data):
    return packed_string(key) + struct.pack("<I", kind) + data


class BooleanScalarTests(unittest.TestCase):
    def test_valid_boolean_does_not_shift_following_entries(self):
        for flag in (0, 1):
            with self.subTest(flag=flag):
                stream = self.fixture(flag)
                result = inspect_metadata(stream)
                self.assertEqual(result["result"], "PREFIX_OBSERVED")
                self.assertEqual(result["stopReason"], "ALL_ENTRIES")
                self.assertEqual(result["entriesObserved"], 3)
                self.assertEqual(result["observed"], {
                    "general.architecture": "qwen2",
                    "qwen2.block_count": 24,
                })
                self.assertEqual(stream.read(), b"fixture suffix")

    def test_invalid_boolean_cannot_be_reported_as_a_successful_prefix(self):
        for flag in (2, 255):
            with self.subTest(flag=flag):
                self.assertEqual(inspect_metadata(self.fixture(flag)), {
                    "result": "INVALID_OR_TRUNCATED_METADATA",
                })

    @staticmethod
    def fixture(flag):
        return io.BytesIO(
            struct.pack("<4sIQQ", b"GGUF", 3, 0, 3)
            + entry("general.architecture", 8, packed_string("qwen2"))
            + entry("fixture.boolean", 7, bytes([flag]))
            + entry("qwen2.block_count", 4, struct.pack("<I", 24))
            + b"fixture suffix"
        )
