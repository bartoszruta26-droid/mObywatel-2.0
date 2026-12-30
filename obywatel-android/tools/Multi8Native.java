// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;
import java.nio.*;
import java.nio.file.*;

public final class Multi8Native {
    private native float[] speakerVector(float[] rows,float[] weights);
    private native long openModel(String path);
    private native float[] renderModel(long handle, float[] z, float[] speaker);
    private native void releaseModel(long handle);
    public static void main(String[] args) throws Exception {
        System.load(Path.of("libtest.so").toAbsolutePath().toString());
        Multi8Native d = new Multi8Native();
        float[] rows = new float[4096];
        for(int i=0;i<rows.length;i++) rows[i]=(float)Math.sin(i);
        float[] mix = d.speakerVector(rows,new float[]{0,.25f,0,0,0,.75f,0,0});
        for(int i=0;i<512;i++){
            float expected=rows[i+512]*.25f+rows[i+2560]*.75f;
            if(!(Math.abs(mix[i]-expected)<1e-5)) throw new AssertionError();
        }
        long h = d.openModel("out/multi8-decoder.gguf");
        if (h == 0) throw new AssertionError();
        try {
            for (int i : new int[]{0,1,0}) {
                FloatBuffer data = ByteBuffer.wrap(Files.readAllBytes(Path.of("ref"+i)))
                    .order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
                float[] z = new float[192*16], v = new float[512];
                data.get(z).get(v);
                float[] pcm = d.renderModel(h,z,v);
                if (pcm == null || pcm.length != data.remaining()) throw new AssertionError();
                double err=0, energy=0;
                for (float x : pcm) {
                    double y=data.get();
                    err+=(x-y)*(x-y);
                    energy+=y*y;
                }
                System.out.println("JNI relative error "+Math.sqrt(err/energy));
                if (!(err < 1e-6*energy)) throw new AssertionError();
            }
        } finally { d.releaseModel(h); }
    }
}
