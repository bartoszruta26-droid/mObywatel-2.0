# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0
"""Keep the two native disclosure controls between the in-page links."""

import unittest
from html.parser import HTMLParser
from pathlib import Path


class NavigationControls(HTMLParser):
    def __init__(self):
        super().__init__()
        self.sequence = []

    def handle_starttag(self, tag, attrs):
        if tag == "a":
            self.sequence.append(("link", dict(attrs).get("href")))
        elif tag == "summary":
            self.sequence.append(("topic", None))


class NeutralHelpNavigationSourceOrderTests(unittest.TestCase):
    def test_links_frame_both_topic_controls_in_document_order(self):
        root = Path(__file__).resolve().parents[1]
        fixture = root / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        controls = NavigationControls()
        controls.feed(fixture.read_text(encoding="utf-8"))
        controls.close()
        self.assertEqual(
            controls.sequence,
            [("link", "#tematy"), ("topic", None), ("topic", None), ("link", "#poczatek")],
        )
