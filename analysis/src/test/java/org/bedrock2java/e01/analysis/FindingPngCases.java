package org.bedrock2java.e01.analysis;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** Small synthetic inputs: one rejected PNG rule per variant. No external decoder or disk input. */
final class FindingPngCases {
    private FindingPngCases() {}
    static Map<String,byte[]> samples(byte[] good) throws Exception {
        var out = new LinkedHashMap<String,byte[]>();
        var signature=Arrays.copyOf(good,8); var header=Arrays.copyOfRange(good,16,29);
        var head=chunk("IHDR",header); var end=chunk("IEND",new byte[0]);
        out.put("signature",new byte[8]);
        out.put("incomplete",join(signature,new byte[]{0}));
        byte[] wrongSize=good.clone(); wrongSize[8]=(byte)0x7f; out.put("length",wrongSize);
        byte[] wrongCrc=good.clone(); wrongCrc[29]^=1; out.put("crc",wrongCrc);
        out.put("first",join(signature,end));
        out.put("end",join(signature,head,end));
        out.put("repeat",join(signature,head,head));
        out.put("unsupported",join(signature,head,chunk("tEXt",new byte[0])));
        out.put("missing-end",join(signature,head));
        var badHeader=header.clone(); badHeader[3]=0;
        out.put("invalid-header",join(signature,chunk("IHDR",badHeader)));
        var otherWidth=header.clone(); otherWidth[3]=15;
        out.put("profile",join(signature,chunk("IHDR",otherWidth)));
        out.put("name",join(signature,head,chunk("a9CD",new byte[0])));
        out.put("reserved-bit",join(signature,head,chunk("abce",new byte[0])));
        byte[] rows=new byte[16*(1+16*4)]; byte[] zipped=compressed(rows);
        out.put("incomplete-zlib",join(signature,head,chunk("IDAT",Arrays.copyOf(zipped,zipped.length-1)),end));
        out.put("rows-size",join(signature,head,chunk("IDAT",compressed(new byte[3])),end));
        out.put("zlib",join(signature,head,chunk("IDAT",new byte[]{0,0,0}),end));
        rows[0]=5; out.put("filter",join(signature,head,chunk("IDAT",compressed(rows)),end));
        return out;
    }
    private static byte[] join(byte[]... arrays) {
        var out=new ByteArrayOutputStream(); for(var a:arrays)out.writeBytes(a); return out.toByteArray();
    }
    private static byte[] compressed(byte[] data) throws Exception {
        var out=new ByteArrayOutputStream();
        try(var z=new DeflaterOutputStream(out)){z.write(data);}
        return out.toByteArray();
    }
    private static byte[] chunk(String name,byte[] data) throws Exception {
        var out=new ByteArrayOutputStream(); var tag=name.getBytes(StandardCharsets.US_ASCII);
        var crc=new CRC32(); crc.update(tag); crc.update(data);
        try(var d=new DataOutputStream(out)){
            d.writeInt(data.length); d.write(tag); d.write(data); d.writeInt((int)crc.getValue());
        }
        return out.toByteArray();
    }
}
