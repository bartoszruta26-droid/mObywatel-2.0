# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import unittest
import unicodedata

from scripts import score_qwen_polish_evaluation as scorer


class ExactUnicodeScoring(unittest.TestCase):
    def test_exact_score_does_not_normalize_unicode_or_interior_spacing(self):
        expected = "café żółty"
        fixtures = {
            "schemaVersion": 1,
            "scope": "SYNTHETIC_OFFLINE_EVALUATION",
            "cases": [{"id": key, "prompt": "Fikcyjna próbka", "expected": expected}
                      for key in scorer.EXPECTED_IDS],
        }

        for observed, outcome in (
            ("\t" + expected + "\r\n", "MATCH"),
            (unicodedata.normalize("NFD", expected), "MISMATCH"),
            (expected.replace(" ", "\u00a0"), "MISMATCH"),
            (expected.replace(" ", "  "), "MISMATCH"),
        ):
            with self.subTest(observed=observed):
                report = scorer.score(fixtures, [{
                    "id": "PL-01", "status": "COMPLETE", "text": observed,
                }])
                self.assertEqual(report["cases"][0], {"id": "PL-01", "outcome": outcome})
                self.assertEqual(report["counts"][outcome], 1)
                self.assertEqual(report["counts"]["MISSING"], 9)
