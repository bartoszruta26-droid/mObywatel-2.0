# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Use only fictitious bytes to exercise fragmented offline checksum reads."""
import hashlib
import io
import unittest
from unittest.mock import patch

from scripts import verify_qwen_coder_artifact as verifier


class FragmentedStream(io.BytesIO):
    readinto = None  # Exercise the read-only fallback, independently of readinto.
    def __init__(self, payload):
        super().__init__(payload)
        self.requests = []

    def read(self, size=-1):
        self.requests.append(size)
        return super().read(min(size, 2))


class VerifyFragmentedArtifactTest(unittest.TestCase):
    def test_nonempty_short_reads_complete_the_checksum(self):
        payload = b"GGUF synthetic payload"
        digest = hashlib.sha256(payload).hexdigest()
        for data, expected in (
            (payload, "MATCH"),
            (payload[:-1] + b"!", "DIGEST_MISMATCH"),
            (payload[:-1], "SIZE_MISMATCH"),
            (payload + b"extra", "SIZE_MISMATCH"),
        ):
            with self.subTest(expected=expected, length=len(data)):
                stream = FragmentedStream(data)
                with patch.object(verifier, "CHUNK_SIZE", 5):
                    result = verifier.verify_stream(stream, len(payload), digest)
                self.assertEqual(expected, result)
                self.assertEqual(min(len(data), len(payload) + 1), stream.tell())
                self.assertGreater(len(stream.requests), 4)
                self.assertTrue(all(1 <= size <= 5 for size in stream.requests))
