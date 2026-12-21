# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0

"""Structural checks only: no browser or printed output is generated."""
from html.parser import HTMLParser
from pathlib import Path
import re
import unittest


FIXTURE = (Path(__file__).resolve().parents[1] / "docs" / "audits" /
           "fixtures" / "display-preferences-print-sample.html")


class Page(HTMLParser):
    def __init__(self, source):
        super().__init__()
        self.tags = []
        self.feed(source)

    def handle_starttag(self, tag, attrs):
        self.tags.append((tag, dict(attrs)))


class NeutralAppearancePrintSampleTests(unittest.TestCase):
    def setUp(self):
        self.source = FIXTURE.read_text(encoding="utf-8")
        self.page = Page(self.source)

    def test_only_one_default_and_every_choice_has_a_label(self):
        inputs = [attrs for tag, attrs in self.page.tags if tag == "input"]
        self.assertEqual([x.get("id") for x in inputs], ["text-normal", "text-large"])
        self.assertEqual([x.get("id") for x in inputs if "checked" in x], ["text-normal"])
        self.assertEqual({(x.get("type"), x.get("name")) for x in inputs},
                         {("radio", "sample-size")})
        self.assertEqual([a.get("for") for t, a in self.page.tags if t == "label"],
                         ["text-normal", "text-large"])

    def test_print_hides_controls_without_hiding_or_resizing_the_sample(self):
        css = self.source.split("<style>", 1)[1].split("</style>", 1)[0]
        screen, printing = css.split("@media print", 1)
        self.assertRegex(screen, r"main:has\(#text-large:checked\)\s+\.sample\s*"
                                 r"\{\s*font-size:\s*1\.5rem;\s*\}")
        self.assertRegex(printing, r"\.screen-only\s*\{\s*display:\s*none;\s*\}")
        self.assertRegex(printing, r"\.sample\s*\{\s*color:\s*black;\s*background:\s*white;\s*\}")
        self.assertNotRegex(printing, r"font(?:-size)?\s*:")
        self.assertIn(("fieldset", {"class": "screen-only"}), self.page.tags)
        self.assertIn(("section", {"class": "sample", "aria-labelledby": "sample-heading"}),
                      self.page.tags)

    def test_fixture_is_offline_and_cannot_submit_or_print_automatically(self):
        denied = {"form", "script", "iframe", "link", "img", "object", "embed", "a"}
        self.assertFalse(denied.intersection(t for t, _ in self.page.tags))
        self.assertFalse(any(re.match(r"^on|src$|href$|action$", name)
                             for _, attrs in self.page.tags for name in attrs))
        self.assertNotRegex(self.source, r"@import|url\(")
