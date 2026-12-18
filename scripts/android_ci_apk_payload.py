# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
"""Verify re-signing preserves APK entry content and compression methods."""
import hashlib
import re
import sys
import zipfile


def _index(archive):
    result = {}
    seen = set()
    for entry in archive.infolist():
        name = entry.filename
        if name in seen:
            raise ValueError("Duplicate APK entry: " + name)
        seen.add(name)
        if re.fullmatch(r"META-INF/(?:MANIFEST\.MF|[^/]+\.(?:SF|RSA|DSA|EC)|SIG-[^/]+)", name, re.I):
            continue
        result[name] = entry
    return result


def _digest(archive, entry):
    with archive.open(entry) as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def payload(path):
    with zipfile.ZipFile(path) as archive:
        return {name: (entry.compress_type, entry.file_size, _digest(archive, entry))
                for name, entry in _index(archive).items()}


def verify(before, after):
    with zipfile.ZipFile(before) as left, zipfile.ZipFile(after) as right:
        original, signed = _index(left), _index(right)
        if "AndroidManifest.xml" not in original or "AndroidManifest.xml" not in signed:
            raise ValueError("Missing AndroidManifest.xml")
        if any(index["AndroidManifest.xml"].file_size == 0 for index in (original, signed)):
            raise ValueError("Empty AndroidManifest.xml")
        for name, entry in original.items():
            if name not in signed:
                raise ValueError(f"Removed APK entry: {name!a}")
            if entry.compress_type != signed[name].compress_type:
                raise ValueError(f"Changed APK compression: {name!a}")
            if entry.file_size != signed[name].file_size:
                raise ValueError(f"Changed APK content: {name!a}")
        for name in signed:
            if name not in original:
                raise ValueError(f"Added APK entry: {name!a}")
        for name, entry in original.items():
            if _digest(left, entry) != _digest(right, signed[name]):
                raise ValueError(f"Changed APK content: {name!a}")


if __name__ == "__main__":
    try:
        verify(sys.argv[1], sys.argv[2])
    except (ValueError, zipfile.BadZipFile) as exc:
        raise SystemExit(str(exc)) from exc
    print("APK payload unchanged (excluding signing metadata)")
