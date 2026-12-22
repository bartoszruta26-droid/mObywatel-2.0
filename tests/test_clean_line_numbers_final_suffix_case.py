# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Only the documented literal final .html extension is removed."""
import tempfile
import unittest
from pathlib import Path

from clean_line_numbers import rename_html_files


class RenameFinalSuffixTests(unittest.TestCase):
    def test_preview_and_write_remove_only_the_literal_final_suffix(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            cases = {
                "probka.txt.html": b"one synthetic sample",
                "druga.txt.HTML": b"uppercase suffix",
                "trzecia.txt.Html": b"mixed suffix",
                "plain.html": b"without underlying extension",
                "fourth.html.txt": b"nonfinal suffix",
            }
            for name, payload in cases.items():
                (root / name).write_bytes(payload)
            source, target = root / "probka.txt.html", root / "probka.txt"
            expected = [(source, target)]
            self.assertEqual(rename_html_files(root), expected)
            self.assertFalse(target.exists())
            self.assertEqual(rename_html_files(root, dry_run=False), expected)
            self.assertFalse(source.exists())
            self.assertEqual(target.read_bytes(), cases.pop(source.name))
            self.assertEqual({p.name: p.read_bytes() for p in root.iterdir() if p != target}, cases)

