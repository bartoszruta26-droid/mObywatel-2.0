# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer

FIXTURE = Path(__file__).resolve().parents[1] / "docs/architecture/qwen-polish-evaluation-fixtures.json"


class UnicodeScalarTests(unittest.TestCase):
    def run_score(self, fixtures, replies):
        with tempfile.TemporaryDirectory() as folder:
            fixture_path = Path(folder) / "fixtures.json"
            reply_path = Path(folder) / "replies.json"
            for path, content in ((fixture_path, fixtures), (reply_path, replies)):
                path.write_text(json.dumps(content, ensure_ascii=True), encoding="ascii")
            output = io.StringIO()
            with redirect_stdout(output):
                status = scorer.main([str(fixture_path), str(reply_path)])
            return status, json.loads(output.getvalue())

    def test_valid_json_surrogate_pair_is_one_supplementary_character(self):
        fixtures = scorer.read_json(FIXTURE)
        fixtures["cases"][0]["expected"] = "Próba \U0001F642"
        replies = [
            {"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
            for row in fixtures["cases"]
        ]
        status, report = self.run_score(fixtures, replies)
        self.assertEqual(status, 0)
        self.assertEqual(report["counts"]["MATCH"], 10)

    def test_unpaired_escapes_produce_only_an_invalid_input_receipt(self):
        for source in ("fixture", "reply"):
            for value in ("\ud800", "\udfff"):
                with self.subTest(source=source, value=ascii(value)):
                    fixtures = scorer.read_json(FIXTURE)
                    replies = [
                        {"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                        for row in fixtures["cases"]
                    ]
                    if source == "fixture":
                        fixtures["cases"][0]["prompt"] = "Fikcyjna próba " + value
                    else:
                        replies[0]["text"] = "Fikcyjna próba " + value
                    self.assertEqual(
                        self.run_score(fixtures, replies),
                        (2, {"scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                             "result": "INVALID_INPUT"}),
                    )
