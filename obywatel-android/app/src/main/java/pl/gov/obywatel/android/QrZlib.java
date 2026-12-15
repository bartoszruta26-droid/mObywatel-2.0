// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** The QR payload must consist of exactly one complete zlib stream. */
final class QrZlib {
    private QrZlib() {}

    static byte[] unpack(byte[] wire, int size, int maxSize, int maxWire) {
        if (wire == null || size <= 0 || size > maxSize || wire.length == 0 || wire.length > maxWire) {
            throw new IllegalArgumentException("Rozmiar danych QR poza zakresem.");
        }
        byte[] output = new byte[size];
        byte[] probe = new byte[1];
        Inflater decoder = new Inflater();
        try {
            decoder.setInput(wire);
            int offset = 0;
            while (!decoder.finished()) {
                // Even with a full output buffer, consume and validate the zlib trailer.
                int remaining = decoder.getRemaining();
                int n = offset < size
                        ? decoder.inflate(output, offset, size - offset)
                        : decoder.inflate(probe);
                if (n > size - offset) {
                    throw new IllegalArgumentException("Przekroczono deklarowany rozmiar.");
                }
                offset += n;
                if (decoder.finished()) break;
                if (decoder.needsDictionary()) {
                    throw new IllegalArgumentException("Słowniki zlib nie są obsługiwane.");
                }
                if (n == 0 && decoder.needsInput()) {
                    throw new IllegalArgumentException("Niepełny strumień zlib.");
                }
                if (n == 0 && decoder.getRemaining() == remaining) {
                    throw new IllegalArgumentException("Brak postępu dekompresji.");
                }
            }
            if (offset != size) throw new IllegalArgumentException("Niepełne dane po dekompresji.");
            if (decoder.getRemaining() != 0) throw new IllegalArgumentException("Dodatkowe dane za strumieniem zlib.");
            return output;
        } catch (DataFormatException ex) {
            throw new IllegalArgumentException("Uszkodzone dane zlib.", ex);
        } finally {
            decoder.end();
        }
    }
}
