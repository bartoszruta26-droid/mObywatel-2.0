# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Independent byte and character boundaries for synthetic offline scoring."""

import io
import json
from contextlib import redirect_stdout
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from scripts import score_qwen_polish_evaluation as scorer


class OfflineEvaluationBounds(unittest.TestCase):
    def test_file_byte_limit_includes_its_exact_boundary(self):
        payload = json.dumps([{"text":"żółć 🟢"}], ensure_ascii=False).encode("utf-8")
        with TemporaryDirectory() as work:
            path = Path(work) / "local-response.json"
            exact = payload + b" " * (scorer.MAX_BYTES - len(payload))
            self.assertEqual(len(exact), scorer.MAX_BYTES)
            path.write_bytes(exact)
            self.assertEqual(scorer.read_json(path), [{"text":"żółć 🟢"}])
            path.write_bytes(exact + b" ")
            with self.assertRaisesRegex(ValueError, "Input exceeds limit"):
                scorer.read_json(path)

    def test_multibyte_response_text_limit_counts_characters_not_encoded_bytes(self):
        with TemporaryDirectory() as work:
            root = Path(work)
            fixtures, results = root / "fixture.json", root / "responses.json"
            exact = "ż🟢" * 2048
            corpus = {"schemaVersion":1, "scope":"SYNTHETIC_OFFLINE_EVALUATION",
                      "cases":[{"id":key, "prompt":"Próba " + key, "expected":exact}
                               for key in scorer.EXPECTED_IDS]}
            fixtures.write_text(json.dumps(corpus, ensure_ascii=False), encoding="utf-8")
            rows = [{"id":key,"status":"COMPLETE","text":exact} for key in scorer.EXPECTED_IDS]
            for text, expected_code in ((exact, 0), (exact + "a", 2)):
                with self.subTest(expected_code=expected_code):
                    rows[0]["text"] = text
                    results.write_text(json.dumps(rows, ensure_ascii=False), encoding="utf-8")
                    self.assertLess(results.stat().st_size, scorer.MAX_BYTES)
                    output = io.StringIO()
                    with redirect_stdout(output):
                        self.assertEqual(scorer.main([str(fixtures), str(results)]), expected_code)
                    report = json.loads(output.getvalue())
                    if expected_code == 0:
                        self.assertEqual(report["counts"]["MATCH"], 10)
                    else:
                        self.assertEqual(report["result"], "INVALID_INPUT")
                    self.assertNotIn("ż🟢", output.getvalue())


if __name__ == "__main__":
    unittest.main()
