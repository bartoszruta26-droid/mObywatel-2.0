# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Distinguish a known zero memory budget from an unavailable local reading."""

from contextlib import redirect_stdout
from io import StringIO
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def synthetic_prefix():
    def text(value):
        raw = value.encode("ascii")
        return struct.pack("<Q", len(raw)) + raw

    fields = [text("general.architecture") + struct.pack("<I", 8) + text("qwen2")]
    for name, value in (("context_length", 2048), ("block_count", 2),
                        ("embedding_length", 64), ("attention.head_count", 4)):
        fields.append(text("qwen2." + name) + struct.pack("<II", 4, value))
    return struct.pack("<4sIQQ", b"GGUF", 3, 1, len(fields)) + b"".join(fields)


class AutoKvMemorySnapshotTests(unittest.TestCase):
    def test_only_a_valid_observation_produces_a_memory_plan(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            model = folder / "toy-metadata.gguf"
            model.write_bytes(synthetic_prefix())
            snapshot = folder / "memory.txt"
            read_snapshot = metadata.available_memory_bytes

            def report(contents):
                if contents is None:
                    snapshot.unlink()
                else:
                    snapshot.write_text(contents, encoding="ascii")
                out = StringIO()
                with patch.object(metadata, "available_memory_bytes",
                                  side_effect=lambda: read_snapshot(snapshot)), redirect_stdout(out):
                    status = metadata.main([str(model), "--auto-kv", "0", "1"])
                return status, json.loads(out.getvalue())

            status, zero = report("MemFree: 30 kB\nMemAvailable: 0 kB\n")
            self.assertEqual(status, 0)
            self.assertEqual(zero["memoryPlan"]["availableBytes"], 0)
            self.assertEqual(zero["kvBudget"]["budgetBytes"], 0)
            self.assertEqual(zero["kvBudget"]["maxContextTokens"], 0)

            for unavailable in ("MemFree: 30 kB\n", "MemAvailable: 30 MB\n", None):
                with self.subTest(unavailable=unavailable):
                    status, failed = report(unavailable)
                    self.assertEqual(status, 1)
                    self.assertEqual(failed["result"], "PREFIX_OBSERVED")
                    self.assertIn("kvBudgetError", failed)
                    self.assertNotIn("memoryPlan", failed)
                    self.assertNotIn("kvBudget", failed)
