# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Incomplete synthetic responses must still satisfy the input contract."""

import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class IncompleteTextValidationTest(unittest.TestCase):
    def run_cli(self, status, value):
        cases = [
            {"id": f"PL-{n:02d}", "prompt": f"Fikcyjne pytanie {n}", "expected": f"Wzorzec {n}"}
            for n in range(1, 11)
        ]
        fixtures = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION", "cases": cases}
        replies = [
            {"id": "PL-01", "status": "COMPLETE", "text": "Wzorzec 1"},
            {"id": "PL-02", "status": status, "text": value},
        ]
        with tempfile.TemporaryDirectory() as work:
            corpus, results = Path(work) / "corpus.json", Path(work) / "results.json"
            corpus.write_text(json.dumps(fixtures), encoding="utf-8")
            results.write_text(json.dumps(replies), encoding="utf-8")
            output = io.StringIO()
            with redirect_stdout(output):
                code = scorer.main([str(corpus), str(results)])
            return code, output.getvalue()

    def test_valid_partial_text_is_not_scored_or_echoed(self):
        for status in ("LIMIT", "ERROR", "CANCELLED"):
            with self.subTest(status=status):
                code, output = self.run_cli(status, "Fikcyjna niedokończona odpowiedź")
                report = json.loads(output)
                self.assertEqual(code, 1)
                self.assertEqual(report["cases"][1], {"id": "PL-02", "outcome": status})
                self.assertEqual(report["counts"]["MATCH"], 1)
                self.assertNotIn("Fikcyjna", output)

    def test_invalid_partial_text_invalidates_the_entire_receipt(self):
        invalid = {"wrong type": None, "control": "fiction\u0000", "length": "ą" * 4097}
        for status in ("LIMIT", "ERROR", "CANCELLED"):
            for name, value in invalid.items():
                with self.subTest(status=status, problem=name):
                    code, output = self.run_cli(status, value)
                    self.assertEqual(code, 2)
                    self.assertEqual(json.loads(output), {
                        "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                        "result": "INVALID_INPUT",
                    })
