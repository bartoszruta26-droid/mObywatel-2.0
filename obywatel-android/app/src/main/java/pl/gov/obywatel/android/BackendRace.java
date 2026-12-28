// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

// Two runs in opposite order. Incomplete pairs, timeouts and fallback never win.
final class BackendRace {
    private static final Pattern PROVIDER = Pattern.compile("\"provider\"\\s*:\\s*\"QNNExecutionProvider\"");
    static boolean qnnEvent(String line) { return PROVIDER.matcher(line).find(); }

    private final Map<String, Long> first = new LinkedHashMap<>();
    private final Map<String, Long> total = new LinkedHashMap<>();
    void record(String name, long nanos) {
        if (nanos <= 0) throw new IllegalArgumentException();
        Long previous = first.putIfAbsent(name, nanos);
        if (previous != null) total.put(name, Math.addExact(previous, nanos));
    }
    String winner() {
        String best = null;
        for (String id : first.keySet()) {
            if (total.containsKey(id) && (best == null || total.get(id) < total.get(best))) best = id;
        }
        return best;
    }
    String summary() {
        StringBuilder text = new StringBuilder();
        for (String id : first.keySet()) {
            if (total.containsKey(id)) text.append(id).append(" ")
                .append(total.get(id) / 2_000_000L).append(" ms  ");
        }
        return text.toString().trim();
    }
}
