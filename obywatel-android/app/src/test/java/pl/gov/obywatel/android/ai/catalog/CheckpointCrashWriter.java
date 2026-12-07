// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;

/** Process boundary for the JVM crash-recovery test. All arguments describe a temporary fixture. */
public final class CheckpointCrashWriter {
    public static void main(String[] args) throws Exception {
        Class.forName("org.sqlite.JDBC");
        Connection db = DriverManager.getConnection("jdbc:sqlite:" + args[0]);
        db.setAutoCommit(false);
        try (PreparedStatement update = db.prepareStatement("UPDATE anchor SET tuple=? WHERE id=1 AND tuple=?")) {
            update.setString(1, args[2]);
            update.setString(2, args[1]);
            if (update.executeUpdate() != 1) throw new IllegalStateException("Unexpected predecessor");
        }
        if ("after-commit".equals(args[3])) db.commit();
        Runtime.getRuntime().halt(23);
    }

    private CheckpointCrashWriter() {}
}
