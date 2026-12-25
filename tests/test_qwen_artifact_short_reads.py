# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import hashlib
import io
import unittest
from unittest.mock import patch

from scripts import verify_qwen_coder_artifact as verifier


class ShortReads(io.BytesIO):
    def read(self, size):
        return super().read(min(size, 2))


class ShortReadVerification(unittest.TestCase):
    def test_verification_depends_on_bytes_not_fragment_sizes(self):
        fixture = b"GGUF fictional bytes"
        digest = hashlib.sha256(fixture).hexdigest()
        for content, outcome in ((fixture, "MATCH"),
                                 (fixture[:-1], "SIZE_MISMATCH"),
                                 (fixture + b"extra", "SIZE_MISMATCH"),
                                 (b"X" + fixture[1:], "DIGEST_MISMATCH")):
            with self.subTest(outcome=outcome), patch.object(verifier, "CHUNK_SIZE", 5):
                stream = ShortReads(content)
                self.assertEqual(verifier.verify_stream(stream, len(fixture), digest), outcome)
                self.assertEqual(stream.tell(), min(len(content), len(fixture) + 1))
