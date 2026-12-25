# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import tempfile
import unittest

from scripts import score_qwen_polish_evaluation as scorer


class ScoreSingleDocumentTests(unittest.TestCase):
    def setUp(self):
        cases = [{"id": f"PL-{i:02}", "prompt": f"Fikcyjne pytanie {i}",
                  "expected": f"Fikcyjna odpowiedź {i}"} for i in range(1, 11)]
        self.fixtures = json.dumps({
            "schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION", "cases": cases
        }, ensure_ascii=False)
        self.results = json.dumps([
            {"id": case["id"], "status": "COMPLETE", "text": case["expected"]}
            for case in cases
        ], ensure_ascii=False)

    def invoke(self, fixtures, results):
        output = io.StringIO()
        with redirect_stdout(output):
            status = scorer.main([str(fixtures), str(results)])
        return status, json.loads(output.getvalue())

    def test_one_file_cannot_silently_hide_a_second_or_interrupted_document(self):
        with tempfile.TemporaryDirectory() as work:
            fixtures = Path(work) / "fixtures.json"
            results = Path(work) / "results.json"
            pairs = [(fixtures, self.fixtures, self.fixtures), (results, self.results, "[]")]
            for damaged, good, second in pairs:
                for extra in (second, '{"synthetic":'):
                    with self.subTest(file=damaged.name, complete=(extra == second)):
                        fixtures.write_text(self.fixtures, encoding="utf-8")
                        results.write_text(self.results, encoding="utf-8")
                        damaged.write_text(good + "\n" + extra, encoding="utf-8")
                        self.assertEqual(self.invoke(fixtures, results), (2, {
                            "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                            "result": "INVALID_INPUT",
                        }))

    def test_plain_json_whitespace_after_the_only_document_is_allowed(self):
        with tempfile.TemporaryDirectory() as work:
            fixtures = Path(work) / "fixtures.json"
            results = Path(work) / "results.json"
            suffix = " \t\r\n"
            fixtures.write_text(self.fixtures + suffix, encoding="utf-8", newline="")
            results.write_text(self.results + suffix, encoding="utf-8", newline="")
            status, report = self.invoke(fixtures, results)
            self.assertEqual(status, 0)
            self.assertEqual(report["counts"]["MATCH"], 10)
            self.assertEqual(len(report["cases"]), 10)
