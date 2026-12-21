# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

import ast
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


@unittest.skipUnless(os.name == "posix", "Control characters in pathnames require POSIX")
class OrganizerSingleLineOutputTests(unittest.TestCase):
    def test_nonprinting_destination_names_keep_copy_summary_on_one_line(self):
        for name in ("wynik\npróba", "wynik\rpróba", "wynik\tpróba", "wynik\u2028próba"):
            with self.subTest(name=name), tempfile.TemporaryDirectory() as work:
                root = Path(work).resolve()
                source = root / "notes"
                source.mkdir()
                original = source / "draft__sample.txt"
                original.write_bytes(b"synthetic note")
                destination = root / name
                result = subprocess.run(
                    [sys.executable, str(SCRIPT), str(source), str(destination)],
                    cwd=root, capture_output=True, encoding="utf-8", timeout=10,
                )

                self.assertEqual(result.returncode, 0, result.stderr)
                lines = result.stdout.splitlines()
                self.assertEqual(len(lines), 2, repr(result.stdout))
                summary, output = lines
                self.assertEqual(summary, "Processed: 1; skipped: 0")
                self.assertTrue(output.startswith("Output: "))
                self.assertTrue(output.isprintable())
                self.assertEqual(ast.literal_eval(output.removeprefix("Output: ")), str(destination))
                self.assertEqual(original.read_bytes(), b"synthetic note")
                self.assertEqual((destination / "draft" / "sample.txt").read_bytes(),
                                 b"synthetic note")
