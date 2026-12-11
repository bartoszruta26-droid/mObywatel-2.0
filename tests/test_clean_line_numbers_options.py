# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Check that a partial option never turns a local preview into a write."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class CleanupOptionTests(unittest.TestCase):
    def test_abbreviated_flags_are_rejected_without_touching_files(self):
        script = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"
        source = b"1  a\n2  b\n3  c\n4  d\n5  e\n"
        for flags in (("--w",), ("--write", "--ren")):
            with self.subTest(flags=flags), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                local_script = root / script.name
                shutil.copyfile(script, local_script)
                fixture = root / "sample.txt.html"
                fixture.write_bytes(source)

                run = subprocess.run(
                    [sys.executable, str(local_script), *flags],
                    cwd=root, capture_output=True, encoding="utf-8", timeout=10,
                )

                self.assertEqual(run.returncode, 2)
                self.assertIn("unrecognized arguments", run.stderr)
                self.assertEqual(fixture.read_bytes(), source)
                self.assertEqual(sorted(item.name for item in root.iterdir()),
                                 [script.name, fixture.name])
