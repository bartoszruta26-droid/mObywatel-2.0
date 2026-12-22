# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify local path aliases using only temporary, synthetic JSON files."""

import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from scripts import score_qwen_polish_evaluation as scorer


class LocalEvaluationAliasTests(unittest.TestCase):
    def run_cli(self, fixtures, results):
        output = io.StringIO()
        with redirect_stdout(output):
            code = scorer.main([str(fixtures), str(results)])
        return code, output.getvalue()

    def test_regular_targets_match_direct_inputs_and_removed_targets_are_invalid(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            fixtures = root / "fixtures.json"
            results = root / "replies.json"
            cases = [{"id": key, "prompt": f"Próba {key}", "expected": f"Wzorzec {key}"}
                     for key in scorer.EXPECTED_IDS]
            fixtures.write_text(json.dumps({
                "schemaVersion": 1, "scope": "SYNTHETIC_OFFLINE_EVALUATION", "cases": cases,
            }), encoding="utf-8")
            results.write_text(json.dumps([
                {"id": case["id"], "status": "COMPLETE", "text": case["expected"]}
                for case in cases
            ]), encoding="utf-8")
            fixture_link, result_link = root / "copied-fixture.json", root / "copied-replies.json"
            try:
                fixture_link.symlink_to(fixtures.name)
                result_link.symlink_to(results.name)
            except (NotImplementedError, OSError):
                self.skipTest("Filesystem does not support creating the fixture links")
            direct = self.run_cli(fixtures, results)
            self.assertEqual(direct[0], 0)
            self.assertEqual(self.run_cli(fixture_link, result_link), direct)
            expected_error = {"scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY", "result": "INVALID_INPUT"}
            for target, link, fixture_path, result_path in (
                (fixtures, fixture_link, fixture_link, results),
                (results, result_link, fixtures, result_link),
            ):
                with self.subTest(target=target.name):
                    saved = target.read_bytes()
                    target.unlink()
                    self.assertTrue(link.is_symlink())
                    status, raw = self.run_cli(fixture_path, result_path)
                    self.assertEqual(status, 2)
                    self.assertEqual(json.loads(raw), expected_error)
                    self.assertNotIn(str(root), raw)
                    target.write_bytes(saved)
