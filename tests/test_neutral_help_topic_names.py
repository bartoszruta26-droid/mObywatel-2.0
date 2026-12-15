# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0

"""Static checks for the distinct topic names and initial disclosure state."""

import unittest
from html.parser import HTMLParser
from pathlib import Path


class Disclosures(HTMLParser):
    def __init__(self):
        super().__init__()
        self.stack = []
        self.topics = []
        self.current = None
        self.tabindices = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if "tabindex" in attrs:
            self.tabindices.append((tag, attrs["tabindex"]))
        if tag == "details":
            if self.current is not None:
                raise ValueError("Nested topic in the Help fixture")
            self.current = {"attrs": attrs, "children": [], "summary": "", "summary_attrs": []}
            self.topics.append(self.current)
        elif self.current is not None and self.stack and self.stack[-1] == "details":
            self.current["children"].append(tag)
            if tag == "summary":
                self.current["summary_attrs"].append(attrs)
        if tag not in {"meta", "link", "br", "hr", "img", "input", "area", "base", "col", "embed", "param", "source", "track", "wbr"}:
            self.stack.append(tag)

    def handle_data(self, data):
        if self.current is not None and "summary" in self.stack:
            self.current["summary"] += data

    def handle_endtag(self, tag):
        if not self.stack or self.stack[-1] != tag:
            raise ValueError(f"Unexpected closing tag: {tag}")
        self.stack.pop()
        if tag == "details":
            self.current = None


class NeutralHelpDisclosureTests(unittest.TestCase):
    def setUp(self):
        fixture = Path(__file__).resolve().parents[1] / "docs/audits/fixtures/neutral-help-accordion.html"
        self.parser = Disclosures()
        self.parser.feed(fixture.read_text(encoding="utf-8"))
        self.parser.close()

    def test_native_summaries_have_distinct_visible_names(self):
        names = [topic["summary"].strip() for topic in self.parser.topics]
        self.assertTrue(all(names))
        self.assertEqual(len(set(names)), len(names))

    def test_topics_share_group_and_start_closed(self):
        self.assertEqual({topic["attrs"].get("name") for topic in self.parser.topics}, {"pomoc"})
        for topic in self.parser.topics:
            self.assertNotIn("open", topic["attrs"])


if __name__ == "__main__":
    unittest.main()
