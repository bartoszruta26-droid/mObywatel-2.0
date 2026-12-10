# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: CC0-1.0
"""Offline regression checks for the pinned llama.cpp source download policy."""
import re
import unittest
from pathlib import Path


class LlamaDownloadPolicyTest(unittest.TestCase):
    def test_pinned_archive_has_a_fallback_and_integrity_check(self):
        root = Path(__file__).resolve().parents[1]
        text = (root / "obywatel-android/app/src/main/cpp/llama/CMakeLists.txt").read_text(encoding="utf-8")
        block = re.search(r"FetchContent_Declare\(llama\s+(.*?)\)", text, re.S).group(1)
        commit = "1579b02545274244eb159d204218d8dfab37baf0"
        urls = re.findall(r"https://[^\s]+", block)
        self.assertEqual(urls, [
            f"https://github.com/ggml-org/llama.cpp/archive/{commit}.tar.gz",
            f"https://codeload.github.com/ggml-org/llama.cpp/tar.gz/{commit}",
        ])
        self.assertIn("URL_HASH SHA256=4dbb399c78926173db017bf6305c2293193d6701def327ecb886790ec8016862", block)
        self.assertIn("TLS_VERIFY TRUE", block)
        self.assertRegex(block, r"\bTIMEOUT 120\b")
        self.assertRegex(block, r"\bINACTIVITY_TIMEOUT 30\b")


if __name__ == "__main__":
    unittest.main()
