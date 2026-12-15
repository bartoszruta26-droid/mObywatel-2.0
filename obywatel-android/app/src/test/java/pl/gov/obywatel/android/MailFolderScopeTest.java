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

    @Test public void confirmedSubmissionSurvivesDisconnectFailure() throws Exception {
        Object receipt = new Object();
        int[] calls = {0, 0};
        Object result = MailFolderScope.connection(() -> {
            calls[0]++;
            return receipt;
        }, () -> {
            calls[1]++;
            throw new IOException();
        });
        check(result == receipt && calls[0] == 1 && calls[1] == 1);
    }

    @Test public void cancellationKeepsFolderAndConnectionFailuresInOrder() throws Exception {
        CancellationException cancel = new CancellationException();
        IOException folder = new IOException();
        IOException store = new IOException();
        try {
            MailFolderScope.connection(() -> MailFolderScope.run(() -> { throw cancel; },
                    () -> { throw folder; }), () -> { throw store; });
            throw new AssertionError();
        } catch (CancellationException failure) {
            check(failure == cancel && failure.getSuppressed().length == 2);
            check(failure.getSuppressed()[0] == folder && failure.getSuppressed()[1] == store);
        }
    }

    @Test public void failedConnectionKeepsDisconnectAsSecondary() throws Exception {
        IOException primary = new IOException();
        IOException secondary = new IOException();
        try {
            MailFolderScope.connection(() -> { throw primary; }, () -> { throw secondary; });
            throw new AssertionError();
        } catch (IOException failure) {
            check(failure == primary && failure.getSuppressed()[0] == secondary);
        }
    }

    @Test public void fatalDisconnectErrorIsNotSilencedAfterSuccess() throws Exception {
        AssertionError fatal = new AssertionError();
        try {
            MailFolderScope.connection(() -> null, () -> { throw fatal; });
            throw new AssertionError();
        } catch (AssertionError failure) {
            check(failure == fatal);
        }
    }
}
