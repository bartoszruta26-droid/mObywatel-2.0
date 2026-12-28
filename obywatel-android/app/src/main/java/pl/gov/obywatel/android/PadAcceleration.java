// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

// Conservative starting limits for shared RAM, not device benchmark results.
final class PadAcceleration {
    private PadAcceleration() {}

    static int layers(long available, long threshold, long weights, int thermal, boolean low) {
        if (low || thermal >= 3 || weights <= 0 || available <= threshold) return 0;
        long spare = available - threshold - weights;
        if (spare < 768_000_000L) return 0;
        if (thermal < 0 || thermal >= 2 || spare < 1_300_000_000L) return 2;
        return spare >= 2_000_000_000L && thermal == 0 ? 8 : 4;
    }

    static boolean allowVoice(long available, long threshold, long minimum, int thermal) {
        return thermal >= 0 && thermal < 3 && available - threshold > minimum + 384_000_000L;
    }
}
