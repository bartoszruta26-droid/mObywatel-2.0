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
        self.fragment_navigation_overrides = []
        self.runtime_dependencies = []
        self.styles = []
        self.in_style = False

    def handle_starttag(self, tag, attrs):
        self.in_style = tag == "style"
        attributes = dict(attrs)
        if tag == "base" and "target" in attributes:
            self.fragment_navigation_overrides.append("base target")
        if tag == "a" and (attributes.get("href") or "").startswith("#"):
            if "target" in attributes or "download" in attributes:
                self.fragment_navigation_overrides.append(attributes["href"])
        if tag == "script":
            self.runtime_dependencies.append("script element")
        if tag == "meta" and (attributes.get("http-equiv") or "").strip().lower() == "refresh":
            self.runtime_dependencies.append("automatic refresh")
        for key, value in attrs:
            if key.startswith("on"):
                self.runtime_dependencies.append(f"{tag} {key}")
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

    def test_fixture_does_not_script_or_automatically_reload_its_state(self):
        fixture = (
            Path(__file__).resolve().parents[1]
            / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        )
        parsed = ResourceReferences()
        parsed.feed(fixture.read_text(encoding="utf-8"))
        parsed.close()
        self.assertEqual(
            parsed.runtime_dependencies, [],
            "Topic state must use native HTML, without scripts, event handlers, or automatic reload.",
        )

    def test_fragment_links_do_not_override_same_page_navigation(self):
        fixture = (
            Path(__file__).resolve().parents[1]
            / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        )
        parsed = ResourceReferences()
        parsed.feed(fixture.read_text(encoding="utf-8"))
        parsed.close()
        self.assertEqual(
            parsed.fragment_navigation_overrides, [],
            "Fragment links must not open another context or download the document.",
        )
