# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exact matching of synthetic answers trims only outer whitespace."""
import unittest
from unicodedata import normalize

from scripts import score_qwen_polish_evaluation as scorer


class ExactInteriorTextTest(unittest.TestCase):
    def test_internal_changes_do_not_count_as_exact_answers(self):
        expected = "Dźwięk  próbny\ndruga linia."
        fixtures = {
            "schemaVersion": 1,
            "scope": "SYNTHETIC_OFFLINE_EVALUATION",
            "cases": [
                {"id": key, "prompt": "Podaj tekst próbny.", "expected": expected}
                for key in scorer.EXPECTED_IDS
            ],
        }
        cases = {
            "outer whitespace": ("\t " + expected + "\n", "MATCH"),
            "inner space": (expected.replace("  ", " "), "MISMATCH"),
            "different line ending": (expected.replace("\n", "\r\n"), "MISMATCH"),
            "different normalization": (normalize("NFD", expected), "MISMATCH"),
        }
        for kind, (text, outcome) in cases.items():
            with self.subTest(kind=kind):
                result = scorer.score(fixtures, [
                    {"id": "PL-01", "status": "COMPLETE", "text": text},
                ])
                self.assertEqual(result["cases"][0], {"id": "PL-01", "outcome": outcome})
                self.assertEqual(result["counts"][outcome], 1)
                self.assertEqual(result["counts"]["MISSING"], 9)


if __name__ == "__main__":
    unittest.main()
