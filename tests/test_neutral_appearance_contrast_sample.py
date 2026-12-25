# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0

from html.parser import HTMLParser
from pathlib import Path
import re
import unittest

PAGE = (Path(__file__).resolve().parents[1] / "docs" / "audits" / "fixtures"
        / "display-preferences-contrast-sample.html").read_text(encoding="utf-8")


class Tags(HTMLParser):
    def __init__(self):
        super().__init__()
        self.tags = []

    def handle_starttag(self, name, attrs):
        self.tags.append((name, dict(attrs)))


def luminance(rgb):
    levels = (int(rgb[i:i+2], 16) / 255 for i in (0, 2, 4))
    channels = [v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in levels]
    return sum(v * w for v, w in zip(channels, (.2126, .7152, .0722), strict=True))


def contrast(a, b):
    low, high = sorted((luminance(a), luminance(b)))
    return (high + .05) / (low + .05)


class ContrastSampleTests(unittest.TestCase):
    def test_stronger_text_contrast_in_both_palettes_without_changing_background(self):
        palettes = re.findall(r"--paper: #([0-9a-f]{6}); --ink: #[0-9a-f]{6}; "
                              r"--muted: #([0-9a-f]{6}); --strong: #([0-9a-f]{6});", PAGE)
        self.assertEqual(len(palettes), 2)
        for paper, muted, strong in palettes:
            self.assertGreater(contrast(strong, paper), contrast(muted, paper))
            self.assertGreaterEqual(contrast(muted, paper), 4.5)

    def test_color_overrides_are_local_and_forced_colors_are_separate(self):
        self.assertIn("@media (prefers-contrast: more) and (forced-colors: none)", PAGE)
        self.assertIn(".sample p { color: var(--strong); }", PAGE)
        self.assertIn(".sample { border-width: 2px; }", PAGE)
        self.assertIn("@media (forced-colors: active)", PAGE)
        self.assertIn(".sample, .sample p { color: CanvasText; background: Canvas; }", PAGE)
        self.assertNotIn("forced-color-adjust: none", PAGE)
        self.assertNotRegex(PAGE, r"transition|animation|!important")

    def test_local_native_controls_are_independent_of_color_override(self):
        parser = Tags()
        parser.feed(PAGE)
        radios = [a for tag, a in parser.tags if tag == "input"]
        self.assertEqual([a.get("id") for a in radios], ["contrast-light", "contrast-dark"])
        self.assertTrue(all(a.get("type") == "radio" and a.get("name") == "sample-theme" for a in radios))
        self.assertEqual([a.get("id") for a in radios if "checked" in a], ["contrast-light"])
        labels = [a.get("for") for tag, a in parser.tags if tag == "label"]
        self.assertEqual(labels, ["contrast-light", "contrast-dark"])
        self.assertFalse(any(tag in {"script", "link", "iframe", "form"}
                             or any(k in a for k in ("src", "href", "action")) for tag, a in parser.tags))
