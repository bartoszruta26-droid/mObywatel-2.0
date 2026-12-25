#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Observe bounded scalar Qwen2 metadata before the first GGUF array."""
import argparse
import codecs
import json
import os
import re
import stat
import struct
from pathlib import Path

if __package__:
    from .estimate_qwen_kv_payload import context_for_kv_budget, estimate_kv_payload
    from .inspect_qwen_gguf_header import HEADER_SIZE, inspect_header, read_bounded
else:
    from estimate_qwen_kv_payload import context_for_kv_budget, estimate_kv_payload
    from inspect_qwen_gguf_header import HEADER_SIZE, inspect_header, read_bounded

MAX_BYTES = 2 * 1024 * 1024
MAX_ENTRIES = 4096
MAX_KEY_BYTES = 4096
MAX_STRING_BYTES = 256 * 1024
WIDTHS = {0: 1, 1: 1, 2: 2, 3: 2, 4: 4, 5: 4, 6: 4, 7: 1,
          10: 8, 11: 8, 12: 8}
NUMERIC_KEYS = frozenset({
    "qwen2.context_length", "qwen2.embedding_length", "qwen2.block_count",
    "qwen2.attention.head_count", "qwen2.attention.head_count_kv",
    "qwen2.attention.key_length", "qwen2.attention.value_length",
})


class PrefixLimit(Exception):
    pass


class Reader:
    def __init__(self, stream):
        self.stream = stream
        self.consumed = HEADER_SIZE

    def read(self, size):
        if size > MAX_BYTES - self.consumed:
            raise PrefixLimit("BYTE_LIMIT")
        raw = read_bounded(self.stream, size)
        self.consumed += len(raw)
        if len(raw) != size:
            raise ValueError("Truncated metadata")
        return raw

    def number(self, fmt):
        return struct.unpack(fmt, self.read(struct.calcsize(fmt)))[0]

    def string(self, limit, reason, *, retain=True, architecture=False):
        size = self.number("<Q")
        if size > limit:
            raise PrefixLimit(reason)
        if not retain or (architecture and size != len(b"qwen2")):
            # Validate unreported text without materializing the entire value.
            if size > MAX_BYTES - self.consumed:
                raise PrefixLimit("BYTE_LIMIT")
            decoder = codecs.getincrementaldecoder("utf-8")()
            while size:
                chunk = min(size, 8192)
                size -= chunk
                decoder.decode(self.read(chunk), final=size == 0)
            return None
        return self.read(size).decode("utf-8", errors="strict")


def inspect_metadata(stream):
    header = inspect_header(stream)
    if header["result"] != "HEADER_OBSERVED":
        return header
    reader = Reader(stream)
    seen = set()
    observed = {}
    stop = "ALL_ENTRIES"
    try:
        for _ in range(min(header["metadataCount"], MAX_ENTRIES)):
            key = reader.string(MAX_KEY_BYTES, "KEY_LIMIT")
            if not re.fullmatch(r"[a-z0-9_]+(?:\.[a-z0-9_]+)*", key) or key in seen:
                raise ValueError("Invalid metadata key")
            kind = reader.number("<I")
            if key == "general.architecture" and kind != 8:
                raise ValueError("Unexpected architecture type")
            if key in NUMERIC_KEYS and kind not in (4, 10):
                raise ValueError("Unexpected numeric type")
            if kind == 9:
                raise PrefixLimit("ARRAY_NOT_READ")
            if kind == 8:
                value = reader.string(MAX_STRING_BYTES, "STRING_LIMIT",
                                      retain=key == "general.architecture",
                                      architecture=key == "general.architecture")
            elif kind in WIDTHS:
                value = reader.read(WIDTHS[kind])
                if kind == 7 and value not in (b"\x00", b"\x01"):
                    raise ValueError("Invalid boolean")
            else:
                raise ValueError("Unknown metadata type")
            if key == "general.architecture":
                observed[key] = "qwen2" if value == "qwen2" else "OTHER"
            elif key in NUMERIC_KEYS:
                numeric = int.from_bytes(value, "little")
                if numeric == 0:
                    raise ValueError("Zero dimension")
                observed[key] = numeric
            seen.add(key)
        if header["metadataCount"] > MAX_ENTRIES:
            stop = "ENTRY_LIMIT"
    except PrefixLimit as limit:
        stop = str(limit)
    except ValueError:
        return {"result": "INVALID_OR_TRUNCATED_METADATA"}
    return {**header, "result": "PREFIX_OBSERVED", "stopReason": stop,
            "entriesObserved": len(seen), "bytesRead": reader.consumed,
            "observed": observed}


