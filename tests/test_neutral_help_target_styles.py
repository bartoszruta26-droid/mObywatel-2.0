# SPDX-FileCopyrightText: 2026 bartoszruta26-droid
# SPDX-License-Identifier: CC0-1.0

"""Static coverage for independent fragment and keyboard-focus cues."""

import re
import unittest
from pathlib import Path


class NeutralHelpTargetStylesTests(unittest.TestCase):
    def test_fragment_target_and_keyboard_focus_have_distinct_cues(self):
        root = Path(__file__).resolve().parents[1]
        fixture = root / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        document = fixture.read_text(encoding="utf-8")
        style = re.search(r"<style>(.*?)</style>", document, re.S)
        self.assertIsNotNone(style)
        css = style.group(1)

        def declarations(selector):
            rule = re.search(r"(?:^|[{}])\s*" + re.escape(selector) + r"\s*\{([^{}]+)\}", css)
            self.assertIsNotNone(rule, f"Missing separate rule for {selector}")
            return rule.group(1)

        target = declarations("main :is(h1, h2):target")
        focus = declarations(":focus-visible")
        self.assertRegex(target, r"\btext-decoration:\s*underline\s*;")
        self.assertNotRegex(target, r"\boutline\s*:")
        self.assertRegex(focus, r"\boutline:\s*3px solid currentColor\s*;")
