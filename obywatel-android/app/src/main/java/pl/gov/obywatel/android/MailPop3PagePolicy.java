// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.util.HashSet;
import java.util.Set;

/** Validate a single POP3 page before any headers from it enter the local index. */
final class MailPop3PagePolicy {
    private final int first;
    private final int size;
    private final Set<String> ids = new HashSet<>();

    static int checkedCount(int count) {
        if (count < 0) throw new IllegalArgumentException("Nie można ustalić liczby wiadomości POP3.");
        return count;
    }

    MailPop3PagePolicy(int first, int last, int received) {
        if (first < 1 || last < first || received != last - first + 1) {
            throw new IllegalArgumentException("Niepełna strona wiadomości POP3.");
        }
        this.first = first;
        this.size = received;
    }

    String accept(int sequence, String uid) {
        if (ids.size() >= size || sequence != first + ids.size()) {
            throw new IllegalArgumentException("Nieprawidłowa kolejność wiadomości POP3.");
        }
        // Keep the existing compatibility limit for providers using unusually long identifiers.
        if (uid == null || uid.isEmpty() || uid.length() > 1024) throw invalidUid();
        for (int i = 0; i < uid.length(); i++) {
            if (uid.charAt(i) < 33 || uid.charAt(i) > 126) throw invalidUid();
        }
        if (!ids.add(uid)) throw new IllegalArgumentException("Powtórzony identyfikator UIDL na stronie POP3.");
        return uid;
    }

    private static IllegalArgumentException invalidUid() {
        return new IllegalArgumentException("Brak prawidłowego identyfikatora UIDL wiadomości POP3.");
    }
}
