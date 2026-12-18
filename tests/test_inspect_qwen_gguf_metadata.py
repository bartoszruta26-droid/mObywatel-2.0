# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import io
import json
import struct
import subprocess
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def string(value):
    raw = value.encode("utf-8")
    return struct.pack("<Q", len(raw)) + raw


def entry(key, kind, value):
    return string(key) + struct.pack("<I", kind) + value


def fixture(*entries, count=None):
    return struct.pack("<4sIQQ", b"GGUF", 3, 1,
                       len(entries) if count is None else count) + b"".join(entries)


class GgufMetadataTests(unittest.TestCase):
    def test_direct_script_outside_repository(self):
        with tempfile.TemporaryDirectory() as directory:
            result = subprocess.run(
                [sys.executable, "-E", str(Path(metadata.__file__).resolve()), "--help"],
                cwd=directory, capture_output=True, text=True,
            )
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertIn("usage:", result.stdout)

    def test_memory_snapshot(self):
        with tempfile.TemporaryDirectory() as root:
            path = Path(root) / "meminfo"
            path.write_text("MemFree: 1 kB\nMemAvailable:  12 kB\n")
            self.assertEqual(metadata.available_memory_bytes(path), 12288)
            path.write_text("MemFree: 1 kB\n")
            with self.assertRaises(ValueError):
                metadata.available_memory_bytes(path)

    def test_cli_kv_budget(self):
        raw = fixture(entry("general.architecture", 8, string("qwen2")),
                      *(entry("qwen2." + key, 4, struct.pack("<I", value))
                        for key, value in (("context_length", 2048), ("block_count", 2),
                                           ("embedding_length", 64), ("attention.head_count", 4))))
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "model.gguf"
            path.write_bytes(raw)
            from unittest.mock import patch
            with patch.object(metadata, "available_memory_bytes", return_value=4096):
                for fixed, expected in ((2048, 2), (4096, 0)):
                    with redirect_stdout(io.StringIO()) as buffer:
                        self.assertEqual(0, metadata.main([str(path), "--auto-kv", "1024", str(fixed)]))
                    self.assertEqual(expected, json.loads(buffer.getvalue())["kvBudget"]["maxContextTokens"])
            for budget, expected in ((511, 0), (1024, 2), (2**24, 2048)):
                output = io.StringIO()
                with redirect_stdout(output):
                    self.assertEqual(0, metadata.main([str(path), "--kv-budget-bytes", str(budget)]))
                self.assertEqual(expected, json.loads(output.getvalue())["kvBudget"]["maxContextTokens"])
            for data, budget in ((raw, "-1"), (fixture(), "1024")):
                path.write_bytes(data)
                output = io.StringIO()
                with redirect_stdout(output):
                    self.assertEqual(1, metadata.main([str(path), "--kv-budget-bytes", budget]))
                self.assertIn("kvBudgetError", json.loads(output.getvalue()))

    def test_unreported_text_is_bounded_and_utf8_checked(self):
        class Limited(io.BytesIO):
            def read(self, size=-1):
                if not 0 <= size <= 8192:
                    raise AssertionError(size)
                return super().read(size)

        text = "a" * 8191 + "Ł" + "b" * 9000
        raw = fixture(entry("general.name", 8, string(text)),
                      entry("general.architecture", 8, string("qwen2")))
        report = metadata.inspect_metadata(Limited(raw))
        self.assertEqual(len(raw), report["bytesRead"])
        self.assertEqual({"general.architecture": "qwen2"}, report["observed"])
        invalid = b"a" * 8191 + b"\xc3"
        raw = fixture(entry("general.name", 8, struct.pack("<Q", len(invalid)) + invalid))
        self.assertEqual("INVALID_OR_TRUNCATED_METADATA", metadata.inspect_metadata(Limited(raw))["result"])

    def test_selected_dimensions_and_architecture_without_tensor_read(self):
        raw = fixture(entry("general.architecture", 8, string("qwen2")),
                      entry("qwen2.block_count", 4, struct.pack("<I", 24)),
                      entry("qwen2.context_length", 10, struct.pack("<Q", 32768)),
                      entry("general.name", 8, string("not included in report")))
        stream = io.BytesIO(raw + b"tensor bytes")
        report = metadata.inspect_metadata(stream)
        self.assertEqual("ALL_ENTRIES", report["stopReason"])
        self.assertEqual(4, report["entriesObserved"])
        self.assertEqual({"general.architecture": "qwen2", "qwen2.block_count": 24,
                          "qwen2.context_length": 32768}, report["observed"])
        self.assertEqual(len(raw), report["bytesRead"])
        self.assertEqual(len(raw), stream.tell())
        self.assertNotIn("not included", json.dumps(report))

    def test_stops_before_array_payload(self):
        prefix = fixture(entry("qwen2.block_count", 4, struct.pack("<I", 24)),
                         entry("tokenizer.ggml.tokens", 9, b""), count=3)
        stream = io.BytesIO(prefix + b"unread array")
        report = metadata.inspect_metadata(stream)
        self.assertEqual("ARRAY_NOT_READ", report["stopReason"])
        self.assertEqual(1, report["entriesObserved"])
        self.assertEqual(len(prefix), stream.tell())

    def test_invalid_and_truncated_entries(self):
        repeated = entry("qwen2.block_count", 4, struct.pack("<I", 1))
        for raw in (fixture(repeated, repeated), fixture(repeated[:-1]),
                    fixture(entry("qwen2.block_count", 8, string("wrong"))),
                    fixture(entry("general.flag", 7, b"\x02")),
                    fixture(entry("general.unknown", 99, b""))):
            with self.subTest(raw=raw):
                self.assertEqual({"result": "INVALID_OR_TRUNCATED_METADATA"},
                                 metadata.inspect_metadata(io.BytesIO(raw)))

    def test_huge_lengths_are_not_allocated(self):
        raw = fixture(entry("general.name", 8, struct.pack("<Q", 2**64 - 1)))
        stream = io.BytesIO(raw)
        report = metadata.inspect_metadata(stream)
        self.assertEqual("STRING_LIMIT", report["stopReason"])
        self.assertEqual(0, report["entriesObserved"])
        self.assertEqual(len(raw), stream.tell())

    def test_entry_and_byte_budgets(self):
        raw = fixture(entry("general.architecture", 8, string("qwen2")), count=2**64 - 1)
        with patch.object(metadata, "MAX_ENTRIES", 1):
            self.assertEqual("ENTRY_LIMIT", metadata.inspect_metadata(io.BytesIO(raw))["stopReason"])
        with patch.object(metadata, "MAX_BYTES", 24 + 8):
            stream = io.BytesIO(raw)
            self.assertEqual("BYTE_LIMIT", metadata.inspect_metadata(stream)["stopReason"])
            self.assertLessEqual(stream.tell(), 32)

    def test_cli_receipt_and_missing_file(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "fixture.gguf"
            raw = fixture(entry("general.architecture", 8, string("arbitrary architecture")))
            path.write_bytes(raw)
            output = io.StringIO()
            with redirect_stdout(output):
                self.assertEqual(0, metadata.main([str(path)]))
            report = json.loads(output.getvalue())
            self.assertEqual("SCALAR_METADATA_PREFIX_ONLY", report["scope"])
            self.assertEqual({"general.architecture": "OTHER"}, report["observed"])
            self.assertNotIn(str(path), output.getvalue())
            self.assertNotIn("arbitrary architecture", output.getvalue())
            self.assertEqual(raw, path.read_bytes())
            self.assertEqual({"result": "IO_ERROR"}, metadata.inspect_file(path.with_suffix(".missing")))


if __name__ == "__main__":
    unittest.main()
