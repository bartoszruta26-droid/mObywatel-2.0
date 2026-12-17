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

# The producer uploads exactly these four members and SHA256SUMS.
# Reject stale or unlisted files, including hidden entries and subdirectories.
shopt -s dotglob nullglob
entries=(*)
if (( ${#entries[@]} != ${#members[@]} + 1 )); then
  echo "Unexpected entry in shared APK directory." >&2
  exit 1
fi

if [[ ! ${GITHUB_SHA:-} =~ ^[0-9a-f]{40}$ ]]; then
  echo "Expected a full lowercase GitHub commit SHA." >&2
  exit 1
fi
if ! printf '%s\n' "${GITHUB_SHA:?}" | cmp -s - revision.txt; then
  echo "Shared APK revision does not match GITHUB_SHA." >&2
  exit 1
fi
# Reject malformed manifests before reading large APKs. Keep the final
# byte-for-byte comparison, including the exact order and trailing newline.
expected_bytes=0
for file in "${members[@]}"; do
  (( expected_bytes += 64 + 2 + ${#file} + 1 ))
done
if [[ $(wc -c < SHA256SUMS) -ne $expected_bytes ]]; then
  echo "Invalid shared APK checksum manifest size." >&2
  exit 1
fi
{
  for file in "${members[@]}"; do
    if ! IFS= read -r line || [[ ! ${line:0:64} =~ ^[0-9a-f]{64}$ || ${line:64} != "  $file" ]]; then
      echo "Invalid shared APK checksum record for $file." >&2
      exit 1
    fi
  done
} < SHA256SUMS
if ! sha256sum "${members[@]}" | cmp -s - SHA256SUMS; then
  echo "Shared APK checksum manifest is incomplete or does not match the files." >&2
  exit 1
fi
