# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise explicit auto-KV inputs using only synthetic headers and memory files."""

from contextlib import redirect_stdout
from io import StringIO
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def prefix():
    def text(value):
        data = value.encode("ascii")
        return struct.pack("<Q", len(data)) + data
    fields = [text("general.architecture") + struct.pack("<I", 8) + text("qwen2")]
    for name, value in (("context_length", 2048), ("block_count", 2),
                        ("embedding_length", 64), ("attention.head_count", 4)):
        fields.append(text("qwen2." + name) + struct.pack("<II", 4, value))
    return struct.pack("<4sIQQ", b"GGUF", 3, 0, len(fields)) + b"".join(fields)


class AutoKvExplicitInputsTests(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.directory = Path(work.name)
        self.model = self.directory / "metadata.gguf"
        self.model.write_bytes(prefix())
        self.snapshot = self.directory / "meminfo.txt"
        self.snapshot.write_text("MemTotal: 100 kB\nMemFree: 1 kB\nMemAvailable: 4 kB\n", encoding="ascii")

    def report(self, reserve, working_set):
        native = metadata.available_memory_bytes
        out = StringIO()
        with patch.object(metadata, "available_memory_bytes",
                          side_effect=lambda: native(self.snapshot)) as sample, redirect_stdout(out):
            status = metadata.main([str(self.model), "--auto-kv", str(reserve), str(working_set)])
        return status, json.loads(out.getvalue()), sample.call_count

    def test_subtracts_both_deductions_before_rounding_to_whole_tokens(self):
        for working_set, budget, tokens in ((1536, 1536, 3), (1537, 1535, 2)):
            with self.subTest(working_set=working_set):
                code, report, reads = self.report(1024, working_set)
                self.assertEqual((code, reads), (0, 1))
                self.assertEqual(report["memoryPlan"], {"availableBytes": 4096,
                    "reserveBytes": 1024, "workingSetBytes": working_set, "shortfallBytes": 0})
                self.assertEqual(report["kvBudget"], {"scope": "DENSE_KV_ONLY",
                    "budgetBytes": budget, "maxContextTokens": tokens, "elementBytes": 2,
                    "bytesPerToken": 512, "payloadBytes": tokens * 512,
                    "unusedBytes": budget - tokens * 512,
                    "keyElementBytes": 2, "valueElementBytes": 2})

    def test_invalid_deductions_do_not_sample_memory(self):
        for reserve, working_set in ((-1, 100), (0, 0), (0, -1)):
            with self.subTest(reserve=reserve, working_set=working_set):
                code, report, reads = self.report(reserve, working_set)
                self.assertEqual((code, reads), (1, 0))
                self.assertEqual(report["result"], "PREFIX_OBSERVED")
                self.assertIn("kvBudgetError", report)
                self.assertNotIn("memoryPlan", report)
                self.assertNotIn("kvBudget", report)

    def test_unobserved_prefix_does_not_sample_memory(self):
        self.model.write_bytes(b"GG")
        code, report, reads = self.report(1, 1)
        self.assertEqual((code, reads), (1, 0))
        self.assertNotEqual(report["result"], "PREFIX_OBSERVED")
        self.assertNotIn("memoryPlan", report)
        self.assertNotIn("kvBudget", report)
