# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0

"""Check that standalone Help notes do not collide in a case-insensitive checkout."""

from pathlib import Path
import unittest


class NeutralHelpNoteNamesTests(unittest.TestCase):
    def test_help_note_names_are_unique_ignoring_case(self):
        audit = Path(__file__).resolve().parents[1] / "docs" / "audits"
        names = {}
        for note in sorted(audit.iterdir()):
            key = note.name.casefold()
            if not note.is_file() or not key.startswith("neutral-help-") or not key.endswith(".md"):
                continue
            self.assertNotIn(
                key, names, f"Help note filenames differ only in case: {names.get(key)} / {note.name}"
            )
            names[key] = note.name
        self.assertIn("neutral-help-acceptance-index.md", names)
