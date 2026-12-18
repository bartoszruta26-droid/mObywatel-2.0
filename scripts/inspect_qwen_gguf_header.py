#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Observe the fixed little-endian GGUF header of a local regular file.

This reads at most 24 bytes. It does not validate the rest of the model,
authenticate its origin, install it, or execute inference.
"""
import argparse
import json
import os
import stat
import struct
from pathlib import Path

HEADER_SIZE = 24


def read_bounded(stream, size):
    """Allow short blocking reads without looking beyond the requested field."""
    first = stream.read(size)
    if not first or len(first) == size:
        return first
    data = bytearray(first)
    while len(data) < size:
        part = stream.read(size - len(data))
        if not part:
            break
        data.extend(part)
    return bytes(data)


def inspect_header(stream):
    raw = read_bounded(stream, HEADER_SIZE)
    if len(raw) != HEADER_SIZE:
        return {"result": "TRUNCATED_HEADER"}
    magic, version, tensors, metadata = struct.unpack("<4sIQQ", raw)
    if magic != b"GGUF":
        return {"result": "INVALID_MAGIC"}
    if version not in (2, 3):
        return {"result": "UNSUPPORTED_HEADER_VERSION"}
    return {"result": "HEADER_OBSERVED", "version": version,
            "tensorCount": tensors, "metadataCount": metadata}


def inspect_file(path):
    try:
        if not stat.S_ISREG(path.stat().st_mode):
            return {"result": "NOT_REGULAR_FILE"}
        fd = os.open(path, os.O_RDONLY | getattr(os, "O_NONBLOCK", 0) |
                     getattr(os, "O_BINARY", 0))
        with os.fdopen(fd, "rb", buffering=0) as stream:
            if not stat.S_ISREG(os.fstat(stream.fileno()).st_mode):
                return {"result": "NOT_REGULAR_FILE"}
            return inspect_header(stream)
    except OSError:
        return {"result": "IO_ERROR"}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path)
    result = inspect_file(parser.parse_args(argv).file)
    print(json.dumps({"scope": "FIXED_HEADER_ONLY", **result}, sort_keys=True))
    return 0 if result["result"] == "HEADER_OBSERVED" else 1


if __name__ == "__main__":
    raise SystemExit(main())
