# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer

FIXTURE = Path(__file__).resolve().parents[1] / "docs/architecture/qwen-polish-evaluation-fixtures.json"


class PolishEvaluationTests(unittest.TestCase):
    def setUp(self):
        self.fixtures = scorer.read_json(FIXTURE)
        self.results = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                        for row in self.fixtures["cases"]]

    def test_exact_results_and_outer_whitespace(self):
        self.results[0]["text"] = "  56\n"
        report = scorer.score(self.fixtures, list(reversed(self.results)))
        self.assertEqual(10, report["counts"]["MATCH"])
        self.assertEqual("PL-01", report["cases"][0]["id"])

    def test_incomplete_and_error_results_are_distinct(self):
        self.results[1]["text"] = "Zazolc gesla jazn."
        self.results[2]["status"] = "LIMIT"
        self.results[3]["status"] = "ERROR"
        self.results[4]["status"] = "CANCELLED"
        self.results.pop()
        report = scorer.score(self.fixtures, self.results)
        self.assertEqual({"MATCH": 5, "MISMATCH": 1, "LIMIT": 1, "ERROR": 1,
                          "CANCELLED": 1, "MISSING": 1}, report["counts"])
        self.assertNotIn("Zazolc", json.dumps(report))

    def test_duplicate_unknown_and_malformed_results(self):
        for rows in ([self.results[0], self.results[0]],
                     [{"id": "UNKNOWN", "status": "COMPLETE", "text": "x"}],
                     [{"id": "PL-01", "status": "COMPLETE", "text": None}]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                scorer.score(self.fixtures, rows)

    def test_cli_outcomes_and_invalid_json(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "results.json"
            for data, code in ((json.dumps(self.results), 0), ("[]", 1),
                               ('[{"id":"PL-01","id":"PL-02"}]', 2)):
                path.write_text(data, encoding="utf-8")
                output = io.StringIO()
                with redirect_stdout(output):
                    self.assertEqual(code, scorer.main([str(FIXTURE), str(path)]))
                self.assertEqual("SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                                 json.loads(output.getvalue())["scope"])

    def test_invalid_input_files_and_bounded_reads(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / "results.json"
            for payload in (b"\xff", b" " * (scorer.MAX_BYTES + 1), b"[NaN]"):
                path.write_bytes(payload)
                output = io.StringIO()
                with redirect_stdout(output):
                    self.assertEqual(2, scorer.main([str(FIXTURE), str(path)]))
                self.assertEqual("INVALID_INPUT", json.loads(output.getvalue())["result"])
                self.assertNotIn(str(path), output.getvalue())
            for invalid in (root, root / "absent"):
                output = io.StringIO()
                with redirect_stdout(output):
                    self.assertEqual(2, scorer.main([str(FIXTURE), str(invalid)]))

    @unittest.skipUnless(hasattr(os, "mkfifo"), "Requires POSIX named pipes")
    def test_named_pipe_is_rejected_without_opening_it(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "pipe"
            os.mkfifo(path)
            with self.assertRaises(ValueError):
                scorer.read_json(path)


    def test_fixture_identity_is_order_independent_and_content_sensitive(self):
        original = scorer.score(self.fixtures, self.results)
        self.assertRegex(original["fixtureSha256"], r"^[0-9a-f]{64}$")
        self.assertEqual("SORTED_CASES_ASCII_JSON_V1", original["fixtureFingerprintFormat"])
        reordered = dict(reversed(list(self.fixtures.items())))
        reordered["cases"] = [dict(reversed(list(row.items())))
                              for row in reversed(self.fixtures["cases"])]
        self.assertEqual(original, scorer.score(reordered, self.results))
        for field in ("prompt", "expected"):
            changed = json.loads(json.dumps(self.fixtures))
            changed["cases"][1][field] += " ż"
            self.assertNotEqual(original["fixtureSha256"],
                                scorer.score(changed, self.results)["fixtureSha256"])

    def test_fixture_identity_does_not_depend_on_response_contents(self):
        complete = scorer.score(self.fixtures, self.results)
        missing = scorer.score(self.fixtures, [])
        self.assertEqual(complete["fixtureSha256"], missing["fixtureSha256"])
        self.assertNotEqual(complete["counts"], missing["counts"])


if __name__ == "__main__":
    unittest.main()
