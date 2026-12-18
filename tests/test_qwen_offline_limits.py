# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import hashlib
import io
import json
import struct
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata
from scripts import score_qwen_polish_evaluation as scorer
from scripts import verify_qwen_coder_artifact as verifier
from scripts.inspect_qwen_gguf_header import inspect_header
if __package__:
    from .test_inspect_qwen_gguf_metadata import entry, fixture, string
else:
    from test_inspect_qwen_gguf_metadata import entry, fixture, string


class Fragmented(io.BytesIO):
    def read(self, size):
        return super().read(min(size, 3))


class OfflineLimits(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.plan = Path(temp.name) / "sample"

    def cli(self, *args):
        self.plan.write_bytes(fixture(
            entry("general.architecture", 8, string("qwen2")),
            *(entry("qwen2." + key, 4, struct.pack("<I", value))
              for key, value in (("context_length", 2048), ("block_count", 2),
                                 ("embedding_length", 64), ("attention.head_count", 4)))))
        out = io.StringIO()
        with redirect_stdout(out):
            code = metadata.main([str(self.plan), *args])
        return code, json.loads(out.getvalue())

    def test_fragmented_header(self):
        stream = Fragmented(fixture() + b"tail")
        self.assertEqual("HEADER_OBSERVED", inspect_header(stream)["result"])
        self.assertEqual(24, stream.tell())

    def test_fragmented_metadata(self):
        raw = fixture(entry("general.architecture", 8, string("qwen2")))
        report = metadata.inspect_metadata(Fragmented(raw))
        self.assertEqual("qwen2", report["observed"]["general.architecture"])
        self.assertEqual(len(raw), report["bytesRead"])

    def test_wrong_scalar_types(self):
        for key in ("general.architecture", "qwen2.block_count"):
            raw = fixture(entry(key, 9, b""))
            self.assertEqual("INVALID_OR_TRUNCATED_METADATA", metadata.inspect_metadata(io.BytesIO(raw))["result"])

    def test_bounded_architecture(self):
        raw = fixture(entry("general.architecture", 8, string("x" * 64000)))
        stream = io.BytesIO(raw)
        with patch.object(stream, "read", wraps=stream.read) as read:
            result = metadata.inspect_metadata(stream)
        self.assertEqual("OTHER", result["observed"]["general.architecture"])
        self.assertLessEqual(max(c.args[0] for c in read.call_args_list), 8192)

    def test_duplicate_memory_fields(self):
        self.plan.write_text("MemAvailable: 1 kB\nMemAvailable: 2 kB\n")
        with self.assertRaises(ValueError):
            metadata.available_memory_bytes(self.plan)

    def test_memory_overflow(self):
        self.plan.write_text(f"MemAvailable: {2**53} kB\n")
        with self.assertRaises(ValueError):
            metadata.available_memory_bytes(self.plan)
        self.assertEqual(1, self.cli("--auto-kv", "0", str(2**63))[0])

    def test_kv_element_widths(self):
        code, data = self.cli("--kv-budget-bytes", "1152", "--kv-widths", "1", "2")
        self.assertEqual(0, code)
        self.assertEqual(3, data["kvBudget"]["maxContextTokens"])
        self.assertNotIn("elementBytes", data["kvBudget"])
        self.assertEqual(1, self.cli("--kv-budget-bytes", "12", "--kv-widths", "0", "2")[0])

    def test_kv_cost_report(self):
        for budget in (0, 511, 1025):
            _, data = self.cli("--kv-budget-bytes", str(budget))
            report = data["kvBudget"]
            self.assertEqual(512, report["bytesPerToken"])
            self.assertEqual(budget // 512 * 512, report["payloadBytes"])

    def test_kv_headroom(self):
        _, data = self.cli("--kv-budget-bytes", "1025")
        self.assertEqual(1, data["kvBudget"]["unusedBytes"])

    def test_memory_deficit(self):
        with patch.object(metadata, "available_memory_bytes", return_value=1024):
            _, data = self.cli("--auto-kv", "512", "768")
        self.assertEqual(256, data["memoryPlan"]["shortfallBytes"])
        self.assertEqual(0, data["kvBudget"]["maxContextTokens"])

    def test_file_swap_before_open(self):
        self.plan.write_bytes(b"abc")
        other = self.plan.with_name("other")
        other.write_bytes(b"abc")
        with patch.object(verifier, "EXPECTED_SIZE", 3), patch.object(Path, "stat", return_value=other.stat()):
            self.assertEqual("FILE_CHANGED", verifier.verify_file(self.plan))

    def test_file_swap_after_open(self):
        self.plan.write_bytes(b"abc")
        other = self.plan.with_name("other")
        other.write_bytes(b"abc")
        def swap(*args):
            other.replace(self.plan)
            return "MATCH"
        with patch.object(verifier, "EXPECTED_SIZE", 3), patch.object(verifier, "verify_stream", swap):
            self.assertEqual("FILE_CHANGED", verifier.verify_file(self.plan))

    def test_reuse_hash_buffer(self):
        raw = b"abc" * 10
        buffers = []
        class Probe(io.BytesIO):
            def readinto(self, view):
                buffers.append(view.obj)
                return super().readinto(view[:4])
        with patch.object(verifier, "CHUNK_SIZE", 8):
            self.assertEqual("MATCH", verifier.verify_stream(Probe(raw), len(raw), hashlib.sha256(raw).hexdigest()))
        self.assertGreater(len(buffers), 1)
        self.assertTrue(all(b is buffers[0] for b in buffers))

    def test_oversized_json(self):
        self.plan.write_bytes(b"x" * (scorer.MAX_BYTES + 1))
        with patch.object(scorer.json, "loads") as loads, self.assertRaises(ValueError):
            scorer.read_json(self.plan)
        loads.assert_not_called()

    def test_json_numeric_overflow(self):
        for number in ("1e999", "-1e999"):
            self.plan.write_text(number)
            with self.assertRaises(ValueError):
                scorer.read_json(self.plan)
        self.plan.write_text("0.5")
        self.assertEqual(0.5, scorer.read_json(self.plan))
