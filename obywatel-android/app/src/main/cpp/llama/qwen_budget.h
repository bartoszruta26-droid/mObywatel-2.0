// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
#pragma once
#include <algorithm>
#include <cstdint>
#include <cstdio>
#include <cstring>

namespace qwen_budget {
// Both cache types are explicitly set to F16 in the JNI caller.
inline uint64_t cost(int layers, int heads, int kv, int embedding, int key, int value) {
    auto valid = [](int n) { return n > 0 && n <= 65536; };
    if (!valid(layers) || !valid(heads) || !valid(kv) || !valid(embedding) ||
        heads % kv || embedding % heads) return 0;
    if (!key) key = embedding / heads;
    if (!value) value = embedding / heads;
    if (!valid(key) || !valid(value)) return 0;
    return uint64_t(layers) * kv * (key + value) * 2;
}
// One active sequence. Reserve physical blocks even for a shorter logical limit.
inline int plan(int requested, int trained, uint64_t available, uint64_t reserve,
                uint64_t bytesPerToken) {
    if (!bytesPerToken || available <= reserve || requested < 128 || trained < 128) return 0;
    const auto affordable = (available - reserve) / bytesPerToken;
    const int blocks = static_cast<int>(std::min<uint64_t>(40960, affordable) / 256);
    return std::min({requested, trained, blocks * 256});
}
inline bool number(const char *& p, uint64_t & n) {
    n = 0;
    if (*p < '0' || *p > '9') return false;
    while (*p >= '0' && *p <= '9') {
        unsigned digit = *p++ - '0';
        if (n > (UINT64_MAX - digit) / 10) return false;
        n = n * 10 + digit;
    }
    return true;
}

inline bool memoryLine(const char * p, uint64_t & bytes) {
    if (std::strncmp(p, "MemAvailable:", 13)) return false;
    p += 13;
    p += std::strspn(p, " \t");
    uint64_t kib;
    if (!number(p, kib) || kib > UINT64_MAX / 1024 || !std::strspn(p, " \t")) return false;
    p += std::strspn(p, " \t");
    if (std::strcmp(p, "kB\n") && std::strcmp(p, "kB")) return false;
    bytes = kib * 1024;
    return true;
}

inline bool availableBytes(uint64_t & bytes) {
    FILE * file = std::fopen("/proc/meminfo", "r");
    if (!file) return false;
    char line[256];
    bool found = false;
    while (std::fgets(line, sizeof line, file)) {
        if (memoryLine(line, bytes)) { found = true; break; }
    }
    std::fclose(file);
    return found;
}
inline int dimension(const char * text) {
    uint64_t n;
    return number(text, n) && !*text && n > 0 && n <= 65536 ? int(n) : -1;
}

inline bool supported(const char * arch) {
    return !std::strcmp(arch, "qwen2") || !std::strcmp(arch, "qwen3");
}
// Heuristic headroom for the OS and non-KV work. Mapped weights may still fault in.
constexpr uint64_t headroom = 512ULL * 1024 * 1024;
inline int selectContext(int requested, int trained, uint64_t unit,
                         bool measured, uint64_t available) {
    if (!measured || !unit) return std::min({requested, trained, 4096});
    return plan(requested, trained, available, headroom, unit);
}
// Includes the closing marker and never spends the final half on analysis.
inline int thoughtBudget(int mode, int output) {
    return mode == 2 && output >= 32 ? output / 2 : 0;
}
// The prompt length is exact only after the model template has been tokenized.
inline int remainingOutput(size_t input, int requested, int context) {
    if (!input || requested < 1 || context < 2 || input >= size_t(context)) return 0;
    return std::min(requested, context - int(input));
}
inline bool fits(size_t input, int output, int context) {
    return input && output > 0 && output < context && input <= size_t(context - output);
}
} // namespace qwen_budget