def inspect_file(path):
    try:
        if not stat.S_ISREG(path.stat().st_mode):
            return {"result": "NOT_REGULAR_FILE"}
        fd = os.open(path, os.O_RDONLY | getattr(os, "O_NONBLOCK", 0) |
                     getattr(os, "O_BINARY", 0))
        with os.fdopen(fd, "rb", buffering=0) as stream:
            if not stat.S_ISREG(os.fstat(stream.fileno()).st_mode):
                return {"result": "NOT_REGULAR_FILE"}
            return inspect_metadata(stream)
    except OSError:
        return {"result": "IO_ERROR"}


def available_memory_bytes(path=Path("/proc/meminfo")):
    available = None
    with path.open(encoding="ascii") as info:
        for line in info:
            match = re.fullmatch(r"MemAvailable:\s+([0-9]+) kB\s*", line)
            if match:
                if available is not None:
                    raise ValueError("Duplicate MemAvailable")
                available = int(match[1]) * 1024
                if available > 2**63 - 1:
                    raise ValueError("MemAvailable exceeds supported byte range")
    if available is None:
        raise ValueError("Missing MemAvailable")
    return available


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path)
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--auto-kv", nargs=2, type=int, metavar=("RESERVE_BYTES", "WORKING_SET_BYTES"),
                       help="Estimate KV from Linux MemAvailable minus system reserve and model working set")
    group.add_argument("--kv-budget-bytes", type=int,
                        help="Estimate context for dense KV alone (2 bytes per element, up to 4096 tokens)")
    parser.add_argument("--kv-widths", type=int, nargs=2, metavar=("KEY_BYTES", "VALUE_BYTES"),
                        help="Bytes per dense key and value element (1 to 4, default 2 2)")
    args = parser.parse_args(argv)
    if args.kv_widths and args.auto_kv is None and args.kv_budget_bytes is None:
        parser.error("--kv-widths requires --auto-kv or --kv-budget-bytes")
    key_width, value_width = args.kv_widths or (2, 2)
    result = inspect_file(args.file)
    if args.auto_kv is not None and result["result"] == "PREFIX_OBSERVED":
        reserve, fixed = args.auto_kv
        try:
            if not 0 <= reserve <= 2**63 - 1 or not 1 <= fixed <= 2**63 - 1:
                raise ValueError
            available = available_memory_bytes()
            args.kv_budget_bytes = max(0, available - reserve - fixed)
            result["memoryPlan"] = {"availableBytes": available, "reserveBytes": reserve,
                                    "workingSetBytes": fixed,
                                    "shortfallBytes": max(0, reserve + fixed - available)}
        except (OSError, ValueError):
            result["kvBudgetError"] = "Invalid memory inputs or unavailable MemAvailable"
    if args.kv_budget_bytes is not None and result["result"] == "PREFIX_OBSERVED":
        try:
            tokens = context_for_kv_budget(result, args.kv_budget_bytes, key_width, value_width)
        except ValueError as exc:
            result["kvBudgetError"] = str(exc)
        else:
            result["kvBudget"] = {"scope": "DENSE_KV_ONLY", "budgetBytes": args.kv_budget_bytes,
                                  "maxContextTokens": tokens, "keyElementBytes": key_width,
                                  "valueElementBytes": value_width}
            unit = estimate_kv_payload(result, 1, key_width, value_width)
            result["kvBudget"]["bytesPerToken"] = unit["bytesPerToken"]
            result["kvBudget"]["payloadBytes"] = tokens * unit["bytesPerToken"]
            result["kvBudget"]["unusedBytes"] = (
                args.kv_budget_bytes - result["kvBudget"]["payloadBytes"])
            if key_width == value_width:
                result["kvBudget"]["elementBytes"] = key_width
    print(json.dumps({"scope": "SCALAR_METADATA_PREFIX_ONLY", **result}, sort_keys=True))
    return 0 if result["result"] == "PREFIX_OBSERVED" and "kvBudgetError" not in result else 1


if __name__ == "__main__":
    raise SystemExit(main())
