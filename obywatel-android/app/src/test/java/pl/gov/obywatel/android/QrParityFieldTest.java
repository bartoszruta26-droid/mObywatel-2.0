// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;

import java.util.Arrays;
import java.util.Random;
import org.junit.Test;

public class QrParityFieldTest {
    private static int reference(int a, int b) {
        int product = 0;
        while (b != 0) {
            if ((b & 1) != 0) product ^= a;
            a = (a << 1) ^ ((a & 128) != 0 ? 0x11d : 0);
            b >>>= 1;
        }
        return product;
    }

    @Test public void allProductsAndInverses() {
        byte[] source = new byte[258];
        for (int i = 0; i < 256; i++) source[i + 1] = (byte) i;
        for (int k = 0; k < 256; k++) {
            byte[] target = new byte[257];
            Arrays.fill(target, (byte) 91);
            QrParity.xorWeighted(target, source, k, 1, 256);
            for (int i = 0; i < 256; i++) {
                if ((target[i] & 255) != (91 ^ reference(i, k))) throw new AssertionError(k);
            }
            if (target[256] != 91) throw new AssertionError();
            if (k != 0 && reference(k, QrParity.inverse(k)) != 1) throw new AssertionError();
        }
    }

    @Test public void recoverAnyPairWithShortLastChunk() {
        Random random = new Random(932);
        for (int width : new int[]{750, 1350, 1800}) {
            byte[][] data = new byte[12][width];
            for (byte[] chunk : data) random.nextBytes(chunk);
            Arrays.fill(data[11], 37, width, (byte) 0);
            for (int a = 0; a < 12; a++) for (int b = a + 1; b < 12; b++) {
                byte[] p = new byte[width], q = new byte[width];
                for (int i : new int[]{a, b}) {
                    int length = i == 11 ? 37 : width;
                    QrParity.xorWeighted(p, data[i], 1, 0, length);
                    QrParity.xorWeighted(q, data[i], i + 1, 0, length);
                }
                QrParity.xorWeighted(q, p, b + 1, 0, width);
                byte[] first = new byte[width];
                QrParity.xorWeighted(first, q, QrParity.inverse((a + 1) ^ (b + 1)), 0, width);
                QrParity.xorWeighted(p, first, 1, 0, width);
                if (!Arrays.equals(first, data[a]) || !Arrays.equals(p, data[b])) throw new AssertionError();
            }
        }
    }

    @Test public void invalidRangesLeaveDestinationIntact() {
        byte[] dest = new byte[4];
        for (int[] args : new int[][]{{-1,0,1},{256,0,1},{1,-1,1},{1,0,-1},{1,0,5},{1,Integer.MAX_VALUE,2}}) {
            try {
                QrParity.xorWeighted(dest, new byte[]{1,2,3,4}, args[0], args[1], args[2]);
                throw new AssertionError();
            } catch (IllegalArgumentException expected) {
                if (!Arrays.equals(dest, new byte[4])) throw new AssertionError();
            }
        }
    }
}
