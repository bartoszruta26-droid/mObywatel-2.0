# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""An unusually long decimal prefix is ordinary text, not a batch failure."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "clean_line_numbers.py"


class LongDecimalPrefixTests(unittest.TestCase):
    @unittest.skipUnless(hasattr(sys, "set_int_max_str_digits"), "Requires decimal digit limit support")
    def test_write_skips_long_decimal_prefix_and_still_cleans_the_next_file(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            script = folder / SCRIPT.name
            shutil.copyfile(SCRIPT, script)
            unnumbered = folder / "a-long-decimal.txt"
            numbered = folder / "b-listing.txt"
            long_line = (b"0" * 699 + b"1  ordinary text\n2  b\n3  c\n4  d\n5  e\n")
            listing = b"1  a\n2  b\n3  c\n4  d\n5  e\n"
            unnumbered.write_bytes(long_line)
            numbered.write_bytes(listing)
            result = subprocess.run(
                [sys.executable, "-X", "int_max_str_digits=640", str(script), "--write"],
                cwd=folder, env={**os.environ, "PYTHONIOENCODING": "utf-8"},
                encoding="utf-8", capture_output=True, timeout=5,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertIn("errors=0", result.stdout)
            self.assertIn("candidates=1", result.stdout)
            self.assertEqual(unnumbered.read_bytes(), long_line)
            self.assertFalse(unnumbered.with_suffix(".txt.bak").exists())
            self.assertEqual(numbered.read_bytes(), b"a\nb\nc\nd\ne\n")
            self.assertEqual(numbered.with_suffix(".txt.bak").read_bytes(), listing)


if __name__ == "__main__":
    unittest.main()
