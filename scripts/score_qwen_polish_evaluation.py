#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Score manually collected synthetic replies locally; never invoke a model."""
import argparse
import hashlib
import json
import math
import os
import stat
from pathlib import Path

MAX_BYTES = 262144
EXPECTED_IDS = tuple(f"PL-{n:02d}" for n in range(1, 11))


def unique_pairs(items):
    result = {}
    for key, value in items:
        if key in result:
            raise ValueError("Duplicate JSON key")
        result[key] = value
    return result


def invalid_constant(_):
    raise ValueError("Invalid JSON constant")


def finite_number(raw):
    value = float(raw)
    if not math.isfinite(value):
        raise ValueError("Non-finite JSON number")
    return value


def read_json(path):
    if not stat.S_ISREG(path.stat().st_mode):
        raise ValueError("Expected regular file")
    fd = os.open(path, os.O_RDONLY | getattr(os, "O_NONBLOCK", 0) |
                 getattr(os, "O_BINARY", 0))
    with os.fdopen(fd, "rb") as stream:
        info = os.fstat(stream.fileno())
        if info.st_size > MAX_BYTES:
            raise ValueError("Input exceeds limit")
        if not stat.S_ISREG(info.st_mode):
            raise ValueError("Expected regular file")
        raw = stream.read(MAX_BYTES + 1)
    if len(raw) > MAX_BYTES:
        raise ValueError("Input exceeds limit")
    return json.loads(raw.decode("utf-8"), object_pairs_hook=unique_pairs,
                      parse_constant=invalid_constant, parse_float=finite_number)


def valid_text(value):
    if type(value) is not str or len(value) > 4096 or "\x00" in value:
        raise ValueError("Invalid text")
    value.encode("utf-8", errors="strict")


def fixture_fingerprint(fixtures):
    """Call only after validation; identifies the corpus, not model provenance."""
    canonical = {**fixtures, "cases": sorted(fixtures["cases"], key=lambda row: row["id"])}
    encoded = json.dumps(canonical, ensure_ascii=True, sort_keys=True,
                         separators=(",", ":"), allow_nan=False).encode("ascii")
    return hashlib.sha256(encoded).hexdigest()


def score(fixtures, results):
    if (type(fixtures) is not dict or set(fixtures) != {"schemaVersion", "scope", "cases"}
            or type(fixtures["schemaVersion"]) is not int or fixtures["schemaVersion"] != 1
            or fixtures["scope"] != "SYNTHETIC_OFFLINE_EVALUATION"):
        raise ValueError("Invalid fixtures")
    expected = {}
    if type(fixtures["cases"]) is not list or len(fixtures["cases"]) != 10:
        raise ValueError("Expected ten fixture cases")
    for row in fixtures["cases"]:
        if type(row) is not dict or set(row) != {"id", "prompt", "expected"}:
            raise ValueError("Invalid fixture row")
        key = row["id"]
        if type(key) is not str or key not in EXPECTED_IDS or key in expected:
            raise ValueError("Invalid fixture identifier")
        valid_text(row["prompt"])
        valid_text(row["expected"])
        if not row["prompt"].strip() or not row["expected"].strip():
            raise ValueError("Empty fixture")
        expected[key] = row["expected"]
    if type(results) is not list or len(results) > 10:
        raise ValueError("Invalid results")
    observations = {}
    for row in results:
        if type(row) is not dict or set(row) != {"id", "status", "text"}:
            raise ValueError("Invalid result row")
        key = row["id"]
        if type(key) is not str or key not in expected or key in observations:
            raise ValueError("Unknown or duplicate result identifier")
        status = row["status"]
        if status not in ("COMPLETE", "LIMIT", "ERROR", "CANCELLED"):
            raise ValueError("Invalid result status")
        valid_text(row["text"])
        observations[key] = ("MATCH" if row["text"].strip() == expected[key] else "MISMATCH"
                             ) if status == "COMPLETE" else status
    cases = [{"id": key, "outcome": observations.get(key, "MISSING")} for key in EXPECTED_IDS]
    counts = {name: sum(row["outcome"] == name for row in cases)
              for name in ("MATCH", "MISMATCH", "LIMIT", "ERROR", "CANCELLED", "MISSING")}
    return {"scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY", "total": 10,
            "fixtureFingerprintFormat": "SORTED_CASES_ASCII_JSON_V1",
            "fixtureSha256": fixture_fingerprint(fixtures),
            "counts": counts, "cases": cases}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixtures", type=Path)
    parser.add_argument("results", type=Path)
    args = parser.parse_args(argv)
    try:
        report = score(read_json(args.fixtures), read_json(args.results))
    except (OSError, ValueError, RecursionError):
        print(json.dumps({"scope": "SUPPLIED_SYNTHETIC_RESULTS_ONLY", "result": "INVALID_INPUT"}))
        return 2
    print(json.dumps(report, sort_keys=True))
    return 0 if report["counts"]["MATCH"] == 10 else 1


if __name__ == "__main__":
    raise SystemExit(main())
