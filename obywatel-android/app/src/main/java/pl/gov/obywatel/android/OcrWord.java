// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.GZIPInputStream;

/** Single Unicode piece in a Word 97 compound document. Template generated
 * locally with LibreOffice from one plain paragraph, no external attachments. */
public final class OcrWord {
    private static final String SEED = "H4sIAAAAAAACA+1YzU4TURT+7nQoU4RahkoIIWHEBg2JUvmLRhelNVgGgSqEhUZIoaBNaFFaI+6MblxowkPgnjdwpe/gOxiDe2P97m0HpiWBWqILO9/kzrm/5++eyZ1zv30UYtYK6MCB+QkKUfU2gBBLEIn01mY6f6PcW4WA3o3h4FHbwMkolc6jhVRU6n5XvRbv1Pu7QBU9CXJOGPVD04B20mCFOrjF9oQPZ0av1ti653TRqmvtIOsX4OF/RW9N/P0raPjqOd+Dh6bGHWxhDQtY55NBh+eQZoP8xzM8NzQphPOf/9PzRVPBF8ZkhPt/FbejiKWAeEpD//6ba9b+l8mL+3l9gOXSbl6PsIxy/MoIglGYTEXaGDWPcJSyPWQE/ShpkjKlm+OBso0c0thk+xzL9QiGIkJKG0Z8CPO2D/dZEnYPcsmAXmBJ2TrySd0osizbLUhzbCV5Uz/RhCn86hfQxBTrrUjyAEvzCMsijyfs6aCGXXsHCO/twB8R6KFgPwX7KbgPKbsVZUF9GEM8JPmMyZQWceqfwStYWCTHHRTZG+JjZsJCkCOTzL337LMwHBLCFBbrOu5RbkHN1dDJ9rJtIIYB8h0QMaXfGrV7xhlZ8s8r/Uxy21H6tVM/UzlkwhByqbT/sSEGlYUjpGDiPM11GaWTbHWpVWVJS2peXCxxpBMp+n8dG4f7UOQjD3e3RW1Mlcu2QHkmQM8EqEGYnmkjzwBVCB8m9bq8B1CJeqnkHBgtrksCf80FgBZydaQq/TIU7nbvinqic5FuylHZApWeI31J+oAGSXOk88bJp570eoEbmcMqV8pgHB2sT/okHZetBHCWkkTn6WtkAKxS023l8PImW+q/SvLaqMOmGT8l1aGd/MCKLG7uFhKwMaP6EvIOowFeUouC9Bm9JEKNW+zwcXtxumF9jlkWadyylfGzWDar6BbHE3y/UNbJOc5u0nPjjVvpcK+1N86PTxgfeoDPDPin4vgB7rxbFRXqc32rAr2611l62QdLVXTvFDwLzOjfuJOpgqU26fSI/WNNXrvqvwHDYRbXAhYAAA==";
    private static final int END = -2;
    private static void entry(ByteBuffer b, int pos, String name, int type, int first, int size) {
        b.position(pos);
        b.put((name+"\0").getBytes(StandardCharsets.UTF_16LE));
        b.position(pos+64);
        b.putShort((short)((name.length()+1)*2)).put((byte)type).put((byte)(type==5 || first!=1 ? 1:0));
        b.putInt(name.equals("WordDocument") ? 1:-1).putInt(-1).putInt(type==5 ? 2:-1);
        b.putInt(pos+116,first).putInt(pos+120,size);
    }
    public static byte[] encode(String text) throws IOException {
        if (text.length()>3000000) throw new IOException("DOC przekracza limit 3 mln znaków");
        byte[] raw=(text.replace("\r\n","\n").replace('\n','\r')+"\r").getBytes(StandardCharsets.UTF_16LE);
        byte[] seed=new byte[3631+2003];
        try(DataInputStream in=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(SEED))))) {
            in.readFully(seed);
        }
        // Physical text, CHPX and PAPX formatting pages, section properties.
        int cp=raw.length/2, end=2048+raw.length, page=(end+511)/512, delta=page*512-2560;
        int wordSize=Math.max(4096,3631+delta), pages=(wordSize+511)/512;
        int fat=(9+pages+126)/127, sectors=9+pages+fat;
        ByteBuffer b=ByteBuffer.allocate(512*(sectors+1)).order(ByteOrder.LITTLE_ENDIAN);
        b.putLong(0xe11ab1a1e011cfd0L);
        b.position(24);
        b.putShort((short)62).putShort((short)3).putShort((short)-2).putShort((short)9).putShort((short)6);
        b.position(44);
        b.putInt(fat).putInt(0).putInt(0).putInt(4096).putInt(END).putInt(0).putInt(END).putInt(0);
        for(int i=0;i<109;i++) b.putInt(i<fat ? 9+pages+i : -1);
        entry(b,512,"Root Entry",5,END,0);
        entry(b,640,"1Table",2,1,4096);
        entry(b,768,"WordDocument",2,9,wordSize);
        int t=1024, w=5120;
        b.position(t); b.put(seed,3631,2003);
        b.position(w); b.put(seed,0,2048).put(raw);
        b.position(w+page*512); b.put(seed,2560,1071);
        b.putInt(w+28,end).putInt(w+64,wordSize).putInt(w+76,cp);
        b.putInt(t+498,cp).putInt(t+504,3584+delta).putInt(t+542,cp).putInt(t+559,cp);
        b.putInt(t+518,end-2).putInt(t+522,page).putInt(t+530,end).putInt(t+534,page+1);
        b.putInt(w+page*512+4,end-2).putInt(w+page*512+516,end);
        b.position(w+pages*512);
        for(int i=0;i<fat*128;i++) b.putInt(i>=sectors ? -1 : i>=pages+9 ? -3 :
            (i==0 || i==8 || i==pages+8) ? END : i+1);
        return b.array();
    }
}
