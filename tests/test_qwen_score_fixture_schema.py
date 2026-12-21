# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Validate the envelope of a wholly synthetic offline scoring fixture."""
from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import tempfile
import unittest

from scripts import score_qwen_polish_evaluation as scorer


class FixtureSchemaTests(unittest.TestCase):
    def setUp(self):
        cases = [{"id": f"PL-{i:02d}", "prompt": f"Fikcyjna próba {i}",
                  "expected": f"Wzorzec {i}"} for i in range(1, 11)]
        self.corpus = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION",
                       "cases": cases}
        self.responses = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                          for row in cases]

    def run_cli(self, corpus):
        with tempfile.TemporaryDirectory() as work:
            input_path = Path(work) / "corpus.json"
            results_path = Path(work) / "results.json"
            input_path.write_text(json.dumps(corpus), encoding="utf-8")
            results_path.write_text(json.dumps(self.responses), encoding="utf-8")
            output = io.StringIO()
            with redirect_stdout(output):
                status = scorer.main([str(input_path), str(results_path)])
        return status, json.loads(output.getvalue())

    def assert_rejected(self, corpus):
        self.assertEqual(self.run_cli(corpus), (2, {
            "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
            "result": "INVALID_INPUT",
        }))

    def test_only_integer_version_one_can_produce_a_score(self):
        for version in (True, 1.0, "1", 0, 2, None):
            with self.subTest(version=version, type=type(version).__name__):
                self.assert_rejected({**self.corpus, "schemaVersion": version})
        status, result = self.run_cli(self.corpus)
        self.assertEqual(status, 0)
        self.assertEqual(result["counts"]["MATCH"], 10)

    def test_declared_fixture_scope_is_required(self):
        for scope in ("SUPPLIED_SYNTHETIC_RESULTS_ONLY", "", None):
            with self.subTest(scope=scope):
                self.assert_rejected({**self.corpus, "scope": scope})
        self.assert_rejected({key: value for key, value in self.corpus.items() if key != "scope"})
