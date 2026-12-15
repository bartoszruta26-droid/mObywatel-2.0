// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

/** OWDF2 uses GF(256) with generator 2 and primitive polynomial 0x11d. */
final class QrParity {
    private static final byte[] EXP = new byte[510];
    private static final int[] LOG = new int[256];

    static {
        int value = 1;
        for (int power = 0; power < 255; power++) {
            EXP[power] = EXP[power + 255] = (byte) value;
            LOG[value] = power;
            value <<= 1;
            if (value >= 256) value ^= 0x11d;
        }
    }

    private QrParity() {}

    static int inverse(int coefficient) {
        if (coefficient < 1 || coefficient > 255) throw new IllegalArgumentException();
        return EXP[255 - LOG[coefficient]] & 255;
    }

    static void xorWeighted(byte[] target, byte[] source, int coefficient, int offset, int length) {
        if (coefficient < 0 || coefficient > 255 || offset < 0 || length < 0 ||
                length > target.length || offset > source.length - length) {
            throw new IllegalArgumentException("Nieprawidłowy zakres danych QR.");
        }
        if (coefficient == 0) return;
        if (coefficient == 1) {
            for (int i = 0; i < length; i++) target[i] ^= source[offset + i];
            return;
        }
        int power = LOG[coefficient];
        for (int i = 0; i < length; i++) {
            int value = source[offset + i] & 255;
            if (value != 0) target[i] ^= EXP[LOG[value] + power];
        }
    }
}
