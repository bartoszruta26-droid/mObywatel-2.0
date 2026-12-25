# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0
"""Check CSS/HTML isolation without asserting how a native popup paints."""

from html.parser import HTMLParser
from pathlib import Path
import re
import unittest

PAGE = (Path(__file__).resolve().parents[1] / "docs/audits/fixtures"
        / "display-preferences-native-theme-scope.html").read_text(encoding="utf-8")


class Controls(HTMLParser):
    def __init__(self):
        super().__init__()
        self.in_sample = False
        self.group = False
        self.tags = []
        self.feed(PAGE)

    def handle_starttag(self, name, attrs):
        values = dict(attrs)
        if name == "fieldset":
            self.group = True
        if name == "div" and values.get("class") == "sample":
            self.in_sample = True
        self.tags.append((name, values, self.in_sample, self.group))

    def handle_endtag(self, name):
        if name == "div":
            self.in_sample = False
        if name == "fieldset":
            self.group = False


class NativeThemeScopeTest(unittest.TestCase):
    def test_explicit_light_dark_schemes_only_target_the_local_sample(self):
        blocks = re.search(r"<style>(.*?)</style>", PAGE, re.S)[1]
        schemes = {selector.strip(): re.search(r"color-scheme:\s*([^;]+);", declarations)[1]
                   for selector, declarations in re.findall(r"([^{}]+)\{([^{}]*)\}", blocks)
                   if "color-scheme" in declarations}
        self.assertEqual(schemes, {
            ":root": "light dark",
            "#native-theme-light:checked ~ .sample": "light",
            "#native-theme-dark:checked ~ .sample": "dark",
        })
        self.assertNotIn("forced-color-adjust", blocks)
        self.assertNotIn("appearance:", blocks)

    def test_comparison_control_is_outside_the_preference_group(self):
        tags = Controls().tags
        self.assertEqual([(a["id"], sample, group) for n, a, sample, group in tags if n == "select"],
                         [("system-select", False, False), ("sample-select", True, True)])
        self.assertEqual([a["for"] for n, a, *_ in tags if n == "label" and a["for"].endswith("-select")],
                         ["system-select", "sample-select"])
        radios = [a for n, a, sample, group in tags if n == "input" and group and not sample]
        self.assertEqual([a["id"] for a in radios],
                         ["native-theme-system", "native-theme-light", "native-theme-dark"])
        self.assertTrue(all(a["name"] == "sample-theme" and a["type"] == "radio" for a in radios))
        self.assertEqual([a["id"] for a in radios if "checked" in a], ["native-theme-system"])
        self.assertFalse(any(n in {"form", "script", "iframe", "link"} or
                             {"src", "href", "action"}.intersection(a) for n, a, *_ in tags))
