# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors

"""Report copy progress if inspecting an ordinary source entry fails."""

from contextlib import redirect_stderr, redirect_stdout
from io import StringIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import organize_files as organizer


class OrganizerInspectionFailureTests(unittest.TestCase):
    def run_cli(self, source, output):
        stdout, stderr = StringIO(), StringIO()
        with patch.object(organizer.sys, "argv",
                          ["organize_files.py", str(source), str(output)]):
            with redirect_stdout(stdout), redirect_stderr(stderr):
                status = organizer.main()
        return status, stdout.getvalue(), stderr.getvalue()

    def test_interrupted_source_inspection_counts_only_completed_copies(self):
        for method in ("is_symlink", "is_file"):
            with self.subTest(method=method), TemporaryDirectory() as work:
                root = Path(work).resolve()
                source, output, retry = root / "input", root / "output", root / "retry"
                source.mkdir()
                samples = {"a.txt": b"first", "b.txt": b"second", "c.txt": b"third"}
                for name, payload in samples.items():
                    (source / name).write_bytes(payload)
                original = getattr(Path, method)

                def inspect(path, *args, **kwargs):
                    if path == source / "b.txt":
                        raise PermissionError("synthetic metadata read failure")
                    return original(path, *args, **kwargs)

                with patch.object(Path, method, inspect):
                    status, stdout, stderr = self.run_cli(source, output)
                self.assertEqual(status, 1)
                self.assertEqual(stdout, "")
                self.assertIn("Could not inspect source file 'b.txt'", stderr)
                self.assertIn("synthetic metadata read failure", stderr)
                self.assertIn("Files fully copied before failure: 1.", stderr)
                self.assertEqual({p.name: p.read_bytes() for p in output.iterdir()},
                                 {"a.txt": b"first"})
                self.assertEqual({p.name: p.read_bytes() for p in source.iterdir()}, samples)

                status, stdout, stderr = self.run_cli(source, retry)
                self.assertEqual((status, stderr), (0, ""))
                self.assertIn("Processed: 3; skipped: 0", stdout)
                self.assertEqual({p.name: p.read_bytes() for p in retry.iterdir()}, samples)


if __name__ == "__main__":
    unittest.main()
