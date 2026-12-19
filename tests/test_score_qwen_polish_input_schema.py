# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Validate the offline evaluation CLI with fictional JSON only."""
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class OfflineScoreSchemaTest(unittest.TestCase):
    def check_cli(self, fixtures, results):
        with tempfile.TemporaryDirectory() as directory:
            base = Path(directory)
            corpus, replies = base / "corpus.json", base / "replies.json"
            corpus.write_text(json.dumps(fixtures), encoding="utf-8")
            replies.write_text(json.dumps(results), encoding="utf-8")
            output = io.StringIO()
            with redirect_stdout(output):
                status = scorer.main([str(corpus), str(replies)])
            return status, json.loads(output.getvalue())

    def corpus(self, version=1):
        return {
            "schemaVersion": version,
            "scope": "SYNTHETIC_OFFLINE_EVALUATION",
            "cases": [
                {"id": f"PL-{i:02d}", "prompt": f"Pytanie {i}", "expected": f"Odpowiedź {i}"}
                for i in range(1, 11)
            ],
        }

    def test_only_integer_schema_version_one_can_start_scoring(self):
        status, receipt = self.check_cli(self.corpus(), [])
        self.assertEqual(1, status)  # valid input, but no answers supplied
        self.assertEqual(10, receipt["counts"]["MISSING"])
        for value in (True, False, 1.0, "1", None, 2):
            with self.subTest(value=value, kind=type(value)):
                status, receipt = self.check_cli(self.corpus(value), [])
                self.assertEqual(2, status)
                self.assertEqual({"scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                                  "result": "INVALID_INPUT"}, receipt)

    def test_unrecognized_result_status_does_not_become_missing_or_echo_text(self):
        for value in ("complete", "MISSING", "", None, True):
            with self.subTest(value=value):
                status, receipt = self.check_cli(self.corpus(), [
                    {"id": "PL-01", "status": value, "text": "Fikcyjna treść wejściowa"},
                ])
                self.assertEqual(2, status)
                self.assertEqual({"scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                                  "result": "INVALID_INPUT"}, receipt)


if __name__ == "__main__":
    unittest.main()
