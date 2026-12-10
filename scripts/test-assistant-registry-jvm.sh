#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
# SPDX-License-Identifier: EUPL-1.2
# Isolated domain/JVM smoke tests; no Gradle, Android SDK, network or emulator.
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "$script_dir/.." && pwd)"
test_support="$script_dir/assistant-registry-jvm"

for executable in kotlinc kotlin; do
    if ! command -v "$executable" >/dev/null 2>&1; then
        echo "Missing $executable; install Kotlin/JVM or make it available in PATH." >&2
        exit 2
    fi
done

kotlin_bin_dir="$(dirname "$(command -v kotlinc)")"
coroutines_jar="${KOTLINX_COROUTINES_JAR:-$kotlin_bin_dir/../lib/kotlinx-coroutines-core-jvm.jar}"
if [[ ! -f "$coroutines_jar" ]]; then
    echo "Missing kotlinx-coroutines-core-jvm.jar: $coroutines_jar (set KOTLINX_COROUTINES_JAR)." >&2
    exit 2
fi

main_dir="$repo_root/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain"
test_dir="$repo_root/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/domain"
sources=(
    "$main_dir/LlmProvider.kt"
    "$main_dir/AssistantToolSessionLease.kt"
    "$main_dir/AssistantToolRegistry.kt"
    "$test_dir/AssistantToolRegistryTest.kt"
    "$test_dir/AssistantToolSessionLeaseTest.kt"
    "$test_dir/AssistantToolSessionRevocationTest.kt"
    "$test_dir/AssistantToolAuthorizationBoundaryTest.kt"
    "$test_dir/AssistantToolAsyncAuthorizationTest.kt"
    "$test_support/JUnitLite.kt"
    "$test_support/RegistrySmokeRunner.kt"
)
for source in "${sources[@]}"; do
    if [[ ! -f "$source" ]]; then
        echo "Missing required source: $source" >&2
        exit 2
    fi
done

tmp_dir="$(mktemp -d)"
trap 'rm -rf "$tmp_dir"' EXIT
kotlinc "${sources[@]}" -cp "$coroutines_jar" -d "$tmp_dir/registry-smoke.jar"
kotlin -cp "$tmp_dir/registry-smoke.jar:$coroutines_jar" RegistrySmokeRunnerKt
