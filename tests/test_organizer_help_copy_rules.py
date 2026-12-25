# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

"""Make the organizer's copy and partial-failure rules visible before a run."""

from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


class OrganizerHelpCopyRulesTests(unittest.TestCase):
    def test_both_help_flags_describe_the_copy_layout_and_partial_result(self):
        for flag in ("-h", "--help"):
            with self.subTest(flag=flag), tempfile.TemporaryDirectory() as work:
                source = Path(work) / "a__b.txt"
                source.write_text("synthetic\n", encoding="utf-8")
                result = subprocess.run(
                    [sys.executable, str(SCRIPT), flag], cwd=work, capture_output=True,
                    encoding="utf-8", timeout=5,
                )

                self.assertEqual(result.returncode, 0)
                self.assertEqual(result.stderr, "")
                self.assertIn("a__b.txt becomes a/b.txt.", result.stdout)
                self.assertIn("Only top-level regular files are copied", result.stdout)
                self.assertIn("names starting with . or _ are skipped.", result.stdout)
                self.assertIn("If a target path already exists, the run stops.", result.stdout)
                self.assertIn("Earlier completed copies remain in place.", result.stdout)
                self.assertEqual(list(Path(work).iterdir()), [source])
                self.assertEqual(source.read_text(encoding="utf-8"), "synthetic\n")
