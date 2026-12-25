# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0

"""Offline integrity checks for links in the neutral Help acceptance index."""
import re
import unittest
from pathlib import Path
from urllib.parse import urlsplit


AUDIT = Path(__file__).resolve().parents[1] / "docs" / "audits"
INDEX = AUDIT / "neutral-help-acceptance-index.md"
DEMO = "fixtures/neutral-help-accordion.html"
INLINE = re.compile(r"\[[^\]\n]+\]\(([^\s)]+)\)")


def relative_links(text):
    """The index uses simple inline links; external references are not opened."""
    for target in INLINE.findall(text):
        url = urlsplit(target)
        if not url.scheme and not url.netloc and url.path:
            yield url.path


class NeutralHelpAcceptanceIndex(unittest.TestCase):
    def assert_exact_file(self, origin, target, root=AUDIT):
        current = origin.parent
        for segment in Path(target).parts:
            if segment == "..":
                current = current.parent
                self.assertTrue(current.is_relative_to(root), target)
                continue
            self.assertIn(segment, {entry.name for entry in current.iterdir()},
                          f"Unavailable link from {origin.name}: {target}")
            current = current / segment
        self.assertTrue(current.is_file(), f"Not a file: {target}")

    def test_index_points_to_the_demo_and_existing_notes(self):
        text = INDEX.read_text(encoding="utf-8")
        links = tuple(relative_links(text))
        self.assertIn(DEMO, links)
        self.assertIn("neutral-help-local-browser-setup.md", links)
        self.assertIn("neutral-help-accessibility-smoke-checklist.md", links)
        notes = [target for target in links if target.startswith("neutral-help-")]
        self.assertGreaterEqual(len(set(notes)), 2)
        for target in links:
            with self.subTest(target=target):
                self.assert_exact_file(INDEX, target)

    def test_linked_help_notes_can_open_the_same_demo(self):
        notes = {
            target for target in relative_links(INDEX.read_text(encoding="utf-8"))
            if target.startswith("neutral-help-")
        }
        prototype_references = 0
        for target in sorted(notes):
            note = AUDIT / target
            for link in relative_links(note.read_text(encoding="utf-8")):
                if Path(link).name.casefold() == "neutral-help-accordion.html":
                    with self.subTest(note=target, link=link):
                        self.assertEqual(link, DEMO)
                        self.assert_exact_file(note, link)
                    prototype_references += 1
        self.assertGreater(prototype_references, 0)


if __name__ == "__main__":
    unittest.main()
