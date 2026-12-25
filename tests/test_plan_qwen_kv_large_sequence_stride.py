# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify arithmetic-only planning when the combined stride exceeds 64 bits."""

import unittest

from scripts.plan_qwen_kv import plan_kv


def observed():
    return {
        "result": "PREFIX_OBSERVED",
        "stopReason": "ALL_ENTRIES",
        "observed": {
            "general.architecture": "qwen2",
            "qwen2.context_length": 4,
            "qwen2.block_count": 1,
            "qwen2.embedding_length": 2,
            "qwen2.attention.head_count": 1,
        },
    }


class LargeSequenceStrideTests(unittest.TestCase):
    def test_signed_budget_covers_a_token_only_when_all_sequences_fit(self):
        budget = (1 << 63) - 1
        for sequences, reserve, tokens, payload, remainder in (
            ((1 << 60) - 1, 7, 1, (1 << 63) - 8, 0),
            ((1 << 60) - 1, 8, 0, 0, budget - 8),
            (1 << 60, 0, 0, 0, budget),
            ((1 << 64) + 1, 0, 0, 0, budget),
        ):
            with self.subTest(sequences=sequences, reserve=reserve):
                result = plan_kv(observed(), budget, sequences=sequences,
                                 reserve_bytes=reserve, requested_tokens=2)
                self.assertEqual(result["bytesPerToken"], 8)
                self.assertEqual(result["tokensPerSequence"], tokens)
                self.assertEqual(result["payloadBytes"], payload)
                self.assertEqual(result["remainingBytes"], remainder)
                self.assertEqual(result["shortfallTokensPerSequence"], 2 - tokens)
                self.assertEqual(result["limits"], ["budget"])
                self.assertEqual(payload + reserve + remainder, budget)
