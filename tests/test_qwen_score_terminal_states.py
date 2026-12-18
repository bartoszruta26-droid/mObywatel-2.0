# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise per-case terminal states without running a model."""
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class ResultTerminalStatesTests(unittest.TestCase):
    def test_exact_text_does_not_override_each_terminal_state(self):
        cases = [
            {"id": f"PL-{index:02d}", "prompt": f"Fikcyjna próba {index}",
             "expected": f"Wzorzec {index}"}
            for index in range(1, 11)
        ]
        corpus = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION", "cases": cases}
        states = ("LIMIT", "CANCELLED", "ERROR", "COMPLETE", "COMPLETE", "COMPLETE",
                  "COMPLETE", "COMPLETE", "COMPLETE", "COMPLETE")
        replies = [{"id": case["id"], "status": state, "text": case["expected"]}
                   for case, state in zip(cases, states)]
        with tempfile.TemporaryDirectory() as work:
            input_path = Path(work) / "fixtures.json"
            output_path = Path(work) / "replies.json"
            input_path.write_text(json.dumps(corpus), encoding="utf-8")
            output_path.write_text(json.dumps(replies[::-1]), encoding="utf-8")
            stdout = io.StringIO()
            with redirect_stdout(stdout):
                code = scorer.main([str(input_path), str(output_path)])

        report = json.loads(stdout.getvalue())
        self.assertEqual(code, 1)
        self.assertEqual(report["cases"][:4], [
            {"id": "PL-01", "outcome": "LIMIT"},
            {"id": "PL-02", "outcome": "CANCELLED"},
            {"id": "PL-03", "outcome": "ERROR"},
            {"id": "PL-04", "outcome": "MATCH"},
        ])
        self.assertEqual(report["counts"], {
            "LIMIT": 1, "CANCELLED": 1, "ERROR": 1, "MATCH": 7,
            "MISSING": 0, "MISMATCH": 0,
        })
