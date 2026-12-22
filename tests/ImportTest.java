package at.zenec.sendto;
import java.net.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class ImportTest {
    static void t(boolean b,String m){if(!b)throw new AssertionError(m);}
    static Destination d(String input){TargetImport.Result r=TargetImport.parse(input);if(r.destination==null)throw new AssertionError("Expected coordinates: "+input);return r.destination;}
    static void coords(String input,double lat,double lon){Destination d=d(input);t(d.lat==lat&&d.lon==lon,input);}
    static void rejected(String input){try{TargetImport.Result r=TargetImport.parse(input);t(r.destination==null,"unexpected coordinates: "+input);}catch(IllegalArgumentException expected){}}
    public static void main(String[] args)throws Exception{
        coords("geo:46.6872,15.975667?q=46.6872,15.975667(Camping%20Parktherme)",46.6872,15.975667);
        t(d("geo:46.6872,15.975667?q=46.6872,15.975667(Camping%20Parktherme)").name.equals("Camping Parktherme"),"name");
        coords("geo:0,0?q=48.25,13.50(Example%20Destination)",48.25,13.50);
        coords("Google Maps\nhttps://maps.google.com/?q=46.687200,15.975667&entry=gps",46.6872,15.975667);
        coords("https://www.google.at/maps/search/?api=1&query=46.687200%2C15.975667",46.6872,15.975667);
        Destination place=d("https://www.google.com/maps/place/Camping+Parktherme/@46.0,15.0,14z/data=!4m6!3m5!1s123!8m2!3d46.6872!4d15.975667!16sabc");
        t(place.lat==46.6872&&place.lon==15.975667&&place.name.equals("Camping Parktherme"),"marked place, not viewport");
        coords("https://www.google.com/maps/place/46.6872,15.975667/@0,0,9z",46.6872,15.975667);
        coords("https://www.google.com/maps/dir/?api=1&origin=0,0&destination=46.6872%2C15.975667",46.6872,15.975667);
        coords("https://www.openstreetmap.org/?mlat=46.6872&mlon=15.975667#map=12/0/0",46.6872,15.975667);
        coords("https://osmand.net/map?pin=46.6872,15.975667#12/0/0",46.6872,15.975667);
        coords("https://waze.com/ul?ll=46.6872%2C15.975667&navigate=yes",46.6872,15.975667);
        coords("https://maps.apple.com/?ll=46.6872,15.975667&q=Camping+Parktherme",46.6872,15.975667);
        coords("Camping Parktherme\nGPS: 46.6872, 15.975667",46.6872,15.975667);
        coords("Breitengrad: 46.6872\nLängengrad: 15.975667",46.6872,15.975667);
        coords("Camping Parktherme\n46.6872, 15.975667",46.6872,15.975667);
        coords("Parktherme\ngeo:46.6872,15.975667",46.6872,15.975667);
        TargetImport.Result r=TargetImport.parse("Camping Parktherme\nhttps://maps.app.goo.gl/abc123?g_st=ac");
        t(r.shortLink!=null&&"Camping Parktherme".equals(r.hint),"short link extraction");
        AtomicInteger n=new AtomicInteger();
        TargetImport.Result expanded=LinkResolver.resolve(r.shortLink,r.hint,u->{n.incrementAndGet();return URI.create("https://maps.google.com/?q=46.687200,15.975667&entry=gps");});
        t(n.get()==1&&expanded.destination.lat==46.6872&&expanded.destination.lon==15.975667&&"Camping Parktherme".equals(expanded.destination.name),"known redirect and hint");
        // Preserve the legacy Google short-link structure with synthetic identifier.
        TargetImport.Result legacy=TargetImport.parse("https://goo.gl/maps/exampleLegacyLink?g_st=ac");
        t(legacy.shortLink!=null,"legacy");
        TargetImport.Result current=TargetImport.parse("https://maps.app.goo.gl/test");
        try{LinkResolver.resolve(current.shortLink,"",u->URI.create("https://malicious.invalid/"));throw new AssertionError("External redirect accepted");}catch(java.io.IOException expected){}
        try{LinkResolver.resolve(current.shortLink,"",u->u);throw new AssertionError("Redirect loop accepted");}catch(java.io.IOException expected){}
        try{LinkResolver.resolve(current.shortLink,"",u->URI.create("http://maps.google.com/?q=46,15"));throw new AssertionError("HTTP redirect accepted");}catch(java.io.IOException expected){}
        TargetImport.Result search=TargetImport.parse("https://www.google.com/maps/search/?api=1&query=Camping+Parktherme");
        t("Camping Parktherme".equals(LinkResolver.resolvePage(search.shortLink,search.hint,u->new LinkResolver.Response(200,null,""),v->{}).lookup),"lookup");
        t("Wien".equals(TargetImport.parse("geo:0,0?q=Wien").lookup),"geo address lookup");
        for(String bad:new String[]{"geo:91,0","https://www.google.com/maps/@46,15,12z","https://www.google.com/maps/dir/1,2/3,4/@5,6,12z","https://www.google.com/maps/place/Two/data=!3d46!4d15!3d47!4d16","https://openstreetmap.org/#map=12/46/15","https://maps.apple.com/?ll=46,15","https://maps.app.goo.gl.evil.invalid/test","https://maps.app.goo.gl@evil.invalid/test","https://maps.google.com/?q=46,15\nhttps://maps.google.com/?q=47,16","45,10\n46,15"})rejected(bad);
        t(Protocol.encode(Destination.reference()).length==126,"unchanged scheme");
        System.out.println("PASS: Google-Kurzlink/Legacy, Weiterleitungen, Text und Namensübernahme, Ortsmarker vs. Kamera-Mittelpunkt, Google-Zielroute, Geo, OSM, OsmAnd, Waze, Apple Maps, GPS-Text, sicherer Adress-Fallback, Ablehnung mehrdeutiger und fremder Links.");
    }
}
