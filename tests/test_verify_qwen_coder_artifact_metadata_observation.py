# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Offline status precedence with synthetic bytes and stubbed file metadata."""
from hashlib import sha256
from pathlib import Path
import os
import sys
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import verify_qwen_coder_artifact as verifier


class MetadataObservationTests(unittest.TestCase):
    def test_read_only_digest_is_not_confirmed_after_metadata_changes(self):
        contents = b"synthetic bytes only"
        with TemporaryDirectory() as tmp:
            fixture = Path(tmp) / "fixture.gguf"
            fixture.write_bytes(contents)
            original = os.fstat
            for field in ("unchanged", "st_size", "st_mtime_ns", "st_ctime_ns"):
                with self.subTest(field=field):
                    seen = []

                    def observe(fd):
                        actual = original(fd)
                        seen.append(fd)
                        if len(seen) != 2 or field == "unchanged":
                            return actual
                        snapshot = {
                            key: getattr(actual, key)
                            for key in ("st_mode", "st_size", "st_mtime_ns", "st_ctime_ns")
                        }
                        snapshot[field] += 1
                        return SimpleNamespace(**snapshot)

                    with patch.object(verifier, "EXPECTED_SIZE", len(contents)), \
                         patch.object(verifier, "EXPECTED_SHA256", sha256(contents).hexdigest()), \
                         patch.object(verifier.os, "fstat", side_effect=observe):
                        result = verifier.verify_file(fixture)
                    self.assertEqual(result, "MATCH" if field == "unchanged" else "FILE_CHANGED")
                    self.assertEqual(len(seen), 2)
                    self.assertEqual(seen[0], seen[1])
                    self.assertEqual(fixture.read_bytes(), contents)
