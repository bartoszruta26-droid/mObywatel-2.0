# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Distinguish a decoded NUL from six printable characters in offline results."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "scripts/score_qwen_polish_evaluation.py"


class OfflineNulTextTests(unittest.TestCase):
    def run_scoring(self, null_field=None):
        rows = [{"id": f"PL-{i:02}", "prompt": "Fikcyjne pytanie",
                 "expected": r"znak \u0000"} for i in range(1, 11)]
        fixtures = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION", "cases": rows}
        results = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                   for row in rows]
        if null_field == "response":
            results[-1]["text"] = "znak \x00"
        elif null_field in ("prompt", "expected"):
            rows[-1][null_field] = "znak \x00"
        with tempfile.TemporaryDirectory() as directory:
            inputs = [Path(directory) / filename for filename in ("fixtures.json", "results.json")]
            for path, obj in zip(inputs, (fixtures, results)):
                path.write_text(json.dumps(obj, ensure_ascii=False), encoding="utf-8")
            return subprocess.run(
                [sys.executable, str(SCRIPT), *(str(path) for path in inputs)],
                capture_output=True, text=True, timeout=5, check=False,
            )

    def test_literal_backslash_escape_is_printable_text(self):
        result = self.run_scoring()
        self.assertEqual((result.returncode, result.stderr), (0, ""))
        self.assertEqual(json.loads(result.stdout)["counts"]["MATCH"], 10)

    def test_decoded_nul_invalidates_the_entire_input(self):
        for field in ("prompt", "expected", "response"):
            with self.subTest(field=field):
                result = self.run_scoring(field)
                self.assertEqual((result.returncode, result.stderr), (2, ""))
                self.assertEqual(json.loads(result.stdout), {
                    "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                    "result": "INVALID_INPUT",
                })


if __name__ == "__main__":
    unittest.main()
