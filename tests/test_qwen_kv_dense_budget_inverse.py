# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Synthetic byte-budget accounting, without loading or running a model."""
import unittest

from scripts.estimate_qwen_kv_payload import (
    context_for_kv_budget,
    estimate_kv_payload,
)


def prefix(limit):
    return {"result": "PREFIX_OBSERVED", "stopReason": "BYTE_LIMIT", "observed": {
        "general.architecture": "qwen2",
        "qwen2.context_length": limit,
        "qwen2.block_count": 3,
        "qwen2.embedding_length": 32,
        "qwen2.attention.head_count": 4,
        "qwen2.attention.head_count_kv": 2,
        "qwen2.attention.key_length": 9,
        "qwen2.attention.value_length": 5,
    }}


class DenseBudgetInverseTest(unittest.TestCase):
    def test_exact_byte_thresholds_respect_asymmetric_element_sizes(self):
        for key_width, value_width, bytes_per_token in [(1, 4, 174), (4, 1, 246)]:
            observed = prefix(17)
            for tokens in (1, 8, 17):
                with self.subTest(key_width=key_width, value_width=value_width, tokens=tokens):
                    payload = estimate_kv_payload(observed, tokens, key_width, value_width)
                    self.assertFalse(payload["metadataComplete"])
                    self.assertEqual(payload["bytesPerToken"], bytes_per_token)
                    self.assertEqual(payload["payloadBytes"], tokens * bytes_per_token)
                    self.assertEqual(context_for_kv_budget(
                        observed, payload["payloadBytes"], key_width, value_width), tokens)
                    self.assertEqual(context_for_kv_budget(
                        observed, payload["payloadBytes"] - 1, key_width, value_width), tokens - 1)

    def test_larger_budgets_cannot_exceed_declared_or_local_limit(self):
        for reported, expected in [(17, 17), (9000, 4096)]:
            with self.subTest(reported=reported):
                observed = prefix(reported)
                for bytes_available in (246 * expected, 246 * (expected + 1), 2**63 - 1):
                    self.assertEqual(
                        context_for_kv_budget(observed, bytes_available, 4, 1), expected)


if __name__ == "__main__":
    unittest.main()
