# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise interruption reporting with local synthetic text files."""
from contextlib import redirect_stderr, redirect_stdout
import io
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch

import organize_files as organizer


class OrganizerInterruptReceiptTests(unittest.TestCase):
    def run_cli(self, source, output):
        stdout, stderr = io.StringIO(), io.StringIO()
        with patch.object(sys, "argv", ["organize_files.py", str(source), str(output)]):
            with redirect_stdout(stdout), redirect_stderr(stderr):
                code = organizer.main()
        return code, stdout.getvalue(), stderr.getvalue()

    def test_interruption_reports_no_success_and_preserves_known_files(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            source, output = folder / "source", folder / "output"
            source.mkdir()
            for name in ("a__one.txt", "b__two.txt", "c__three.txt"):
                (source / name).write_bytes(b"synthetic text")
            copy = shutil.copy2
            def interrupted(second, destination):
                if second.name == "b__two.txt":
                    destination.write_bytes(b"partial")
                    raise KeyboardInterrupt
                return copy(second, destination)

            with patch.object(organizer.shutil, "copy2", side_effect=interrupted):
                code, stdout, stderr = self.run_cli(source, output)
            self.assertEqual(130, code)
            self.assertEqual("", stdout)
            self.assertIn("Check the output before retrying", stderr)
            self.assertIn("current copy may be incomplete", stderr)
            self.assertEqual(1, len(stderr.splitlines()))
            self.assertEqual(b"synthetic text", (output / "a/one.txt").read_bytes())
            self.assertEqual(b"partial", (output / "b/two.txt").read_bytes())
            self.assertFalse((output / "c/three.txt").exists())
            self.assertTrue(all(path.read_bytes() == b"synthetic text" for path in source.iterdir()))

    def test_interruption_before_listing_does_not_create_output(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            source, output = folder / "source", folder / "output"
            source.mkdir()
            with patch.object(Path, "iterdir", side_effect=KeyboardInterrupt):
                code, stdout, stderr = self.run_cli(source, output)
            self.assertEqual(130, code)
            self.assertEqual("", stdout)
            self.assertIn("Interrupted.", stderr)
            self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
