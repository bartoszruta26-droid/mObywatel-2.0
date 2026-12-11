# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""The cleanup targets the script's directory, not the caller's cwd."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class CleanupScopeTests(unittest.TestCase):
    def test_write_from_another_directory_only_cleans_the_script_tree(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            workspace = root / "workspace"
            caller = root / "caller"
            workspace.mkdir()
            caller.mkdir()
            script = workspace / "clean_line_numbers.py"
            shutil.copyfile(Path(__file__).resolve().parents[1] / script.name, script)
            intended = workspace / "fixture.txt"
            unrelated = caller / "fixture.txt"
            listing = b"1    one\n2    two\n3    three\n4    four\n5    five\n"
            intended.write_bytes(listing)
            unrelated.write_bytes(listing)

            result = subprocess.run(
                [sys.executable, str(script), "--write"],
                cwd=caller, capture_output=True, text=True, timeout=10,
            )

            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(intended.read_bytes(), b"one\ntwo\nthree\nfour\nfive\n")
            self.assertEqual(intended.with_suffix(".txt.bak").read_bytes(), listing)
            self.assertEqual(unrelated.read_bytes(), listing)
            self.assertEqual(list(caller.iterdir()), [unrelated])
