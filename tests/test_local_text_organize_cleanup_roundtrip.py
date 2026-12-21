# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise the two standalone utilities together on synthetic text only."""

from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
ORIGINAL = "1  Alfa\r\n2  Żółć\n3  Gamma\r\n4  Delta\n5  Epsilon\r\n".encode()
CLEANED = "Alfa\r\nŻółć\nGamma\r\nDelta\nEpsilon\r\n".encode()


class LocalTextRoundtripTests(unittest.TestCase):
    def test_only_the_organized_copy_is_cleaned_and_its_backup_is_exact(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            incoming = folder / "incoming"
            output = folder / "restored"
            incoming.mkdir()
            encoded = incoming / "notes__próba.txt"
            side = incoming / "ordinary.txt"
            encoded.write_bytes(ORIGINAL)
            side.write_bytes(b"ordinary synthetic text\n")

            def run(script, *args):
                result = subprocess.run(
                    [sys.executable, str(script), *args], cwd=incoming,
                    capture_output=True, encoding="utf-8", timeout=10,
                )
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                return result.stdout

            self.assertIn("Processed: 2; skipped: 0",
                          run(ROOT / "organize_files.py", str(incoming), str(output)))
            decoded = output / "notes" / "próba.txt"
            self.assertEqual(decoded.read_bytes(), ORIGINAL)
            cleanup = output / "clean_line_numbers.py"
            shutil.copyfile(ROOT / cleanup.name, cleanup)
            self.assertIn("próba.txt: Cleaned", run(cleanup, "--write"))
            self.assertEqual(decoded.read_bytes(), CLEANED)
            self.assertEqual(decoded.with_name("próba.txt.bak").read_bytes(), ORIGINAL)
            self.assertEqual(encoded.read_bytes(), ORIGINAL)
            self.assertEqual(set(incoming.iterdir()), {encoded, side})
            self.assertEqual((output / side.name).read_bytes(), side.read_bytes())
