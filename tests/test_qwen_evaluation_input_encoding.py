# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors

"""Check stable CLI outcomes for synthetic corpora serialized in other encodings."""

from contextlib import redirect_stdout
from io import StringIO
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from scripts import score_qwen_polish_evaluation as scorer


class EvaluationInputEncodingTests(unittest.TestCase):
    def run_cli(self, fixtures, results):
        output = StringIO()
        with redirect_stdout(output):
            status = scorer.main([str(fixtures), str(results)])
        return status, json.loads(output.getvalue())

    def test_only_plain_utf8_is_accepted_for_either_synthetic_input(self):
        rows = [{"id": f"PL-{i:02d}", "prompt": f"Fikcyjna próba {i}",
                 "expected": f"Zażółć {i}"} for i in range(1, 11)]
        fixtures = {"schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION",
                    "cases": rows}
        results = [{"id": row["id"], "status": "COMPLETE", "text": row["expected"]}
                   for row in rows]
        serialized = [json.dumps(payload, ensure_ascii=False) for payload in
                      (fixtures, results)]

        with TemporaryDirectory() as work:
            root = Path(work)
            paths = [root / "pytania.json", root / "odpowiedzi.json"]
            for index in range(len(paths)):
                for codec in ("utf-8-sig", "utf-16", "utf-32"):
                    with self.subTest(input=paths[index].name, codec=codec):
                        for i, leaf in enumerate(paths):
                            leaf.write_bytes(serialized[i].encode(codec if i == index else "utf-8"))
                        status, report = self.run_cli(*paths)
                        self.assertEqual(status, 2)
                        self.assertEqual(report, {
                            "scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY",
                            "result": "INVALID_INPUT",
                        })

                        paths[index].write_bytes(serialized[index].encode("utf-8"))
                        status, report = self.run_cli(*paths)
                        self.assertEqual(status, 0)
                        self.assertEqual(report["counts"]["MATCH"], 10)


if __name__ == "__main__":
    unittest.main()
