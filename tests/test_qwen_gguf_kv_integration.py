# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise metadata-to-payload handoff with synthetic GGUF headers."""
import io
import struct
import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload
from scripts.inspect_qwen_gguf_metadata import inspect_metadata


def entry(key, kind, value):
    name = key.encode("ascii")
    return struct.pack("<Q", len(name)) + name + struct.pack("<I", kind) + value


def fixture(architecture="qwen2", partial=False, explicit=True):
    name = architecture.encode("utf-8")
    entries = [entry("general.architecture", 8, struct.pack("<Q", len(name)) + name)]
    dimensions = {"context_length": 32768, "block_count": 24, "embedding_length": 896,
                  "attention.head_count": 14, "attention.head_count_kv": 2}
    if explicit:
        dimensions.update({"attention.key_length": 64, "attention.value_length": 64})
    entries.extend(entry("qwen2." + key, 4, struct.pack("<I", value))
                   for key, value in dimensions.items())
    if partial:
        entries.append(entry("tokenizer.ggml.tokens", 9, b""))
    prefix = struct.pack("<4sIQQ", b"GGUF", 3, 1, len(entries)) + b"".join(entries)
    return prefix


class QwenGgufKvIntegrationTest(unittest.TestCase):
    def test_complete_metadata_flows_into_dense_payload(self):
        data = fixture(explicit=False)
        stream = io.BytesIO(data + b"unread tensor bytes")
        observed = inspect_metadata(stream)
        self.assertEqual("ALL_ENTRIES", observed["stopReason"])
        result = estimate_kv_payload(observed, 2048)
        self.assertEqual(24 * 1024**2, result["payloadBytes"])
        self.assertTrue(result["metadataComplete"])
        self.assertEqual(len(data), stream.tell())

    def test_partial_prefix_with_explicit_dimensions(self):
        data = fixture(partial=True)
        stream = io.BytesIO(data + b"unread array payload")
        observed = inspect_metadata(stream)
        self.assertEqual("ARRAY_NOT_READ", observed["stopReason"])
        result = estimate_kv_payload(observed, 4096)
        self.assertEqual(48 * 1024**2, result["payloadBytes"])
        self.assertFalse(result["metadataComplete"])
        self.assertEqual(len(data), stream.tell())

    def test_partial_prefix_missing_dimensions_is_not_estimated(self):
        observed = inspect_metadata(io.BytesIO(fixture(partial=True, explicit=False)))
        self.assertEqual("ARRAY_NOT_READ", observed["stopReason"])
        with self.assertRaises(ValueError):
            estimate_kv_payload(observed, 2048)

    def test_other_architecture_and_truncation_are_not_estimated(self):
        for data in (fixture(architecture="llama"), fixture()[:-1], b"GGUF"):
            with self.subTest(data_length=len(data)), self.assertRaises(ValueError):
                estimate_kv_payload(inspect_metadata(io.BytesIO(data)), 2048)


if __name__ == "__main__":
    unittest.main()
