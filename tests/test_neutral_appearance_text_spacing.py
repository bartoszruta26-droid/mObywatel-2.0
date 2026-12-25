# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
"""Source checks for the self-contained text-spacing comparison."""

import re
import unittest
from pathlib import Path

FIXTURE = Path(__file__).resolve().parents[1] / "docs/audits/fixtures/display-preferences-text-spacing.html"
RULE = r"#spacing-choice:checked\s*~\s*#spacing-sample"


def spacing_targets(css):
    return [s.strip() for s, body in re.findall(r"([^{}]+)\{([^{}]*)\}", css)
            if "#spacing-choice" in s or "#spacing-choice" in body]


class TextSpacingFixtureTest(unittest.TestCase):
    def setUp(self):
        self.html = FIXTURE.read_text(encoding="utf-8")
        self.css = re.search(r"<style>(.*?)</style>", self.html, re.S).group(1)

    def test_only_the_sample_changes_and_all_four_overrides_are_present(self):
        self.assertRegex(self.css, r"#spacing-sample, #spacing-reference\s*\{[^}]*max-inline-size:")
        self.assertEqual(spacing_targets(self.css), [
            "#spacing-choice:checked ~ #spacing-sample",
            "#spacing-choice:checked ~ #spacing-sample p",
        ])
        for name, value in (("line-height", "1.5"), ("letter-spacing", "0.12em"),
                            ("word-spacing", "0.16em")):
            self.assertRegex(self.css, RULE + r"\s*\{[^}]*" + re.escape(f"{name}: {value};"))
        self.assertRegex(self.css, RULE + r"\s+p\s*\{\s*margin-block-end: 2em;\s*\}")
        self.assertNotRegex(self.css, r"(?<![\w-])(?:height|max-height|block-size|max-block-size)\s*:")
        self.assertNotRegex(self.css, r"overflow\s*:\s*(?:hidden|clip)")

    def test_control_defaults_off_and_comparison_uses_identical_text(self):
        self.assertIn('<input type="checkbox" id="spacing-choice">', self.html)
        self.assertIn('<label for="spacing-choice">', self.html)
        self.assertNotIn("<script", self.html.lower())
        sample = re.search(r'<section id="spacing-sample"[^>]*>(.*?)</section>', self.html, re.S)
        reference = re.search(r'<section id="spacing-reference"[^>]*>(.*?)</section>', self.html, re.S)
        self.assertEqual(re.findall(r"<p>(.*?)</p>", sample.group(1)),
                         re.findall(r"<p>(.*?)</p>", reference.group(1)))
        self.assertEqual(len(re.findall(r"<p>", sample.group(1))), 2)
