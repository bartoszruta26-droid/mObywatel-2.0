# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic metadata must identify Qwen2 before giving a Qwen2 KV estimate."""
import json
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "scripts/inspect_qwen_gguf_metadata.py"


def string(value):
    data = value.encode("utf-8")
    return struct.pack("<Q", len(data)) + data


def fixture(architecture):
    dimensions = {
        "qwen2.context_length": 2048,
        "qwen2.embedding_length": 256,
        "qwen2.block_count": 4,
        "qwen2.attention.head_count": 8,
        "qwen2.attention.head_count_kv": 2,
    }
    prefix = struct.pack("<4sIQQ", b"GGUF", 3, 1, 1 + len(dimensions))
    model = string("general.architecture") + struct.pack("<I", 8) + string(architecture)
    numbers = b"".join(string(key) + struct.pack("<II", 4, value)
                       for key, value in dimensions.items())
    return prefix + model + numbers


class MetadataArchitectureReceiptTests(unittest.TestCase):
    def run_receipt(self, architecture, estimate=False):
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "fixture.gguf"
            path.write_bytes(fixture(architecture))
            args = [sys.executable, str(SCRIPT), str(path)]
            if estimate:
                args.extend(["--kv-budget-bytes", "1048576"])
            run = subprocess.run(args, cwd=work, capture_output=True, text=True,
                                 timeout=5, check=False)
            self.assertEqual(run.stderr, "")
            return run.returncode, json.loads(run.stdout), run.stdout

    def test_unrecognized_architecture_never_borrows_a_qwen2_estimate(self):
        for architecture in ("QWEN2", "qwen2-synthetic-other"):
            with self.subTest(architecture=architecture):
                code, report, raw = self.run_receipt(architecture)
                self.assertEqual(code, 0)
                self.assertEqual(report["result"], "PREFIX_OBSERVED")
                self.assertEqual(report["observed"]["general.architecture"], "OTHER")
                self.assertNotIn(architecture, raw)
                code, report, _ = self.run_receipt(architecture, estimate=True)
                self.assertEqual(code, 1)
                self.assertEqual(report["kvBudgetError"], "Expected observed Qwen2 architecture")
                self.assertNotIn("kvBudget", report)

    def test_exact_architecture_and_same_synthetic_dimensions_allow_estimate(self):
        code, report, _ = self.run_receipt("qwen2", estimate=True)
        self.assertEqual(code, 0)
        self.assertEqual(report["observed"]["general.architecture"], "qwen2")
        self.assertEqual(report["kvBudget"]["scope"], "DENSE_KV_ONLY")


if __name__ == "__main__":
    unittest.main()
