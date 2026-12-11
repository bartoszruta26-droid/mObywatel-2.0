# SPDX-FileCopyrightText: 2026 bartoszruta26-droid
# SPDX-License-Identifier: CC0-1.0

"""Check that the neutral Help demo retains native disclosure controls."""

import unittest
from html.parser import HTMLParser
from pathlib import Path


class DisclosureParser(HTMLParser):
    void = frozenset("area base br col embed hr img input link meta param source track wbr".split())

    def __init__(self):
        super().__init__()
        self.open_elements = []
        self.children = []

    def handle_starttag(self, tag, attrs):
        if self.open_elements and self.open_elements[-1][0] == "details":
            self.open_elements[-1][1].append((tag, dict(attrs)))
        children = []
        if tag == "details":
            self.children.append(children)
        if tag not in self.void:
            self.open_elements.append((tag, children))

    def handle_endtag(self, tag):
        for index in range(len(self.open_elements) - 1, -1, -1):
            if self.open_elements[index][0] == tag:
                del self.open_elements[index:]
                break


class NeutralHelpDisclosureTests(unittest.TestCase):
    def test_native_summary_is_first_and_keeps_default_keyboard_behavior(self):
        fixture = (
            Path(__file__).resolve().parents[1]
            / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        )
        parsed = DisclosureParser()
        parsed.feed(fixture.read_text(encoding="utf-8"))
        parsed.close()
        self.assertEqual(len(parsed.children), 2)
        for index, children in enumerate(parsed.children, start=1):
            with self.subTest(topic=index):
                self.assertTrue(children)
                self.assertEqual(children[0][0], "summary", "Summary must be the first direct element.")
                summaries = [attrs for tag, attrs in children if tag == "summary"]
                self.assertEqual(len(summaries), 1)
                self.assertFalse(
                    {"hidden", "inert", "aria-hidden", "aria-expanded", "role", "tabindex"}
                    & summaries[0].keys(),
                    "Let the browser expose focus, role and state for the native control.",
                )
