# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026
"""Exercise a mixed batch of disposable files in preview and write modes."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


class CleanLineNumbersBatchTests(unittest.TestCase):
    def test_mixed_batch_preserves_unselected_bytes(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            numbered = b"1  alpha\r\n2  beta\r\n3  gamma\r\n4  delta\r\n5  epsilon\r\n"
            original = {
                "numbered.txt": numbered,
                "plain.txt": b"Fictional notes.\n",
                "legacy.txt": "caf\u00e9\n".encode("latin-1"),
                "earlier.txt.bak": b"Earlier preserved copy.\n",
            }
            for name, payload in original.items():
                (root / name).write_bytes(payload)

            def run(*flags):
                return subprocess.run(
                    [sys.executable, str(script), *flags],
                    cwd=root, capture_output=True, encoding="utf-8", timeout=10, check=True,
                ).stdout

            preview = run()
            self.assertIn("Summary: scanned=2, candidates=1, errors=0", preview)
            for name, payload in original.items():
                self.assertEqual((root / name).read_bytes(), payload, name)
            self.assertFalse((root / "numbered.txt.bak").exists())

            written = run("--write")
            self.assertIn("Summary: scanned=2, candidates=1, errors=0", written)
            self.assertEqual((root / "numbered.txt").read_bytes(), b"alpha\r\nbeta\r\ngamma\r\ndelta\r\nepsilon\r\n")
            self.assertEqual((root / "numbered.txt.bak").read_bytes(), numbered)
            for name in ("plain.txt", "legacy.txt", "earlier.txt.bak"):
                self.assertEqual((root / name).read_bytes(), original[name], name)
