# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Compare test identities and outcomes from AGP XML and raw ADB results."""
import collections
import pathlib
import re
import sys
import xml.etree.ElementTree as ET


def gradle_results(directory):
    results = collections.Counter()
    paths = sorted(pathlib.Path(directory).rglob("TEST-*.xml"))
    if not paths:
        raise ValueError(f"No Gradle test XML in {directory}")
    for path in paths:
        root = ET.parse(path).getroot()
        for suite in root.iter():
            if suite.tag not in {"testsuite", "testsuites"}:
                continue
            declared = suite.get("tests")
            if declared is not None:
                if not re.fullmatch(r"[0-9]+", declared):
                    raise ValueError("Invalid Gradle suite test count")
                if int(declared) != sum(1 for _ in suite.iter("testcase")):
                    raise ValueError("Gradle suite test count mismatch")
            for attribute, element in (("failures", "failure"), ("errors", "error"),
                                       ("skipped", "skipped")):
                declared_outcome = suite.get(attribute)
                if declared_outcome is None:
                    continue
                if not re.fullmatch(r"[0-9]+", declared_outcome):
                    raise ValueError(f"Invalid Gradle suite {attribute} count")
                actual = sum(case.find(element) is not None for case in suite.iter("testcase"))
                if int(declared_outcome) != actual:
                    raise ValueError(f"Gradle suite {attribute} count mismatch")
        for case in root.iter("testcase"):
            name = (case.get("classname"), case.get("name"))
            if not all(name):
                raise ValueError("Missing test identity in Gradle XML")
            outcome = "fail" if case.find("failure") is not None or case.find("error") is not None else "skip" if case.find("skipped") is not None else "pass"
            results[(*name, outcome)] += 1
    if not results:
        raise ValueError("Empty Gradle test result")
    return results


def adb_results(output):
    results = collections.Counter()
    fields = {}
    outcomes = {"0": "pass", "-1": "fail", "-2": "fail", "-3": "skip", "-4": "skip"}
    final = []
    active = None
    for line in output.splitlines():
        status = re.fullmatch(r"INSTRUMENTATION_STATUS: (class|test)=(.*)", line)
        if status:
            if final:
                raise ValueError("ADB test identity after completion")
            fields[status[1]] = status[2].strip()
        code = re.fullmatch(r"INSTRUMENTATION_STATUS_CODE:\s*(-?\d+)\s*", line)
        if code:
            if final:
                raise ValueError("ADB status after completion")
            identity = (fields.get("class"), fields.get("test"))
            if code[1] in outcomes:
                if not fields.get("class") or not fields.get("test"):
                    raise ValueError("Terminal ADB status missing test identity")
                if active is not None and active != identity:
                    raise ValueError("ADB terminal status does not match started test")
                results[(*identity, outcomes[code[1]])] += 1
                active = None
            elif code[1] == "1":
                if not all(identity) or active is not None:
                    raise ValueError("Invalid or overlapping ADB test start")
                active = identity
            else:
                raise ValueError("Unknown instrumentation status " + code[1])
            fields = {}
        completion = re.fullmatch(r"INSTRUMENTATION_CODE:\s*(-?\d+)\s*", line)
        if completion:
            if active is not None or fields:
                raise ValueError("Unfinished ADB test at completion")
            final.append(completion[1])
    if final != ["-1"] or not results:
        raise ValueError("Incomplete or empty ADB run")
    return results


def compare(gradle, adb):
    def counts(results):
        return {outcome: sum(n for (_, _, state), n in results.items() if state == outcome)
                for outcome in ("pass", "skip", "fail")}
    print("Gradle:", counts(gradle), "total:", sum(gradle.values()))
    print("ADB:", counts(adb), "total:", sum(adb.values()))
    if gradle != adb:
        print("Only in Gradle:", (gradle - adb).most_common(10))
        print("Only in ADB:", (adb - gradle).most_common(10))
        raise ValueError("Test identity or outcome mismatch")
    if any(state == "fail" for (_, _, state) in gradle):
        raise ValueError("Matching test runs contain failures")
    print("Exact test identities, outcomes and counts match")


if __name__ == "__main__":
    try:
        compare(gradle_results(sys.argv[1]), adb_results(pathlib.Path(sys.argv[2]).read_text(encoding="utf-8")))
    except (ValueError, OSError, ET.ParseError) as exc:
        print(str(exc), file=sys.stderr)
        sys.exit(1)
