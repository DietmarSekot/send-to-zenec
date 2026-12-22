package at.zenec.sendto;
import java.util.*;
public class ProtocolTest {
    static void test(boolean b,String label){if(!b)throw new AssertionError(label);}
    static void rejected(String input){try{Destination.parse(input);throw new AssertionError("Should reject "+input);}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        Destination r=Destination.reference();
        byte[] expected=Protocol.unhex("10 01 20 01 2a 78 12 76 09 1d 77 4a 07 eb 57 47 40 11 30 d8 0d db 16 f5 2f 40 1a 2b 43 61 6d 70 69 6e 67 70 6c 61 74 7a 20 64 65 72 20 50 61 72 6b 74 68 65 72 6d 65 20 42 61 64 20 52 61 64 6b 65 72 73 62 75 72 67 22 35 54 68 65 72 6d 65 6e 73 74 72 61 c3 9f 65 20 33 30 2c 20 38 34 39 30 2c 20 42 61 64 20 52 61 64 6b 65 72 73 62 75 72 67 2c 20 c3 96 73 74 65 72 72 65 69 63 68");
        test(Arrays.equals(Protocol.encode(r),expected),"exact HCI payload");
        test(expected.length==126,"length");
        Destination p=Destination.parse("geo:46.6872,15.975667?q=46.6872,15.975667(Camping%20Parktherme)");
        test(p.latitude.equals("46.6872")&&p.longitude.equals("15.975667")&&p.name.equals("Camping Parktherme"),"park4night");
        test(Destination.parse("geo:0,0?q=-33.12,18.42(A%2BB%20%28Test%29)").name.equals("A+B (Test)"),"percent decoding");
        test(Destination.parse("geo:0,0?q=-33.12,18.42(X)").lat==-33.12,"q prioritization");
        test(Destination.parse("geo:0,0").lat==0,"zero coordinate");
        test(Destination.parse("google.navigation:q=46.6872,15.975667").lon==15.975667,"navigation");
        test(Destination.parse("https://www.google.com/maps/search/?api=1&query=46.6872%2C15.975667").lat==46.6872,"Google maps");
        test(Destination.parse("https://www.google.com/maps/dir/?api=1&destination=46.6872%2C15.975667").lon==15.975667,"Google directions");
        test(Destination.parse("Name\ngeo:46.6872,15.975667").lat==46.6872,"shared text");
        for(String s:new String[]{"geo:0,0?q=Springfield","geo:91,0","geo:0,181","NaN,1","https://goo.gl/maps/example","https://www.google.com/maps/@46,15,12z","geo:1,2?q=invalid"})rejected(s);
        test(Protocol.referenceAck(Protocol.unhex("10 01 20 01 2a 04 08 01 10 01")),"ACK");
        test(!Protocol.referenceAck(new byte[]{1,2,3}),"unknown ACK");
        System.out.println("PASS: HCI-Paket (126 Bytes exakt), park4night-Geo-URI, Query-Priorität, UTF-8/URL-Escapes, negative GPS-Werte, Google-Links mit expliziten Zielkoordinaten, ungültige Daten und Referenz-ACK.");
    }
}
