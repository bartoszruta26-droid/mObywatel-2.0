# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Preserve nonempty path segments consisting solely of literal spaces."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "organize_files.py"


@unittest.skipIf(sys.platform == "win32", "Windows does not preserve space-only names")
class OrganizerWhitespaceOnlySegmentsTest(unittest.TestCase):
    def test_literal_space_group_and_leaf_do_not_collapse_to_parent(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            source, out = root / "input", root / "output"
            source.mkdir()
            fixtures = {
                " __notes.txt": (out / " " / "notes.txt", b"one-space group"),
                "  __notes.txt": (out / "  " / "notes.txt", b"two-space group"),
                "plain__ ": (out / "plain" / " ", b"one-space leaf"),
                "plain__  ": (out / "plain" / "  ", b"two-space leaf"),
                "notes.txt": (out / "notes.txt", b"standalone notes"),
            }
            for name, (_, payload) in fixtures.items():
                (source / name).write_bytes(payload)
            result = subprocess.run(
                [sys.executable, str(SCRIPT), str(source), str(out)], cwd=root,
                capture_output=True, encoding="utf-8", timeout=10,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertIn("Processed: 5; skipped: 0", result.stdout)
            self.assertEqual(
                {p for p in out.rglob("*") if p.is_file()},
                {target for target, _ in fixtures.values()},
            )
            for name, (target, payload) in fixtures.items():
                with self.subTest(name=name):
                    self.assertEqual(target.read_bytes(), payload)
                    self.assertEqual((source / name).read_bytes(), payload)
