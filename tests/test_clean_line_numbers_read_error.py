# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Check that a failed content read is reported without losing other work."""

import io
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import clean_line_numbers as tool


class CleanupReadErrorTests(unittest.TestCase):
    def test_full_read_failure_leaves_source_unmodified_and_reports_partial_result(self):
        original = b"1  alfa\n2  beta\n3  gamma\n4  delta\n5  epsilon\n"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            broken = root / "a-blocked.txt"
            good = root / "b-ok.txt"
            broken.write_bytes(original)
            good.write_bytes(original)
            real_open = Path.open

            def open_file(path, *args, **kwargs):
                if path == broken and kwargs.get("newline") == "":
                    raise OSError("synthetic read failure after initial scan")
                return real_open(path, *args, **kwargs)

            out = io.StringIO()
            with patch.object(tool, "__file__", str(root / "clean_line_numbers.py")), \
                 patch.object(Path, "open", new=open_file), \
                 patch("sys.argv", ["clean_line_numbers.py", "--write"]), redirect_stdout(out):
                result = tool.main()

            self.assertEqual(result, 1)
            self.assertIn("a-blocked.txt: Error: synthetic read failure", out.getvalue())
            self.assertIn("Summary: scanned=2, candidates=1, errors=1", out.getvalue())
            self.assertEqual(broken.read_bytes(), original)
            self.assertFalse(broken.with_suffix(".txt.bak").exists())
            self.assertEqual(good.read_bytes(), b"alfa\nbeta\ngamma\ndelta\nepsilon\n")
            self.assertEqual(good.with_suffix(".txt.bak").read_bytes(), original)
