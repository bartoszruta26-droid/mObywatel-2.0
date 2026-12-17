// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

/** Preserve the original operation failure, including cancellation, if cleanup also fails. */
final class MailFolderScope {
    private MailFolderScope() {}

    interface Operation<T> { T execute() throws Exception; }
    interface Cleanup { void close() throws Exception; }

    static <T> T run(Operation<T> operation, Cleanup cleanup) throws Exception {
        return execute(operation, cleanup, false);
    }

    /** A disconnect error after completion must not turn a confirmed SMTP submission into a retry. */
    static <T> T connection(Operation<T> operation, Cleanup cleanup) throws Exception {
        return execute(operation, cleanup, true);
    }

    private static <T> T execute(Operation<T> operation, Cleanup cleanup, boolean disconnect) throws Exception {
        Throwable primary = null;
        try {
            return operation.execute();
        } catch (Throwable failure) {
            primary = failure;
            throw failure;
        } finally {
            if (primary == null) {
                try {
                    cleanup.close();
                } catch (Exception failure) {
                    if (!disconnect) throw failure;
                    // The connection's diagnostic observer already recorded the failure.
                }
            } else {
                try {
                    cleanup.close();
                } catch (Throwable secondary) {
                    if (primary != secondary) primary.addSuppressed(secondary);
                }
            }
        }
    }
}
