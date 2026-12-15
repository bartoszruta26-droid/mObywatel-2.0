// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.io.IOException;
import java.util.concurrent.CancellationException;
import org.junit.Test;

public class MailFolderScopeTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    @Test public void successClosesOnceAndPreservesResult() throws Exception {
        int[] calls = {0};
        Object value = new Object();
        Object result = MailFolderScope.run(() -> value, () -> calls[0]++);
        check(result == value && calls[0] == 1);
    }

    @Test public void successfulOperationReportsCleanupFailure() throws Exception {
        IOException close = new IOException();
        try {
            MailFolderScope.run(() -> null, () -> { throw close; });
            throw new AssertionError();
        } catch (IOException failure) {
            check(failure == close);
        }
    }

    @Test public void failedOperationStillClosesExactlyOnce() throws Exception {
        int[] calls = {0};
        IOException original = new IOException();
        try {
            MailFolderScope.run(() -> { throw original; }, () -> calls[0]++);
            throw new AssertionError();
        } catch (IOException failure) {
            check(failure == original && calls[0] == 1 && failure.getSuppressed().length == 0);
        }
    }

    @Test public void cleanupDoesNotMaskFailureOrCancellation() throws Exception {
        for (Exception original : new Exception[]{new IOException(), new CancellationException()}) {
            IOException close = new IOException();
            try {
                MailFolderScope.run(() -> { throw original; }, () -> { throw close; });
                throw new AssertionError();
            } catch (Exception failure) {
                check(failure == original && failure.getSuppressed().length == 1);
                check(failure.getSuppressed()[0] == close);
            }
        }
    }

    @Test public void repeatedThrowableCannotCauseSelfSuppression() throws Exception {
        IOException original = new IOException();
        try {
            MailFolderScope.run(() -> { throw original; }, () -> { throw original; });
            throw new AssertionError();
        } catch (IOException failure) {
            check(failure == original && failure.getSuppressed().length == 0);
        }
    }
}
