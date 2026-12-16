# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""An empty working tree is a successful no-op, not a failed cleanup."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


class EmptyTree(unittest.TestCase):
    def test_preview_and_write_do_not_count_the_tool_itself(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            before = script.read_bytes()
            for flags in ((), ("--write", "--rename")):
                with self.subTest(flags=flags):
                    result = subprocess.run(
                        [sys.executable, "-X", "utf8", str(script), *flags],
                        cwd=root, capture_output=True, encoding="utf-8", timeout=10,
                    )
                    self.assertEqual(result.returncode, 0, result.stderr)
                    self.assertEqual(result.stderr, "")
                    self.assertIn("Summary: scanned=0, candidates=0, errors=0", result.stdout)
                    self.assertEqual(list(root.iterdir()), [script])
                    self.assertEqual(script.read_bytes(), before)
