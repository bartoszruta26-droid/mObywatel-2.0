# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class ResultIdBindingTests(unittest.TestCase):
    def setUp(self):
        self.cases = [
            {"id": "PL-%02d" % i, "prompt": "Fikcyjne pytanie %d" % i,
             "expected": "Fikcyjna odpowiedź %d" % i}
            for i in range(1, 11)
        ]
        self.fixtures = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION",
                         "cases": self.cases}
        self.results = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                        for row in self.cases]

    def test_reordered_rows_do_not_change_binding(self):
        baseline = scorer.score(self.fixtures, self.results)
        self.assertEqual(10, baseline["counts"]["MATCH"])
        self.assertEqual(baseline, scorer.score(self.fixtures, self.results[::-1]))

    def test_swapping_correct_texts_between_ids_fails_cli_evaluation(self):
        first, second = self.results[:2]
        first["text"], second["text"] = second["text"], first["text"]
        with tempfile.TemporaryDirectory() as root:
            fixture_path = Path(root) / "fixture.json"
            result_path = Path(root) / "results.json"
            fixture_path.write_text(json.dumps(self.fixtures), encoding="utf-8")
            result_path.write_text(json.dumps(self.results[::-1]), encoding="utf-8")
            output = io.StringIO()
            with redirect_stdout(output):
                code = scorer.main([str(fixture_path), str(result_path)])
        report = json.loads(output.getvalue())
        self.assertEqual(1, code)
        self.assertEqual(8, report["counts"]["MATCH"])
        self.assertEqual(2, report["counts"]["MISMATCH"])
        self.assertEqual(
            [{"id": "PL-01", "outcome": "MISMATCH"}, {"id": "PL-02", "outcome": "MISMATCH"}],
            report["cases"][:2],
        )


if __name__ == "__main__":
    unittest.main()
