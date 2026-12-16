#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
set -euo pipefail
cd -- "${1:?Expected the shared APK directory}"

# Match the producer's fixed order in android-gui.yml. Checking only the
# entries listed by the download would accept an omitted APK checksum.
members=(app-debug.apk app-test.apk pades-test.apk revision.txt)
for file in "${members[@]}" SHA256SUMS; do
  if [[ ! -f "$file" || ! -s "$file" || -L "$file" ]]; then
    echo "Missing, empty or invalid shared APK set member: $file" >&2
    exit 1
  fi
done

if ! printf '%s\n' "${GITHUB_SHA:?}" | cmp -s - revision.txt; then
  echo "Shared APK revision does not match GITHUB_SHA." >&2
  exit 1
fi
if ! sha256sum "${members[@]}" | cmp -s - SHA256SUMS; then
  echo "Shared APK checksum manifest is incomplete or does not match the files." >&2
  exit 1
fi
