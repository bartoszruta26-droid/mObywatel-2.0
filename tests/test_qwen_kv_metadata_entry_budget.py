# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check which synthetic metadata the offline KV estimate can actually use."""
import io
import struct
import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload
from scripts.inspect_qwen_gguf_metadata import MAX_ENTRIES, inspect_metadata


def entry(name, kind, value):
    key = name.encode("ascii")
    return struct.pack("<Q", len(key)) + key + struct.pack("<I", kind) + value


def fixture(value_within_budget):
    architecture = entry("general.architecture", 8, struct.pack("<Q", 5) + b"qwen2")
    rows = [architecture]
    for name, value in {
        "context_length": 1024, "block_count": 24, "embedding_length": 896,
        "attention.head_count": 14, "attention.head_count_kv": 2,
        "attention.key_length": 64,
    }.items():
        rows.append(entry("qwen2." + name, 4, struct.pack("<I", value)))
    value_length = entry("qwen2.attention.value_length", 4, struct.pack("<I", 32))
    filler = [entry(f"fixture.pad_{index}", 4, struct.pack("<I", index))
              for index in range(MAX_ENTRIES - len(rows))]
    if value_within_budget:
        rows += filler[:-1] + [value_length, filler[-1]]
    else:
        rows += filler + [value_length]
    header = struct.pack("<4sIQQ", b"GGUF", 3, 0, len(rows))
    boundary = len(header) + sum(map(len, rows[:MAX_ENTRIES]))
    return io.BytesIO(header + b"".join(rows)), boundary


class EntryBudgetHandoffTest(unittest.TestCase):
    def test_last_allowed_entry_can_supply_an_explicit_dimension(self):
        stream, boundary = fixture(True)
        receipt = inspect_metadata(stream)
        self.assertEqual("ENTRY_LIMIT", receipt["stopReason"])
        self.assertEqual(MAX_ENTRIES, receipt["entriesObserved"])
        self.assertEqual(boundary, stream.tell())
        result = estimate_kv_payload(receipt, 128, key_bytes=2, value_bytes=4)
        self.assertEqual(1572864, result["payloadBytes"])
        self.assertFalse(result["metadataComplete"])

    def test_one_entry_past_the_budget_does_not_complete_the_estimate(self):
        stream, boundary = fixture(False)
        receipt = inspect_metadata(stream)
        self.assertEqual("ENTRY_LIMIT", receipt["stopReason"])
        self.assertEqual(MAX_ENTRIES, receipt["entriesObserved"])
        self.assertEqual(boundary, stream.tell())
        self.assertNotIn("qwen2.attention.value_length", receipt["observed"])
        with self.assertRaises(ValueError):
            estimate_kv_payload(receipt, 128, key_bytes=2, value_bytes=4)


if __name__ == "__main__":
    unittest.main()
