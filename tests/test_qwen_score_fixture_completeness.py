# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Require a complete, unambiguous synthetic corpus before scoring."""
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class FixtureCompletenessTests(unittest.TestCase):
    def setUp(self):
        self.cases = [{"id": f"PL-{n:02d}", "prompt": f"Próba {n}",
                       "expected": f"Wzorzec {n}"} for n in range(1, 11)]
        self.corpus = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION",
                       "cases": self.cases}
        self.replies = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                        for row in self.cases]

    def run_cli(self, cases, replies):
        with tempfile.TemporaryDirectory() as work:
            fixtures = Path(work) / "fixtures.json"
            results = Path(work) / "results.json"
            fixtures.write_text(json.dumps({**self.corpus, "cases": cases}), encoding="utf-8")
            results.write_text(json.dumps(replies), encoding="utf-8")
            output = io.StringIO()
            with redirect_stdout(output):
                code = scorer.main([str(fixtures), str(results)])
        return code, json.loads(output.getvalue())

    def assert_invalid(self, cases):
        self.assertEqual(self.run_cli(cases, []), (2, {
            "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY", "result": "INVALID_INPUT",
        }))

    def test_ten_rows_do_not_hide_a_missing_identifier(self):
        code, report = self.run_cli(self.cases[::-1], self.replies)
        self.assertEqual(code, 0)
        self.assertEqual(report["counts"]["MATCH"], 10)
        for replacement in ("PL-09", "PL-11"):
            with self.subTest(replacement=replacement):
                self.assert_invalid(self.cases[:-1] + [{**self.cases[-1], "id": replacement}])

    def test_blank_prompt_or_expected_text_invalidates_entire_corpus(self):
        for field in ("prompt", "expected"):
            for blank in ("", " \t\r\n\u00a0"):
                with self.subTest(field=field, blank=blank):
                    self.assert_invalid([{**self.cases[0], field: blank}] + self.cases[1:])


if __name__ == "__main__":
    unittest.main()
