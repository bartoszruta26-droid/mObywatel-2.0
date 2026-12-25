# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify the exact-text rule on invented replies without invoking a model."""

import importlib.util
import unicodedata
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "scripts/score_qwen_polish_evaluation.py"
SPEC = importlib.util.spec_from_file_location("score_fixture", SCRIPT)
SCORER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(SCORER)


class LiteralTextTests(unittest.TestCase):
    def assert_outcome(self, expected, reply, outcome):
        fixture = {
            "schemaVersion": 1,
            "scope": "SYNTHETIC_OFFLINE_EVALUATION",
            "cases": [
                {"id": f"PL-{n:02d}", "prompt": f"Próba {n}", "expected": expected}
                for n in range(1, 11)
            ],
        }
        report = SCORER.score(fixture, [{"id": "PL-03", "status": "COMPLETE", "text": reply}])
        self.assertEqual(report["cases"][2], {"id": "PL-03", "outcome": outcome})
        self.assertEqual(report["counts"][outcome], 1)
        self.assertEqual(report["counts"]["MISSING"], 9)

    def test_outer_whitespace_is_ignored_but_inner_whitespace_is_literal(self):
        for reply, outcome in (
            ("\t  próba wewnętrzna\u00a0\n", "MATCH"),
            ("próba  wewnętrzna", "MISMATCH"),
            ("próba\u00a0wewnętrzna", "MISMATCH"),
            ("próba\nwewnętrzna", "MISMATCH"),
        ):
            with self.subTest(reply=reply):
                self.assert_outcome("próba wewnętrzna", reply, outcome)

    def test_literal_polish_letters_are_not_normalized_or_case_folded(self):
        expected = "Żółta próba"
        for reply in (unicodedata.normalize("NFD", expected), expected.lower(), "Zolta proba"):
            with self.subTest(reply=reply):
                self.assert_outcome(expected, reply, "MISMATCH")
        self.assert_outcome(expected, expected, "MATCH")


if __name__ == "__main__":
    unittest.main()
