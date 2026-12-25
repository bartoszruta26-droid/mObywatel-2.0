# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise bounded, synthetic JSON failures without invoking Qwen."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "scripts/score_qwen_polish_evaluation.py"


class DeepJsonEvaluationTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.corpus = self.root / "synthetic-corpus.json"
        self.responses = self.root / "synthetic-responses.json"
        cases = [{"id": key, "prompt": "Fikcyjna próba", "expected": key}
                 for key in scorer.EXPECTED_IDS]
        self.corpus.write_text(json.dumps({
            "schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION", "cases": cases,
        }), encoding="utf-8")
        self.responses.write_text(json.dumps([
            {"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
            for row in cases
        ]), encoding="utf-8")

    def invoke(self):
        return subprocess.run(
            [sys.executable, "-c",
             "import runpy, sys; sys.setrecursionlimit(400); runpy.run_path(sys.argv.pop(1), run_name='__main__')",
             str(SCRIPT), str(self.corpus), str(self.responses)],
            capture_output=True, text=True, timeout=10,
        )

    def assert_rejects_deep_json_then_recovers(self, path):
        original = path.read_bytes()
        nested = b"[" * 12000 + b'"SYNTHETIC_SENTINEL"' + b"]" * 12000
        self.assertLess(len(nested), scorer.MAX_BYTES)
        path.write_bytes(nested)
        invalid = self.invoke()
        self.assertEqual(invalid.returncode, 2, invalid.stderr)
        self.assertEqual(invalid.stderr, "")
        self.assertEqual(json.loads(invalid.stdout), {
            "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY", "result": "INVALID_INPUT",
        })
        path.write_bytes(original)
        restored = self.invoke()
        self.assertEqual(restored.returncode, 0, restored.stderr)
        self.assertEqual(json.loads(restored.stdout)["counts"]["MATCH"], 10)

    def test_deep_corpus_does_not_abort_without_a_receipt(self):
        self.assert_rejects_deep_json_then_recovers(self.corpus)

    def test_deep_responses_do_not_abort_without_a_receipt(self):
        self.assert_rejects_deep_json_then_recovers(self.responses)
