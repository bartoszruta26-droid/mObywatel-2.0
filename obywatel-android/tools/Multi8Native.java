// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;
import java.nio.*;
import java.nio.file.*;

public final class Multi8Native {
    private native float[] speakerVector(float[] rows,float[] weights);
    private native float[] speakGraph(long handle,String path,int[] ids,int sid,float[] params,float[] mix);
    private native void cpuMode(boolean cpu);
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
            String[] parts=Files.readString(Path.of("case0")).split("]")[0].substring(2).split(", ");
            int[] ids=java.util.Arrays.stream(parts).mapToInt(Integer::parseInt).toArray();
            float[] output=d.speakGraph(h,"front.gguf",ids,0,new float[]{0,1,0},null);
            FloatBuffer expected=ByteBuffer.wrap(Files.readAllBytes(Path.of("expected0"))).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
            expected.position(expected.limit()-output.length);
            double diff=0,power=0;
            for(float x:output){double y=expected.get();diff+=(x-y)*(x-y);power+=y*y;}
            System.out.println("Full GGUF JNI PCM "+Math.sqrt(diff/power));
            if(!(diff<1e-4*power)) throw new AssertionError();
            d.cpuMode(true);
            float[] cpu=d.speakGraph(h,"front.gguf",ids,0,new float[]{0,1,0},null);
            if(cpu.length!=output.length) throw new AssertionError();
            double cpuDiff=0;
            for(int k=0;k<cpu.length;k++)cpuDiff+=Math.pow(cpu[k]-output[k],2);
            System.out.println("CPU fallback relative error "+Math.sqrt(cpuDiff/power));
            if(!(cpuDiff<1e-4*power)) throw new AssertionError();
            d.cpuMode(false);
            float[] blend=d.speakGraph(h,"front.gguf",ids,0,new float[]{0.3f,1,0.3f},new float[]{.5f,.5f,0,0,0,0,0,0});
            if(blend.length==0) throw new AssertionError();
            for(float x:blend) if(!Float.isFinite(x)) throw new AssertionError();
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
