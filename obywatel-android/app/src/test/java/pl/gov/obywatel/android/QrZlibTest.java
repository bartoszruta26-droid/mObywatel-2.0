// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.util.Arrays;
import java.util.zip.Deflater;
import org.junit.Test;

public class QrZlibTest {
    private static final int LIMIT = 128 * 1024;
    private static final int WIRE = 64 * 1024;

    private static byte[] packed(byte[] data, boolean dictionary) {
        Deflater zip = new Deflater();
        try {
            if (dictionary) zip.setDictionary(new byte[]{1, 2, 3});
            zip.setInput(data);
            zip.finish();
            byte[] buffer = new byte[WIRE];
            int length = zip.deflate(buffer);
            if (!zip.finished()) throw new AssertionError();
            return Arrays.copyOf(buffer, length);
        } finally {
            zip.end();
        }
    }

    private static void rejects(byte[] data, int size) {
        try {
            QrZlib.unpack(data, size, LIMIT, WIRE);
            throw new AssertionError("Accepted invalid stream");
        } catch (IllegalArgumentException expected) {
            // Expected protocol failure.
        }
    }

    @Test public void exactSizes() {
        for (int size : new int[]{1, 255, 256, 4096, LIMIT - 1, LIMIT}) {
            byte[] data = new byte[size];
            for (int i = 0; i < size; i++) data[i] = (byte) i;
            byte[] wire = packed(data, false);
            if (!Arrays.equals(data, QrZlib.unpack(wire, size, size, wire.length))) throw new AssertionError();
        }
    }

    @Test public void everyTruncationAndCorruptTrailer() {
        byte[] wire = packed(new byte[LIMIT], false);
        for (int i = 0; i < wire.length; i++) rejects(Arrays.copyOf(wire, i), LIMIT);
        for (int i = wire.length - 4; i < wire.length; i++) {
            byte[] corrupt = wire.clone();
            corrupt[i] ^= 1;
            rejects(corrupt, LIMIT);
        }
    }

    @Test public void wrongLengthAndBounds() {
        byte[] wire = packed(new byte[512], false);
        for (int size : new int[]{-1, 0, 1, 511, 513, LIMIT + 1, Integer.MAX_VALUE}) rejects(wire, size);
        rejects(new byte[WIRE + 1], 512);
        rejects(packed(new byte[512], true), 512);
    }

    @Test public void trailingBytesAndSecondStream() {
        byte[] wire = packed(new byte[512], false);
        rejects(Arrays.copyOf(wire, wire.length + 1), 512);
        byte[] both = Arrays.copyOf(wire, wire.length * 2);
        System.arraycopy(wire, 0, both, wire.length, wire.length);
        rejects(both, 512);
        rejects(both, 1024);
    }

    @Test public void nullPayloadIsProtocolError() {
        try {
            QrZlib.unpack(null, 1, LIMIT, WIRE);
            throw new AssertionError("Accepted null zlib payload");
        } catch (IllegalArgumentException expected) {
            // Invalid wire input is a protocol error, never a NullPointerException.
        }
    }
}
