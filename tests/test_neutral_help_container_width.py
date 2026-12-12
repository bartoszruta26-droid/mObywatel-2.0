# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0
"""Static guard against a fixed page width in the neutral Help fixture."""

import re
import unittest
from pathlib import Path


class NeutralHelpContainerWidthTests(unittest.TestCase):
    def test_page_body_has_a_reading_width_cap_but_no_fixed_or_minimum_width(self):
        root = Path(__file__).resolve().parents[1]
        fixture = root / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        html = fixture.read_text(encoding="utf-8")
        styles = re.findall(r"<style\b[^>]*>(.*?)</style>", html, re.S | re.I)
        css = re.sub(r"/\*.*?\*/", "", "\n".join(styles), flags=re.S)
        rules = re.findall(r"(?:^|[{}])\s*body\s*\{([^{}]*)\}", css, re.I)
        self.assertTrue(rules, "No standalone rule for the help page container")
        declarations = {}
        for rule in rules:
            for name, value in re.findall(r"([\w-]+)\s*:\s*([^;]+)", rule):
                declarations[name.lower()] = value.strip().lower()

        cap = declarations.get("max-width", declarations.get("max-inline-size", ""))
        self.assertRegex(cap, r"^[1-9]\d*(?:\.\d+)?rem$")
        for name in ("width", "inline-size", "min-width", "min-inline-size"):
            with self.subTest(property=name):
                self.assertNotIn(name, declarations)
