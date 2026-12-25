# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic metadata keys only; no model, tensor, or external data."""
import io
import struct
import unittest

from scripts import inspect_qwen_gguf_metadata as metadata


def field(raw):
    return struct.pack("<Q", len(raw)) + raw


def entry(key, kind, value):
    return field(key.encode("utf-8")) + struct.pack("<I", kind) + value


def fixture(*entries):
    return struct.pack("<4sIQQ", b"GGUF", 3, 0, len(entries)) + b"".join(entries)


class MetadataKeySegments(unittest.TestCase):
    def test_unknown_but_well_formed_segment_names_do_not_change_known_values(self):
        raw = fixture(
            entry("general.architecture", 8, field(b"qwen2")),
            entry("demo_v2.sample_03.count", 4, struct.pack("<I", 12)),
            entry("qwen2.block_count", 4, struct.pack("<I", 7)),
        )
        result = metadata.inspect_metadata(io.BytesIO(raw))
        self.assertEqual(result["stopReason"], "ALL_ENTRIES")
        self.assertEqual(result["entriesObserved"], 3)
        self.assertEqual(result["bytesRead"], len(raw))
        self.assertEqual(result["observed"], {"general.architecture": "qwen2", "qwen2.block_count": 7})

    def test_invalid_key_after_a_valid_observation_returns_only_an_error(self):
        for spelling in ("demo..count", "demo.", ".demo", "Demo.count",
                         "demo.count ", "démo.count"):
            with self.subTest(spelling=spelling):
                raw = fixture(
                    entry("qwen2.block_count", 4, struct.pack("<I", 7)),
                    entry(spelling, 4, struct.pack("<I", 12)),
                )
                self.assertEqual(
                    metadata.inspect_metadata(io.BytesIO(raw)),
                    {"result": "INVALID_OR_TRUNCATED_METADATA"},
                )


if __name__ == "__main__":
    unittest.main()
