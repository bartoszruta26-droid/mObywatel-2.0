# SPDX-FileCopyrightText: 2026 bartoszruta26-droid
# SPDX-License-Identifier: CC0-1.0

"""Keep the extra pointer cue separate from keyboard focus and the native marker."""

import re
import unittest
from pathlib import Path


class NeutralHelpHoverTests(unittest.TestCase):
    def test_summaries_show_a_color_independent_cue_on_hover_capable_pointers(self):
        fixture = (
            Path(__file__).resolve().parents[1]
            / "docs" / "audits" / "fixtures" / "neutral-help-accordion.html"
        )
        html = fixture.read_text(encoding="utf-8")
        css = re.search(r"<style>(.*?)</style>", html, re.S).group(1)
        self.assertRegex(
            css,
            r"@media\s*\(hover:\s*hover\)\s*\{\s*summary:hover\s*\{[^}]*"
            r"text-decoration:\s*underline\b",
        )
        self.assertRegex(css, r":focus-visible\s*\{[^}]*outline:")
