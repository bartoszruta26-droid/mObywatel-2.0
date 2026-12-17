# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Test the arithmetic limit with deliberately fictitious, non-runtime dimensions."""
import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload


def synthetic_report():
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


class KvSignedPayloadBoundaryTest(unittest.TestCase):
    def test_next_token_crosses_the_signed_64_bit_payload_limit(self):
        report = synthetic_report()
        before = estimate_kv_payload(report, 4095, key_bytes=4, value_bytes=4)
        self.assertEqual(2**51, before["bytesPerToken"])
        self.assertEqual(2**63 - 2**51, before["payloadBytes"])
        self.assertEqual("DENSE_KV_PAYLOAD_ARITHMETIC_ONLY", before["scope"])
        with self.assertRaisesRegex(ValueError, "Payload outside supported arithmetic range"):
            estimate_kv_payload(report, 4096, key_bytes=4, value_bytes=4)

    def test_full_context_remains_valid_when_an_element_is_one_byte_narrower(self):
        result = estimate_kv_payload(synthetic_report(), 4096, key_bytes=4, value_bytes=3)
        self.assertEqual(4096, result["contextTokens"])
        self.assertEqual(7 * 2**48, result["bytesPerToken"])
        self.assertEqual(7 * 2**60, result["payloadBytes"])
