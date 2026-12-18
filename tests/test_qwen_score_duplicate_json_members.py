# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""An ambiguous offline input must not produce an apparently valid score."""
import io
import json
from contextlib import redirect_stdout
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from scripts import score_qwen_polish_evaluation as scorer


FIXTURES = Path(__file__).resolve().parents[1] / "docs/architecture/qwen-polish-evaluation-fixtures.json"


class DuplicateJsonMemberTests(unittest.TestCase):
    def test_duplicates_in_otherwise_valid_inputs_are_rejected(self):
        corpus = json.loads(FIXTURES.read_text(encoding="utf-8"))
        results = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                   for row in corpus["cases"]]
        clean_corpus = json.dumps(corpus)
        clean_results = json.dumps(results)
        duplicates = (
            (clean_corpus.replace('"schemaVersion": 1', '"schemaVersion": 0, "schemaVersion": 1', 1),
             clean_results),
            (clean_corpus,
             clean_results.replace('"status": "COMPLETE"', '"status": "LIMIT", "status": "COMPLETE"', 1)),
            (clean_corpus,
             clean_results.replace('"status": "COMPLETE"', r'"\u0073tatus": "LIMIT", "status": "COMPLETE"', 1)),
        )
        with TemporaryDirectory() as working:
            fixtures = Path(working) / "fixture.json"
            replies = Path(working) / "replies.json"
            for fixture_data, reply_data in duplicates:
                # A reader that silently keeps the last value would treat these as fully valid.
                self.assertEqual(json.loads(fixture_data), corpus)
                self.assertEqual(json.loads(reply_data), results)
                fixtures.write_text(fixture_data, encoding="utf-8")
                replies.write_text(reply_data, encoding="utf-8")
                output = io.StringIO()
                with self.subTest(fixture_changed=fixture_data != clean_corpus,
                                  has_escaped_key=r"\u0073" in reply_data), redirect_stdout(output):
                    self.assertTrue(fixture_data != clean_corpus or reply_data != clean_results)
                    self.assertEqual(scorer.main([str(fixtures), str(replies)]), 2)
                    self.assertEqual(json.loads(output.getvalue()), {
                        "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                        "result": "INVALID_INPUT",
                    })


if __name__ == "__main__":
    unittest.main()
