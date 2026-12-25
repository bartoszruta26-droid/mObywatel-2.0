# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic metadata receipts only; no model, device, or filesystem input."""
import io
import struct
import unittest

from scripts import inspect_qwen_gguf_metadata as metadata


def entry(name, kind, value):
    key = name.encode("ascii")
    return struct.pack("<Q", len(key)) + key + struct.pack("<I", kind) + value


def fixture(architecture):
    dimension = entry("qwen2.block_count", 4, struct.pack("<I", 7))
    return struct.pack("<4sIQQ", b"GGUF", 3, 1, 2) + dimension + architecture


class ArchitectureScalarTypeTests(unittest.TestCase):
    def test_numeric_and_boolean_architecture_are_not_valid_prefixes(self):
        for kind, value in ((4, struct.pack("<I", 7)), (7, b"\x01"), (10, struct.pack("<Q", 7))):
            with self.subTest(kind=kind):
                raw = fixture(entry("general.architecture", kind, value))
                stream = io.BytesIO(raw + b"unread-tensor-tail")
                self.assertEqual({"result": "INVALID_OR_TRUNCATED_METADATA"},
                                 metadata.inspect_metadata(stream))
                self.assertEqual(len(raw) - len(value), stream.tell())  # Stop before the invalid value.

    def test_empty_text_architecture_remains_unknown_not_invalid(self):
        raw = fixture(entry("general.architecture", 8, struct.pack("<Q", 0)))
        stream = io.BytesIO(raw + b"unread-tensor-tail")
        report = metadata.inspect_metadata(stream)
        self.assertEqual("PREFIX_OBSERVED", report["result"])
        self.assertEqual("ALL_ENTRIES", report["stopReason"])
        self.assertEqual(2, report["entriesObserved"])
        self.assertEqual({"qwen2.block_count": 7, "general.architecture": "OTHER"},
                         report["observed"])
        self.assertEqual(len(raw), report["bytesRead"])
        self.assertEqual(len(raw), stream.tell())
