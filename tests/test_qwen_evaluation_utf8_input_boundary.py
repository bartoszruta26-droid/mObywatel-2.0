# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Verify the offline scorer's exact UTF-8 input boundary."""

from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import tempfile
import unittest

from scripts import score_qwen_polish_evaluation as scorer


class Utf8InputBoundaryTest(unittest.TestCase):
    def test_limit_is_inclusive_in_bytes_not_characters(self):
        fixtures = {
            "schemaVersion": 1,
            "scope": "SYNTHETIC_OFFLINE_EVALUATION",
            "cases": [{"id": key, "prompt": f"Fikcyjne pytanie {i}", "expected": "Próba 🧪"}
                      for i, key in enumerate(scorer.EXPECTED_IDS)],
        }
        def to_utf8(doc):
            return json.dumps(doc, ensure_ascii=False).encode("utf-8")

        response = to_utf8([{"id": "PL-01", "status": "COMPLETE", "text": "Próba 🧪"}])
        exact = response + b" " * (scorer.MAX_BYTES - len(response))
        beyond = exact + b" "
        self.assertEqual(len(exact), scorer.MAX_BYTES)
        self.assertLessEqual(len(beyond.decode("utf-8")), scorer.MAX_BYTES)

        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            corpus, results = folder / "corpus.json", folder / "results.json"
            corpus.write_bytes(to_utf8(fixtures))
            for data, return_code in ((exact, 1), (beyond, 2)):
                with self.subTest(length=len(data)):
                    results.write_bytes(data)
                    output = io.StringIO()
                    with redirect_stdout(output):
                        self.assertEqual(scorer.main([str(corpus), str(results)]), return_code)
                    report = json.loads(output.getvalue())
                    self.assertEqual(report["scope"], "SUPPLIED_SYNTHETIC_RESULTS_ONLY")
                    if return_code == 1:  # Valid but deliberately incomplete.
                        self.assertEqual(report["counts"]["MATCH"], 1)
                        self.assertEqual(report["counts"]["MISSING"], 9)
                    else:
                        self.assertEqual(set(report), {"scope", "result"})
                        self.assertEqual(report["result"], "INVALID_INPUT")
                    self.assertNotIn("Próba", output.getvalue())


if __name__ == "__main__":
    unittest.main()
