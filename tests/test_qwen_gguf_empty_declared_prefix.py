# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""An observed header is not a guarantee of any tensor or runtime data."""
from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

from scripts import inspect_qwen_gguf_metadata as metadata


def string_bytes(value):
    return struct.pack("<Q", len(value)) + value


TRAILING = (string_bytes(b"general.architecture") + struct.pack("<I", 8)
            + string_bytes(b"qwen2") + b"fixture suffix only")


class BoundedHeader(io.BytesIO):
    def read(self, size=-1):
        if not 0 <= size <= 24 - self.tell():
            raise AssertionError("read outside the declared header")
        return super().read(size)


class EmptyDeclaredMetadataTests(unittest.TestCase):
    def test_metadata_count_zero_does_not_consume_a_plausible_trailing_entry(self):
        for version in (2, 3):
            with self.subTest(version=version):
                raw = struct.pack("<4sIQQ", b"GGUF", version, 400, 0)
                stream = BoundedHeader(raw + TRAILING)
                report = metadata.inspect_metadata(stream)
                self.assertEqual(report, {
                    "version": version, "tensorCount": 400, "metadataCount": 0,
                    "result": "PREFIX_OBSERVED", "stopReason": "ALL_ENTRIES",
                    "entriesObserved": 0, "bytesRead": 24, "observed": {},
                })
                self.assertEqual(stream.tell(), 24)
                self.assertEqual(stream.getbuffer()[stream.tell():].tobytes(), TRAILING)

    def test_unsupported_version_never_parses_entries_or_probes_memory(self):
        raw = struct.pack("<4sIQQ", b"GGUF", 99, 400, 1)
        stream = BoundedHeader(raw + TRAILING)
        self.assertEqual(metadata.inspect_metadata(stream),
                         {"result": "UNSUPPORTED_HEADER_VERSION"})
        self.assertEqual(stream.tell(), 24)
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "fixture.gguf"
            path.write_bytes(raw + TRAILING)
            output = io.StringIO()
            with patch.object(metadata, "available_memory_bytes") as memory:
                with redirect_stdout(output):
                    self.assertEqual(1, metadata.main([str(path), "--auto-kv", "0", "1"]))
                memory.assert_not_called()
            self.assertEqual(json.loads(output.getvalue()), {
                "scope": "SCALAR_METADATA_PREFIX_ONLY", "result": "UNSUPPORTED_HEADER_VERSION",
            })
