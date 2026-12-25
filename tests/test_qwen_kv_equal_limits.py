# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify which offline limits bind when two or more ceilings are equal."""
import unittest

from scripts.plan_qwen_kv import plan_kv


def synthetic_metadata(context):
    return {"result": "PREFIX_OBSERVED", "stopReason": "ALL_ENTRIES",
            "observed": {"general.architecture": "qwen2", "qwen2.context_length": context,
                         "qwen2.block_count": 2, "qwen2.embedding_length": 8,
                         "qwen2.attention.head_count": 2}}


class QwenKvEqualLimitsTest(unittest.TestCase):
    def test_equal_ceilings_are_all_reported_before_block_rounding(self):
        for model, requested, bytes_delta, raw, expected in (
            (4096, 4096, 0, 4096, ["planner", "model", "request", "budget", "block"]),
            (4096, 4096, -1, 4095, ["budget", "block"]),
            (4095, 4096, 0, 4095, ["model", "block"]),
            (4096, 4095, 0, 4095, ["request", "block"]),
        ):
            with self.subTest(model=model, requested=requested, bytes_delta=bytes_delta):
                reserved, stride, block = 19, 3 * 64, 256 + 1
                budget = reserved + 4096 * stride + bytes_delta
                result = plan_kv(synthetic_metadata(model), budget, reserve_bytes=reserved,
                                 sequences=3, requested_tokens=requested, block_tokens=block)
                self.assertEqual(result["limits"], expected)
                tokens = raw // block * block
                self.assertEqual(result["tokensPerSequence"], tokens)
                self.assertEqual(result["shortfallTokensPerSequence"], requested - tokens)
                self.assertEqual(result["payloadBytes"], tokens * stride)
                self.assertEqual(result["remainingBytes"] + result["payloadBytes"] + reserved, budget)
