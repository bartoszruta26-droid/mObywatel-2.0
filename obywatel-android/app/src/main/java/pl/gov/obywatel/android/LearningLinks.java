// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.net.URI;

/** Recognizes routes, never verifies the owner of the destination. */
final class LearningLinks {
    private LearningLinks() {}

    static java.util.List<URI> find(String text) {
        java.util.Set<URI> results = new java.util.LinkedHashSet<>();
        int limit = Math.min(10000, text.length());
        for (int i = 0; i < limit && results.size() < 5; ) {
            if (Character.isWhitespace(text.charAt(i))) { i++; continue; }
            int start = i;
            while (i < limit && !Character.isWhitespace(text.charAt(i))) i++;
            if (i == limit && i < text.length() && !Character.isWhitespace(text.charAt(i))) break;
            if (i - start > 2050 || !text.regionMatches(true, start, "https://", 0, 8)) continue;
            String candidate = text.substring(start, i).replaceFirst("[.,;]$", "");
            try {
                URI uri = URI.create(candidate);
                if (!kind(uri).isEmpty()) results.add(uri);
            } catch (IllegalArgumentException ignored) {
                // Invalid input is plain text.
            }
        }
        return new java.util.ArrayList<>(results);
    }

    static String kind(URI uri) {
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || !host.contains(".")
                || uri.getRawUserInfo() != null || uri.getPort() != -1 || uri.getRawFragment() != null
                || uri.toString().length() > 2048 || !host.equalsIgnoreCase(uri.getRawAuthority())) return "";
        String path = uri.getRawPath();
        String query = uri.getRawQuery();
        if (query == null || !path.matches("/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+[.]php")) return "";
        if (query.matches("id=[1-9][0-9]{0,17}") &&
                (path.endsWith("/course/view.php") ||
                 path.matches(".*/mod/(assign|quiz|resource|page|forum|book|lesson)/view[.]php"))) return "Moodle";
        if (path.endsWith("/index.php") &&
                query.matches("option=com_content&view=article&id=[1-9][0-9]{0,17}(:[a-zA-Z0-9_-]+)?(&Itemid=[1-9][0-9]{0,17})?"))
            return "Joomla";
        return "";
    }
}
