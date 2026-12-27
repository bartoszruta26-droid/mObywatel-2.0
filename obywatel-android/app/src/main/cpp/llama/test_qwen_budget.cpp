// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
#include "qwen_budget.h"
#include <cassert>
using namespace qwen_budget;
int main() {
    assert(remainingOutput(500, 2048, 4096) == 2048);
    assert(remainingOutput(3000, 2048, 4096) == 1096);
    assert(remainingOutput(4096, 2048, 4096) == 0);
    assert(remainingOutput(SIZE_MAX, 2048, 4096) == 0);
    assert(remainingOutput(0, 2048, 4096) == 0);
    assert(thoughtBudget(0, 512) == 0);
    assert(thoughtBudget(1, 512) == 0);
    assert(thoughtBudget(2, 31) == 0);
    assert(thoughtBudget(2, 512) == 256);
    for (int output = 32; output <= 5120; ++output) {
        const int budget = thoughtBudget(2, output);
        assert(budget > 0 && output - budget >= budget);
    }
    assert(cost(2, 2, 2, 8, 0, 0) == 64);
    assert(cost(28, 12, 2, 1536, 0, 0) == 28672);
    assert(cost(2, 4, 2, 16, 8, 4) == 96);
    assert(!cost(2, 3, 2, 8, 0, 0));
    assert(!cost(2, 0, 1, 8, 0, 0));
    assert(plan(2048, 4096, 17 + 64 * 256, 17, 64) == 256);
    assert(!plan(2048, 4096, 16 + 64 * 256, 17, 64));
    assert(plan(128, 4096, UINT64_MAX, 0, 1) == 128);
    assert(plan(4096, 1024, UINT64_MAX, 0, 1) == 1024);
    assert(!plan(2048, 4096, 1, UINT64_MAX, 64));
    uint64_t bytes;
    assert(memoryLine("MemAvailable:  12 kB\n", bytes) && bytes == 12288);
    assert(memoryLine("MemAvailable: 0 kB", bytes) && !bytes);
    assert(!memoryLine("MemFree: 12 kB", bytes));
    assert(!memoryLine("MemAvailable: 12 MB", bytes));
    assert(!memoryLine("MemAvailable: 18446744073709551616 kB", bytes));
    assert(supported("qwen2") && supported("qwen3"));
    assert(!supported("qwen3moe") && !supported("llama"));
    assert(dimension("128") == 128);
    for (auto s : {"0", "-1", "32x", "65537", ""}) assert(dimension(s) == -1);
    assert(selectContext(2048, 4096, 64, true, headroom) == 0);
    assert(selectContext(2048, 4096, 64, false, 0) == 2048);
    assert(selectContext(2048, 4096, 64, true, headroom + 65536) == 1024);
    assert(selectContext(40960, 65536, 64, true, headroom + 64ULL * 40960) == 40960);
    assert(selectContext(40960, 8192, 64, true, UINT64_MAX) == 8192);
    assert(fits(35840, 5120, 40960));
    assert(!fits(35841, 5120, 40960));
    assert(fits(192, 64, 256));
    assert(!fits(193, 64, 256));
    assert(!fits(SIZE_MAX, 1, 256));
    assert(!fits(1, 256, 256));
    for (int request : {128, 255, 256, 511, 1024, 2048, 4096}) {
        for (int capacity = 0; capacity <= 4352; ++capacity) {
            const int expected = std::min(request, (capacity / 256) * 256);
            assert(selectContext(request, 4096, 64, true,
                                 headroom + 64ULL * capacity) == expected);
        }
    }
}
