# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check inclusive context limits with arithmetic-only synthetic metadata."""
import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload


def fixture(max_context):
    return {"result": "PREFIX_OBSERVED", "stopReason": "ALL_ENTRIES",
            "observed": {"general.architecture": "qwen2",
                         "qwen2.context_length": max_context,
                         "qwen2.block_count": 3,
                         "qwen2.embedding_length": 16,
                         "qwen2.attention.head_count": 4,
                         "qwen2.attention.head_count_kv": 2}}


class InclusiveContextBoundary(unittest.TestCase):
    def test_tool_cap_is_inclusive_even_when_metadata_allows_more(self):
        self.check_boundary(fixture(8192), 4096)

    def test_smaller_declared_context_is_also_inclusive(self):
        self.check_boundary(fixture(73), 73)

    def check_boundary(self, report, limit):
        out = estimate_kv_payload(report, limit, key_bytes=1, value_bytes=3)
        self.assertEqual(out["contextTokens"], limit)
        self.assertEqual(out["bytesPerToken"], 96)
        self.assertEqual(out["payloadBytes"], 96 * limit)
        with self.assertRaises(ValueError):
            estimate_kv_payload(report, limit + 1, key_bytes=1, value_bytes=3)
