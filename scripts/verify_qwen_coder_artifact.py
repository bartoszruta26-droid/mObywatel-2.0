#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Read-only, offline verification of the pinned public Qwen Coder candidate.

A matching digest is not a trusted installation manifest or runtime receipt.
"""
import argparse
import hashlib
import json
import os
import stat
from pathlib import Path

EXPECTED_SIZE = 491400064
EXPECTED_SHA256 = "1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32"
SOURCE_REVISION = "bf1da6ca8f02b444067db175f02a14e74f49c5c0"
CHUNK_SIZE = 1024 * 1024


def verify_stream(stream, expected_size=EXPECTED_SIZE, expected_sha256=EXPECTED_SHA256):
    """Hash at most expected_size + 1 bytes; never load the model into a runtime."""
    digest = hashlib.sha256()
    remaining = expected_size
    while remaining > 0:
        data = stream.read(min(CHUNK_SIZE, remaining))
        if not data:
            return "SIZE_MISMATCH"
        digest.update(data)
        remaining -= len(data)
    if stream.read(1):
        return "SIZE_MISMATCH"
    return "MATCH" if digest.hexdigest() == expected_sha256 else "DIGEST_MISMATCH"


def verify_file(path):
    try:
        # Refuse non-regular objects before opening; avoid blocking on a FIFO.
        initial = path.stat()
        if not stat.S_ISREG(initial.st_mode):
            return "NOT_REGULAR_FILE"
        if initial.st_size != EXPECTED_SIZE:
            return "SIZE_MISMATCH"
        # On POSIX, nonblocking open also avoids hanging on a replaced FIFO.
        fd = os.open(path, os.O_RDONLY | getattr(os, "O_NONBLOCK", 0) |
                     getattr(os, "O_BINARY", 0))
        with os.fdopen(fd, "rb") as stream:
            before = os.fstat(stream.fileno())
            if not stat.S_ISREG(before.st_mode):
                return "NOT_REGULAR_FILE"
            if before.st_size != EXPECTED_SIZE:
                return "SIZE_MISMATCH"
            result = verify_stream(stream, EXPECTED_SIZE, EXPECTED_SHA256)
            after = os.fstat(stream.fileno())
            if (before.st_size, before.st_mtime_ns, before.st_ctime_ns) != (
                    after.st_size, after.st_mtime_ns, after.st_ctime_ns):
                return "FILE_CHANGED"
            return result
    except OSError:
        return "IO_ERROR"


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path, help="Local GGUF file; no download or installation")
    args = parser.parse_args(argv)
    result = verify_file(args.file)
    print(json.dumps({"result": result, "revision": SOURCE_REVISION,
                      "expectedSize": EXPECTED_SIZE, "expectedSha256": EXPECTED_SHA256,
                      "scope": "LOCAL_BYTES_ONLY"}, sort_keys=True))
    return 0 if result == "MATCH" else 1


if __name__ == "__main__":
    raise SystemExit(main())
