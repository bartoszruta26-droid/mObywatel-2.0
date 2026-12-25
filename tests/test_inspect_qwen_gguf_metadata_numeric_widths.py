# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Offline scalar qwen2 metadata keeps the unsigned width of each field."""
import io
import json
from pathlib import Path
import struct
import tempfile
import unittest
from contextlib import redirect_stdout

from scripts import inspect_qwen_gguf_metadata as metadata


class MetadataNumericWidthsTests(unittest.TestCase):
    def test_numeric_fields_keep_integer_precision_across_the_cli(self):
        def entry(name, kind, fmt, value):
            key = name.encode("ascii")
            return struct.pack("<Q", len(key)) + key + struct.pack("<I" + fmt, kind, value)

        values = {
            "qwen2.context_length": (1 << 53) + 1,
            "qwen2.embedding_length": (1 << 32) - 1,
            "qwen2.block_count": 24,
        }
        prefix = struct.pack("<4sIQQ", b"GGUF", 3, 0, len(values))
        prefix += entry("qwen2.context_length", 10, "Q", values["qwen2.context_length"])
        prefix += entry("qwen2.embedding_length", 4, "I", values["qwen2.embedding_length"])
        prefix += entry("qwen2.block_count", 4, "I", values["qwen2.block_count"])
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "synthetic-prefix.gguf"
            path.write_bytes(prefix)
            output = io.StringIO()
            with redirect_stdout(output):
                self.assertEqual(metadata.main([str(path)]), 0)
            report = json.loads(output.getvalue())
        self.assertEqual(report["result"], "PREFIX_OBSERVED")
        self.assertEqual(report["stopReason"], "ALL_ENTRIES")
        self.assertEqual(report["entriesObserved"], 3)
        self.assertEqual(report["bytesRead"], len(prefix))
        self.assertEqual(report["observed"], values)
        self.assertTrue(all(type(value) is int for value in report["observed"].values()))
        self.assertNotIn("kvBudget", report)


if __name__ == "__main__":
    unittest.main()
