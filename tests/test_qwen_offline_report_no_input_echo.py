# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""The offline scorer reports outcomes without echoing fixture strings."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class OfflineReport(unittest.TestCase):
    def test_cli_report_does_not_echo_prompt_expected_or_supplied_text(self):
        fixture = json.loads((ROOT / "docs/architecture/qwen-polish-evaluation-fixtures.json")
                             .read_text(encoding="utf-8"))
        row = fixture["cases"][0]
        row.update(prompt="MARKER_FIXTURE_PROMPT", expected="MARKER_EXPECTED_ANSWER")
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path, result = root / "fixture.json", root / "result.json"
            path.write_text(json.dumps(fixture), encoding="utf-8")
            result.write_text(json.dumps([{"id":row["id"], "status":"COMPLETE",
                                           "text":"MARKER_SUPPLIED_ANSWER"}]), encoding="utf-8")
            proc = subprocess.run(
                [sys.executable, str(ROOT / "scripts/score_qwen_polish_evaluation.py"),
                 str(path), str(result)],
                cwd=root, capture_output=True, encoding="utf-8", timeout=10, check=False,
            )
        self.assertEqual(proc.returncode, 1)
        self.assertEqual(proc.stderr, "")
        report = json.loads(proc.stdout)
        self.assertEqual(report["counts"]["MISMATCH"], 1)
        self.assertEqual(report["counts"]["MISSING"], 9)
        self.assertEqual(report["cases"][0], {"id":row["id"], "outcome":"MISMATCH"})
        for marker in ("MARKER_FIXTURE_PROMPT", "MARKER_EXPECTED_ANSWER", "MARKER_SUPPLIED_ANSWER"):
            self.assertNotIn(marker, proc.stdout)
