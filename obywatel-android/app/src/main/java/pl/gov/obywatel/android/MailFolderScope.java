// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

/** Preserve the original operation failure, including cancellation, if cleanup also fails. */
final class MailFolderScope {
    private MailFolderScope() {}

    interface Operation<T> { T execute() throws Exception; }
    interface Cleanup { void close() throws Exception; }

    static <T> T run(Operation<T> operation, Cleanup cleanup) throws Exception {
        Throwable primary = null;
        try {
            return operation.execute();
        } catch (Throwable failure) {
            primary = failure;
            throw failure;
        } finally {
            if (primary == null) {
                cleanup.close();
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
