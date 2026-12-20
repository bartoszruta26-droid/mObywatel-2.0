# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2

from contextlib import redirect_stderr, redirect_stdout
from io import StringIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import organize_files as organizer


class OrganizerOutputPreparationFailureTests(unittest.TestCase):
    def run_cli(self, source, output):
        stdout, stderr = StringIO(), StringIO()
        with patch.object(organizer.sys, "argv", ["organize_files.py", str(source), str(output)]):
            with redirect_stdout(stdout), redirect_stderr(stderr):
                status = organizer.main()
        return status, stdout.getvalue(), stderr.getvalue()

    def test_denied_output_root_reports_error_without_copy_and_allows_retry(self):
        with TemporaryDirectory() as work:
            root = Path(work).resolve()
            source, output = root / "source", root / "out"
            source.mkdir()
            fixture = source / "folder__sample.txt"
            fixture.write_bytes(b"synthetic\n")
            real_mkdir = Path.mkdir

            def deny_output(path, *args, **kwargs):
                if path == output:
                    raise PermissionError("synthetic output preparation denial")
                return real_mkdir(path, *args, **kwargs)

            with patch.object(Path, "mkdir", deny_output):
                with patch.object(organizer.shutil, "copy2") as copy:
                    status, stdout, stderr = self.run_cli(source, output)
                    copy.assert_not_called()

            self.assertEqual(status, 1)
            self.assertEqual(stdout, "")
            self.assertIn(f"Could not prepare output directory {output}", stderr)
            self.assertIn("synthetic output preparation denial", stderr)
            self.assertFalse(output.exists())
            self.assertEqual(fixture.read_bytes(), b"synthetic\n")

            status, stdout, stderr = self.run_cli(source, output)
            self.assertEqual(status, 0)
            self.assertIn("Processed: 1; skipped: 0", stdout)
            self.assertEqual(stderr, "")
            self.assertEqual((output / "folder" / "sample.txt").read_bytes(), b"synthetic\n")
