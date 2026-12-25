# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""A failed numeric conversion should leave that listing untouched."""
from contextlib import redirect_stderr, redirect_stdout
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import clean_line_numbers as cleaner


class BatchNumericConversionTest(unittest.TestCase):
    def test_rejected_candidate_does_not_stop_cleaning_other_files(self):
        skipped = "1  Alfa\n2  Beta\n000003  Gamma\n4  Delta\n5  Epsilon\n"
        plain = ["Alfa", "Beta", "Gamma", "Delta", "Epsilon"]
        numbered = "".join(f"{n}  {text}\n" for n, text in enumerate(plain, start=1))

        def int_fixture(text):
            if text == "000003":
                raise ValueError("Fikcyjna odmowa konwersji")
            return int(text)

        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            first = root / "a-fixture.txt"
            second = root / "b-fixture.txt"
            first.write_bytes(skipped.encode("utf-8"))
            second.write_bytes(numbered.encode("utf-8"))
            out, err = io.StringIO(), io.StringIO()
            with patch.object(cleaner, "__file__", str(root / "clean_line_numbers.py")), \
                    patch.object(cleaner, "int", int_fixture, create=True), \
                    patch.object(cleaner.sys, "argv", ["clean_line_numbers.py", "--write"]), \
                    redirect_stdout(out), redirect_stderr(err):
                self.assertEqual(0, cleaner.main())
            self.assertEqual("", err.getvalue())
            self.assertIn("Summary: scanned=2, candidates=1, errors=0", out.getvalue())
            self.assertEqual(skipped.encode("utf-8"), first.read_bytes())
            self.assertFalse(first.with_suffix(".txt.bak").exists())
            self.assertEqual(("\n".join(plain) + "\n").encode("utf-8"), second.read_bytes())
            self.assertEqual(numbered.encode("utf-8"), second.with_suffix(".txt.bak").read_bytes())


if __name__ == "__main__":
    unittest.main()
