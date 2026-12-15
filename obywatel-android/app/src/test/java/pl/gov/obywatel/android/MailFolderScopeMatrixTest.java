// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import org.junit.Test;

public class MailFolderScopeMatrixTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Unexpected cleanup outcome");
    }

    private static Throwable failure(int kind) {
        switch (kind) {
            case 0: return null;
            case 1: return new IOException();
            case 2: return new CancellationException();
            case 3: return new IllegalStateException();
            case 4: return new AssertionError();
            default: throw new IllegalArgumentException();
        }
    }

    private static void raise(Throwable value) throws Exception {
        if (value instanceof Exception) throw (Exception) value;
        if (value instanceof Error) throw (Error) value;
    }

    @Test public void allPrimaryAndCleanupOutcomesPreserveIdentityAndOrder() throws Exception {
        int cases = 0;
        for (int primaryKind = 0; primaryKind < 5; primaryKind++) {
            for (int cleanupKind = 0; cleanupKind < 5; cleanupKind++) {
                Throwable primary = failure(primaryKind);
                Throwable secondary = failure(cleanupKind);
                List<String> events = new ArrayList<>();
                Object expected = new Object();
                Object result = null;
                Throwable actual = null;
                try {
                    result = MailFolderScope.run(() -> {
                        events.add("operation");
                        raise(primary);
                        return expected;
                    }, () -> {
                        events.add("cleanup");
                        raise(secondary);
                    });
                } catch (Throwable caught) {
                    actual = caught;
                }
                check(events.equals(List.of("operation", "cleanup")));
                check(actual == (primary != null ? primary : secondary));
                if (actual == null) check(result == expected);
                if (primary != null) {
                    Throwable[] suppressed = primary.getSuppressed();
                    check(suppressed.length == (secondary == null ? 0 : 1));
                    if (secondary != null) check(suppressed[0] == secondary);
                }
                cases++;
            }
        }
        check(cases == 25);
    }

    @Test public void nestedScopesKeepOriginalAndCleanupSequence() throws Exception {
        IOException primary = new IOException();
        IOException innerClose = new IOException();
        IOException outerClose = new IOException();
        List<String> events = new ArrayList<>();
        Throwable actual = null;
        try {
            MailFolderScope.run(() -> MailFolderScope.run(() -> {
                events.add("operation");
                throw primary;
            }, () -> {
                events.add("inner");
                throw innerClose;
            }), () -> {
                events.add("outer");
                throw outerClose;
            });
        } catch (Throwable caught) {
            actual = caught;
        }
        check(actual == primary);
        check(events.equals(List.of("operation", "inner", "outer")));
        check(List.of(primary.getSuppressed()).equals(List.of(innerClose, outerClose)));
    }
}
