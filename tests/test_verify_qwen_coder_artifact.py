# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
import hashlib
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

from scripts import verify_qwen_coder_artifact as verifier


class VerifyQwenCoderArtifactTest(unittest.TestCase):
    def setUp(self):
        self.payload = b"GGUF synthetic bytes"
        self.digest = hashlib.sha256(self.payload).hexdigest()

    def test_exact_stream_and_mismatch(self):
        for payload, expected in (
                (self.payload, "MATCH"),
                (self.payload[:-1], "SIZE_MISMATCH"),
                (self.payload + b"x", "SIZE_MISMATCH"),
                (b"x" + self.payload[1:], "DIGEST_MISMATCH")):
            with self.subTest(expected=expected):
                self.assertEqual(expected, verifier.verify_stream(
                    io.BytesIO(payload), len(self.payload), self.digest))

    def test_stream_reads_are_bounded(self):
        with patch.object(verifier, "CHUNK_SIZE", 3):
            stream = io.BytesIO(self.payload + b"extra")
            self.assertEqual("SIZE_MISMATCH", verifier.verify_stream(
                stream, len(self.payload), self.digest))
            self.assertEqual(len(self.payload) + 1, stream.tell())

    def test_file_size_and_nonregular_checks(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            artifact = root / "synthetic.gguf"
            artifact.write_bytes(self.payload)
            self.assertEqual("SIZE_MISMATCH", verifier.verify_file(artifact))
            self.assertEqual("NOT_REGULAR_FILE", verifier.verify_file(root))
            self.assertEqual("IO_ERROR", verifier.verify_file(root / "absent"))

    def test_cli_reports_fixed_scope_without_path(self):
        with tempfile.TemporaryDirectory() as directory:
            artifact = Path(directory) / "synthetic.gguf"
            artifact.write_bytes(self.payload)
            output = io.StringIO()
            with redirect_stdout(output):
                self.assertEqual(1, verifier.main([str(artifact)]))
            receipt = json.loads(output.getvalue())
            self.assertEqual("LOCAL_BYTES_ONLY", receipt["scope"])
            self.assertEqual("SIZE_MISMATCH", receipt["result"])
            self.assertNotIn(str(artifact), output.getvalue())

    def test_regular_file_match_and_digest_mismatch(self):
        with tempfile.TemporaryDirectory() as directory:
            artifact = Path(directory) / "fixture.gguf"
            with patch.object(verifier, "EXPECTED_SIZE", len(self.payload)), \
                    patch.object(verifier, "EXPECTED_SHA256", self.digest):
                artifact.write_bytes(self.payload)
                self.assertEqual("MATCH", verifier.verify_file(artifact))
                output = io.StringIO()
                with redirect_stdout(output):
                    self.assertEqual(0, verifier.main([str(artifact)]))
                self.assertEqual("MATCH", json.loads(output.getvalue())["result"])
                self.assertEqual(self.payload, artifact.read_bytes())
                artifact.write_bytes(b"x" + self.payload[1:])
                self.assertEqual("DIGEST_MISMATCH", verifier.verify_file(artifact))


if __name__ == "__main__":
    unittest.main()
