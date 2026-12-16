# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Exercise a simulated local read failure on a fictional byte sequence."""

import errno
import hashlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from scripts import verify_qwen_coder_artifact as verifier


class SyntheticReadErrorTest(unittest.TestCase):
    def test_a_read_failure_is_not_a_digest_result_and_closes_the_file(self):
        payload = b"fictional local fixture"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "fixture.gguf"
            path.write_bytes(payload)
            opened = []
            original_fdopen = verifier.os.fdopen

            class FailingRead:
                def __init__(self, stream):
                    self.stream = stream
                    self.reads = 0

                def __enter__(self):
                    return self

                def __exit__(self, *_):
                    self.stream.close()

                def fileno(self):
                    return self.stream.fileno()

                def read(self, amount):
                    self.reads += 1
                    if self.reads == 2:
                        raise OSError(errno.EIO, "simulated read failure")
                    return self.stream.read(min(amount, 3))

            def open_fixture(*args, **kwargs):
                partial = FailingRead(original_fdopen(*args, **kwargs))
                opened.append(partial)
                return partial

            with patch.object(verifier, "EXPECTED_SIZE", len(payload)), \
                    patch.object(verifier, "EXPECTED_SHA256", hashlib.sha256(payload).hexdigest()):
                with patch.object(verifier.os, "fdopen", side_effect=open_fixture):
                    self.assertEqual(verifier.verify_file(path), "IO_ERROR")
                self.assertEqual(len(opened), 1)
                self.assertEqual(opened[0].reads, 2)
                self.assertTrue(opened[0].stream.closed)
                self.assertEqual(verifier.verify_file(path), "MATCH")
            self.assertEqual(path.read_bytes(), payload)
