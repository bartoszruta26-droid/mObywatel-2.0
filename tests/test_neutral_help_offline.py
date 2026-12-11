# SPDX-FileCopyrightText: 2026 bartoszruta26-droid
# SPDX-License-Identifier: CC0-1.0

"""Offline contract for the standalone neutral Help demo."""

import re
import unittest
from html.parser import HTMLParser
from pathlib import Path


class ResourceReferences(HTMLParser):
    def __init__(self):
        super().__init__()
        self.references = []
        self.styles = []
        self.in_style = False

    def handle_starttag(self, tag, attrs):
        self.in_style = tag == "style"
        for key, value in attrs:
            if key in {"href", "src", "srcset", "poster", "data"}:
                if not (tag == "a" and key == "href" and value and value.startswith("#")):
                    self.references.append((tag, key, value))
            if key == "style" and value:
                self.styles.append(value)

    def handle_endtag(self, tag):
        if tag == "style":
            self.in_style = False

    def handle_data(self, data):
        if self.in_style:
            self.styles.append(data)


class NeutralHelpOfflineTests(unittest.TestCase):
    def test_fixture_has_no_asset_dependencies(self):
        fixture = (
            Path(__file__).resolve().parents[1]
            / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        )
        parsed = ResourceReferences()
        parsed.feed(fixture.read_text(encoding="utf-8"))
        parsed.close()
        self.assertEqual(parsed.references, [], "Only in-page fragment links are allowed.")
        self.assertNotRegex(
            "\n".join(parsed.styles).lower(),
            re.compile(r"@import\b|url\s*\("),
            "The standalone demo should not load linked CSS assets.",
        )
