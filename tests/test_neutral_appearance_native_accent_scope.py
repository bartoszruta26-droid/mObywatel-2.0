# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Static contract for an offline, neutral native-control accent sample."""
from pathlib import Path
import re
import unittest

SOURCE = (Path(__file__).resolve().parents[1] /
          "docs/audits/fixtures/display-preferences-native-accent-scope.html")


class NativeAccentScopeTests(unittest.TestCase):
    def setUp(self):
        self.html = SOURCE.read_text(encoding="utf-8")
        self.css = re.search(r"<style>(.*?)</style>", self.html, re.S)[1]
        self.styles, self.forced = self.css.split("@media (forced-colors: active)", 1)

    def test_native_default_and_local_choices(self):
        self.assertIn('id="accent-system" checked', self.html)
        self.assertEqual(len(re.findall(r'type="radio" name="accent"', self.html)), 3)
        rules = re.findall(r"([^{}]+)\{([^{}]*accent-color[^{}]*)\}", self.styles)
        self.assertEqual([selector.strip() for selector, _ in rules], [
            ".sample", ".demo:has(#accent-blue:checked) .sample",
            ".demo:has(#accent-plum:checked) .sample",
        ])
        self.assertRegex(rules[0][1], r"accent-color:\s*auto\b")
        self.assertEqual(len(set(re.findall(r"accent-color:\s*(#[\da-f]{6})", self.styles))), 2)

    def test_forced_colors_use_system_accent_and_native_reference(self):
        self.assertRegex(self.forced, r"accent-color:\s*auto")
        for selector in (".demo .sample", ".demo:has(#accent-blue:checked) .sample",
                         ".demo:has(#accent-plum:checked) .sample"):
            self.assertIn(selector, self.forced)
        sample, reference = self.html.split("</section>", 1)
        self.assertIn('<input type="checkbox" checked>', sample)
        self.assertIn('<input type="checkbox" checked>', reference)
        self.assertNotRegex(self.html, r"forced-color-adjust\s*:\s*none|<script|https?://|localStorage")


if __name__ == "__main__":
    unittest.main()
