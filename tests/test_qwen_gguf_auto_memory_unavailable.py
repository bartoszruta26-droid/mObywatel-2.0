# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""An unavailable memory reading is distinct from a successful zero-token estimate."""

from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def encoded_string(text):
    raw = text.encode("utf-8")
    return struct.pack("<Q", len(raw)) + raw


def synthetic_prefix():
    entries = [("general.architecture", 8, encoded_string("qwen2"))]
    for key, value in (("context_length", 2048), ("block_count", 2),
                       ("embedding_length", 64), ("attention.head_count", 4)):
        entries.append(("qwen2." + key, 4, struct.pack("<I", value)))
    return (struct.pack("<4sIQQ", b"GGUF", 3, 1, len(entries)) +
            b"".join(encoded_string(key) + struct.pack("<I", kind) + value
                     for key, kind, value in entries))


class OfflineMemoryInputTests(unittest.TestCase):
    def run_cli(self, path, *args):
        with redirect_stdout(io.StringIO()) as buffer:
            result = metadata.main([str(path), *args])
        return result, json.loads(buffer.getvalue())

    def test_missing_memory_read_does_not_invent_zero_budget(self):
        with TemporaryDirectory() as work:
            path = Path(work) / "fixture.gguf"
            path.write_bytes(synthetic_prefix())
            for error in (OSError("synthetic read failure"), ValueError("missing field")):
                with self.subTest(error=type(error).__name__), patch.object(
                    metadata, "available_memory_bytes", side_effect=error
                ) as memory:
                    status, report = self.run_cli(path, "--auto-kv", "1024", "2048")
                    self.assertEqual(status, 1)
                    self.assertEqual(report["result"], "PREFIX_OBSERVED")
                    self.assertEqual(report["observed"]["general.architecture"], "qwen2")
                    self.assertIn("kvBudgetError", report)
                    self.assertNotIn("kvBudget", report)
                    self.assertNotIn("memoryPlan", report)
                    memory.assert_called_once_with()

                    status, fallback = self.run_cli(path, "--kv-budget-bytes", "0")
                    self.assertEqual(status, 0)
                    self.assertNotIn("kvBudgetError", fallback)
                    self.assertNotIn("memoryPlan", fallback)
                    self.assertEqual(fallback["kvBudget"]["maxContextTokens"], 0)
                    memory.assert_called_once_with()
