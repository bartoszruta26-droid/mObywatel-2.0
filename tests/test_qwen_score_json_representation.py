# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Character identity vs. JSON representation in the offline synthetic scorer."""

import json
import tempfile
import unicodedata
import unittest
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class SyntheticJsonRepresentationTest(unittest.TestCase):
    def setUp(self):
        self.fixtures = {
            "schemaVersion": 1,
            "scope": "SYNTHETIC_OFFLINE_EVALUATION",
            "cases": [
                {"id": key, "prompt": f"Fikcyjna próba {key}", "expected": "żółć 🟢"}
                for key in scorer.EXPECTED_IDS
            ],
        }
        self.results = [
            {"id": key, "status": "COMPLETE", "text": "żółć 🟢"}
            for key in scorer.EXPECTED_IDS
        ]

    def test_literal_utf8_and_json_escape_sequences_identify_the_same_fixture(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            literal = root / "literal.json"
            escaped = root / "escaped.json"
            literal.write_text(json.dumps(self.fixtures, ensure_ascii=False, indent=2),
                               encoding="utf-8")
            escaped.write_text(json.dumps(self.fixtures, ensure_ascii=True), encoding="ascii")
            self.assertNotEqual(literal.read_bytes(), escaped.read_bytes())
            self.assertIn(b"\\ud83d\\udfe2", escaped.read_bytes())
            first = scorer.score(scorer.read_json(literal), self.results)
            second = scorer.score(scorer.read_json(escaped), self.results)
            self.assertEqual(10, first["counts"]["MATCH"])
            self.assertEqual(first, second)

    def test_a_different_unicode_sequence_changes_fixture_identity(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "decomposed.json"
            original = scorer.score(self.fixtures, self.results)
            self.fixtures["cases"][0]["expected"] = unicodedata.normalize(
                "NFD", self.fixtures["cases"][0]["expected"]
            )
            path.write_text(json.dumps(self.fixtures, ensure_ascii=False), encoding="utf-8")
            changed = scorer.score(scorer.read_json(path), self.results)
            self.assertNotEqual(original["fixtureSha256"], changed["fixtureSha256"])
            self.assertEqual(1, changed["counts"]["MISMATCH"])
            self.assertEqual(9, changed["counts"]["MATCH"])
