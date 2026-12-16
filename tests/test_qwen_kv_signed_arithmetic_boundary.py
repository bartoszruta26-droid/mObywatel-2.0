# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Check a synthetic arithmetic limit without allocating any cache."""

import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload


def edge_fixture():
    return {
        "result": "PREFIX_OBSERVED",
        "stopReason": "ALL_ENTRIES",
        "observed": {
            "general.architecture": "qwen2",
            "qwen2.context_length": 4096,
            "qwen2.block_count": 65536,
            "qwen2.embedding_length": 65536,
            "qwen2.attention.head_count": 65536,
            "qwen2.attention.head_count_kv": 65536,
            "qwen2.attention.key_length": 65536,
            "qwen2.attention.value_length": 65536,
        },
    }


class SignedPayloadBoundary(unittest.TestCase):
    def test_individually_valid_dimensions_can_exceed_the_signed_payload_range(self):
        with self.assertRaisesRegex(ValueError, "Payload outside supported arithmetic range"):
            estimate_kv_payload(edge_fixture(), 4096, key_bytes=4, value_bytes=4)

    def test_one_less_token_below_the_limit_retains_an_exact_integer(self):
        result = estimate_kv_payload(edge_fixture(), 4095, key_bytes=4, value_bytes=4)
        self.assertEqual(result["scope"], "DENSE_KV_PAYLOAD_ARITHMETIC_ONLY")
        self.assertEqual(result["bytesPerToken"], 1 << 51)
        self.assertEqual(result["payloadBytes"], (1 << 63) - (1 << 51))
        self.assertIs(type(result["payloadBytes"]), int)
