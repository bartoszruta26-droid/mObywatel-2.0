# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026

"""Static checks of the standalone demo, not browser measurements."""

import re
import unittest
from html.parser import HTMLParser
from pathlib import Path


FIXTURE = Path(__file__).resolve().parents[1] / "docs/audits/fixtures/display-preferences-native-controls-sample.html"


class Sample(HTMLParser):
    def __init__(self, source):
        super().__init__()
        self.section = None
        self.sections = {}
        self.tags = []
        self.feed(source)

    def handle_starttag(self, tag, attr):
        fields = dict(attr)
        self.tags.append((tag, fields))
        if tag == "section":
            self.section = fields["aria-labelledby"]
            self.sections[self.section] = (fields["class"].split(), [])
        if self.section is not None:
            self.sections[self.section][1].append((tag, fields))

    def handle_endtag(self, tag):
        if tag == "section":
            self.section = None


class NativeSampleTests(unittest.TestCase):
    def setUp(self):
        self.html = FIXTURE.read_text(encoding="utf-8")
        self.page = Sample(self.html)
        self.css = re.search(r"<style>(.*?)</style>", self.html, re.S)[1]
        self.rules = {selector.strip(): declarations for selector, declarations
                      in re.findall(r"([^{}]+)\{([^{}]*)\}", self.css)}

    def test_only_the_large_sample_changes_its_relative_font_size(self):
        self.assertEqual(self.page.sections["sample-regular-title"][0], ["sample"])
        self.assertEqual(self.page.sections["sample-large-title"][0], ["sample", "sample-large"])
        self.assertRegex(self.rules[".sample-large"], r"font-size:\s*1\.5em\s*;")
        self.assertNotRegex(self.rules[".sample"], r"\bfont(?:-size)?\s*:")

    def test_each_control_has_a_native_label_and_section_local_inheritance(self):
        expected_ids = set()
        for title, (_classes, fields) in self.page.sections.items():
            self.assertIn(("h2", {"id": title}), fields)
            ids = [props["id"] for tag, props in fields if tag in {"input", "select"}]
            self.assertEqual(len(ids), 2)
            self.assertEqual(set(ids), {props["for"] for tag, props in fields if tag == "label"})
            self.assertFalse(expected_ids.intersection(ids))
            expected_ids.update(ids)
        controls = self.rules[".sample input, .sample select"]
        self.assertRegex(controls, r"font:\s*inherit\s*;")
        self.assertRegex(controls, r"inline-size:\s*100%\s*;")
        self.assertRegex(controls, r"min-inline-size:\s*0\s*;")

    def test_demo_has_no_submission_script_or_external_resource(self):
        for tag, fields in self.page.tags:
            self.assertNotIn(tag, {"form", "script", "iframe", "link"})
            self.assertFalse({"action", "src", "href"}.intersection(fields))
        self.assertNotRegex(self.css, r"\burl\s*\(")
