# SPDX-FileCopyrightText: 2026 bartoszruta26-droid
# SPDX-License-Identifier: EUPL-1.2
import errno
import io
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import clean_line_numbers as cleanup


class DirectoryScanFailureTests(unittest.TestCase):
    def run_fixture(self, *options, fail="hidden"):
        text = "".join(f"{i}  wpis {i}\n" for i in range(1, 6))
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "hidden").mkdir()
            readable = root / "visible"
            readable.mkdir()
            target = readable / "probe.txt"
            target.write_text(text, encoding="utf-8")
            scandir = cleanup.os.scandir

            def controlled_scan(path):
                if fail is not None and Path(path).name == fail:
                    raise PermissionError(errno.EACCES, "synthetic access error", str(path))
                return scandir(path)

            output, errors = io.StringIO(), io.StringIO()
            with (
                patch.object(cleanup, "__file__", str(root / "clean_line_numbers.py")),
                patch.object(cleanup.os, "scandir", side_effect=controlled_scan),
                patch.object(cleanup.sys, "argv", ["clean_line_numbers.py", *options]),
                redirect_stdout(output),
                redirect_stderr(errors),
            ):
                result = cleanup.main()
            backup = readable / "probe.txt.bak"
            return result, output.getvalue(), errors.getvalue(), target.read_text(encoding="utf-8"), text, backup.exists()

    def test_incomplete_preview_reports_error_and_continues_to_visible_sibling(self):
        code, stdout, stderr, actual, original, backup = self.run_fixture()
        self.assertEqual(code, 1)
        self.assertIn("scanned=1, candidates=1, errors=1", stdout)
        self.assertIn("directory scan incomplete", stderr)
        self.assertIn("hidden", stderr)
        self.assertEqual(actual, original)
        self.assertFalse(backup)

    def test_rename_pass_error_stops_before_content_write(self):
        code, stdout, stderr, actual, original, backup = self.run_fixture("--rename", "--write")
        self.assertEqual(code, 1)
        self.assertIn("rename pass stopped", stderr)
        self.assertIn("hidden", stderr)
        self.assertNotIn("Summary:", stdout)
        self.assertEqual(actual, original)
        self.assertFalse(backup)

    def test_complete_preview_is_still_successful(self):
        code, stdout, stderr, actual, original, backup = self.run_fixture(fail=None)
        self.assertEqual(code, 0)
        self.assertIn("scanned=1, candidates=1, errors=0", stdout)
        self.assertEqual(stderr, "")
        self.assertEqual(actual, original)
        self.assertFalse(backup)
