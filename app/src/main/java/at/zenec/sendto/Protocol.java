package at.zenec.sendto;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

final class Protocol {
    static final UUID SERVICE=UUID.fromString("5f4042e1-78cc-4a75-82d3-4d01282ed143");
    static final UUID WRITE=UUID.fromString("5f4042e1-78cc-4a75-82d3-4d01282ed144");
    static final UUID NOTIFY=UUID.fromString("5f4042e1-78cc-4a75-82d3-4d01282ed145");
    static final UUID CCCD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final byte[] REFERENCE_ACK=unhex("10 01 20 01 2a 04 08 01 10 01");
    static void varint(ByteArrayOutputStream out,int v){
        while((v&~0x7f)!=0){out.write((v&0x7f)|0x80);v>>>=7;}out.write(v);
    }
    static void bytes(ByteArrayOutputStream out,int field,byte[] b){
        varint(out,(field<<3)|2);varint(out,b.length);out.write(b,0,b.length);
    }
    static void integer(ByteArrayOutputStream out,int field,int v){
        varint(out,field<<3);varint(out,v);
    }
    static void doubleField(ByteArrayOutputStream out,int field,double v){
        varint(out,(field<<3)|1);byte[] b=ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(v).array();out.write(b,0,b.length);
    }
    static byte[] encode(Destination d){
        ByteArrayOutputStream target=new ByteArrayOutputStream();
        doubleField(target,1,d.lat);doubleField(target,2,d.lon);
        bytes(target,3,d.name.getBytes(StandardCharsets.UTF_8));
        bytes(target,4,d.address.getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream nested=new ByteArrayOutputStream();
        bytes(nested,2,target.toByteArray());
        ByteArrayOutputStream envelope=new ByteArrayOutputStream();
        integer(envelope,2,1);integer(envelope,4,1);bytes(envelope,5,nested.toByteArray());
        return envelope.toByteArray();
    }
    static boolean referenceAck(byte[] b){return Arrays.equals(REFERENCE_ACK,b);}
    static String hex(byte[] b){
        StringBuilder s=new StringBuilder();for(byte x:b){if(s.length()>0)s.append(' ');int n=x&255;s.append("0123456789ABCDEF".charAt(n>>4)).append("0123456789ABCDEF".charAt(n&15));}return s.toString();
    }
    static byte[] unhex(String h){
        h=h.replaceAll("\\s+","");byte[] b=new byte[h.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(h.substring(2*i,2*i+2),16);return b;
    }
}
