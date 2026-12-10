# SPDX-FileCopyrightText: 2026 bartoszruta26-droid
# SPDX-License-Identifier: CC0-1.0

"""Static fragment-navigation checks for the neutral Help fixture."""

import unittest
from collections import defaultdict
from html.parser import HTMLParser
from pathlib import Path


class FixtureParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.targets = defaultdict(list)
        self.fragments = []

    def handle_starttag(self, tag, attrs):
        values = dict(attrs)
        if "id" in values:
            self.targets[values["id"]].append((tag, values.get("tabindex")))
        href = values.get("href")
        if tag == "a" and href and href.startswith("#"):
            self.fragments.append(href[1:])


class NeutralHelpFixtureTests(unittest.TestCase):
    def test_fragment_links_target_unique_focusable_headings(self):
        fixture = (
            Path(__file__).resolve().parents[1]
            / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        )
        parsed = FixtureParser()
        parsed.feed(fixture.read_text(encoding="utf-8"))
        parsed.close()
        self.assertCountEqual(parsed.fragments, ["tematy", "poczatek"])
        self.assertEqual(parsed.targets["tematy"], [("h2", "-1")])
        self.assertEqual(parsed.targets["poczatek"], [("h1", "-1")])
