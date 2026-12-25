# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Token counts must be exact Python integers, not coerced preferences."""
import unittest

from scripts.plan_qwen_kv import plan_kv


class TokenCountTypeTests(unittest.TestCase):
    def setUp(self):
        self.report = {
            "result": "PREFIX_OBSERVED",
            "stopReason": "ALL_ENTRIES",
            "observed": {
                "general.architecture": "qwen2",
                "qwen2.context_length": 100,
                "qwen2.block_count": 2,
                "qwen2.embedding_length": 8,
                "qwen2.attention.head_count": 2,
            },
        }

    def assert_rejects_noninteger_counts(self, field, reason):
        for value in (True, 1.0, 1.5, "1", None, 0, -1):
            with self.subTest(field=field, value=repr(value)):
                with self.assertRaisesRegex(ValueError, reason):
                    plan_kv(self.report, 256, **{field: value})

    def test_request_count_rejects_lookalikes(self):
        self.assert_rejects_noninteger_counts("requested_tokens", "Invalid requested context")

    def test_block_count_rejects_lookalikes(self):
        self.assert_rejects_noninteger_counts("block_tokens", "Invalid KV block size")

    def test_actual_integer_values_produce_integer_token_and_byte_counts(self):
        for request, block, expected in ((1, 1, 1), (3, 2, 2), (3, 4, 0)):
            with self.subTest(request=request, block=block):
                result = plan_kv(self.report, 256, requested_tokens=request, block_tokens=block)
                self.assertIs(type(result["tokensPerSequence"]), int)
                self.assertIs(type(result["payloadBytes"]), int)
                self.assertEqual(result["tokensPerSequence"], expected)
                self.assertEqual(result["payloadBytes"], 64 * expected)
