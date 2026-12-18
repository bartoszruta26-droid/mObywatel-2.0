# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Keep checks of exact offline bytes separate from GGUF prefix inspection."""
import hashlib
import io
import unittest

from scripts.estimate_qwen_kv_payload import estimate_kv_payload
from scripts.inspect_qwen_gguf_metadata import inspect_metadata
from scripts.verify_qwen_coder_artifact import verify_stream
from test_qwen_gguf_kv_integration import fixture


class QwenOfflineEvidenceSeparationTest(unittest.TestCase):
    def test_matching_prefix_does_not_override_a_digest_mismatch(self):
        prefix = fixture(explicit=False)
        original = prefix + b"synthetic suffix A"
        changed = prefix + b"synthetic suffix B"
        expected_sha256 = hashlib.sha256(original).hexdigest()
        reports = []
        for data, status in ((original, "MATCH"), (changed, "DIGEST_MISMATCH")):
            stream = io.BytesIO(data)
            report = inspect_metadata(stream)
            self.assertEqual(len(prefix), stream.tell())
            self.assertEqual(24 * 1024**2, estimate_kv_payload(
                report, 2048)["payloadBytes"])
            reports.append(report)
            with self.subTest(status=status):
                self.assertEqual(status, verify_stream(
                    io.BytesIO(data), len(original), expected_sha256))
        self.assertEqual(reports[0], reports[1])

    def test_matching_bytes_alone_do_not_make_a_gguf_file(self):
        data = b"not a GGUF model; synthetic fixture only"
        exact_digest = hashlib.sha256(data).hexdigest()
        self.assertEqual("MATCH", verify_stream(
            io.BytesIO(data), len(data), exact_digest))
        report = inspect_metadata(io.BytesIO(data))
        self.assertEqual({"result": "INVALID_MAGIC"}, report)
        with self.assertRaises(ValueError):
            estimate_kv_payload(report, 2048)


if __name__ == "__main__":
    unittest.main()
