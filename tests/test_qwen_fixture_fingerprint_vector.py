# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import unittest

from scripts import score_qwen_polish_evaluation as scorer


class FixtureFingerprintVector(unittest.TestCase):
    def test_v1_digest_matches_the_independent_ascii_json_vector(self):
        # A fixed vector, hashed independently of the scorer:
        # sort rows by ID and object keys alphabetically, escape non-ASCII
        # characters, and write compact JSON without a BOM or final newline.
        cases = [
            {"prompt": "Próba żółta" if n == 3 else "Próba",
             "id": f"PL-{n:02d}",
             "expected": "Gęś" if n == 3 else f"Wynik {n}"}
            for n in range(10, 0, -1)
        ]
        fixtures = {"scope": "SYNTHETIC_OFFLINE_EVALUATION",
                    "schemaVersion": 1, "cases": cases}
        report = scorer.score(fixtures, [])
        self.assertEqual("SORTED_CASES_ASCII_JSON_V1", report["fixtureFingerprintFormat"])
        self.assertEqual(
            "c2e0afd7933de29fe8e2c910a3fc552f48211844c805894a324641be872c5a9f",
            report["fixtureSha256"],
        )
