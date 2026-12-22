package at.zenec.sendto;
import java.net.URI;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class MapsResolutionTest {
    static void t(boolean b,String m){if(!b)throw new AssertionError(m);}
    static LinkResolver.Response redirect(String url){return new LinkResolver.Response(302,url,null);}
    static LinkResolver.Response html(String body){return new LinkResolver.Response(200,null,body);}
    public static void main(String[] args)throws Exception{
        String pub="Example Place\nhttps://maps.app.goo.gl/exampleTestLink";
        URI expanded=URI.create("https://www.google.com/maps/place/Example+Place,+Musterstra%C3%9Fe+23,+1234+Musterstadt/data=!4m2!3m1!1s0x1234:0x5678!18m1!1e1?entry=gps");
        TargetImport.Result r=TargetImport.parse(pub);
        AtomicInteger n=new AtomicInteger();
        List<String> report=new ArrayList<>();
        TargetImport.Result pubResult=LinkResolver.resolvePage(r.shortLink,r.hint,u->{
            n.incrementAndGet();
            if(TargetImport.shortHost(u))return redirect(expanded.toString());
            if(u.equals(expanded))return redirect("https://consent.google.com/m?continue=anything");
            throw new AssertionError("Unexpected fetch "+u);
        },report::add);
        t(n.get()==2&&pubResult.destination==null&&"Example Place".equals(pubResult.hint)&&"Musterstraße 23, 1234 Musterstadt".equals(pubResult.lookup),"mock shortlink -> exact address; no fabricated GPS");
        t(report.stream().anyMatch(x->x.contains("Zustimmungsseite")),"consent stop");
        TargetImport.Result pin=LinkResolver.resolvePage(r.shortLink,r.hint,u->{
            if(TargetImport.shortHost(u))return redirect(expanded.toString());
            return html("<html><head><meta property='og:title' content='Example Place - Google Maps'/>"+
                "<meta property='og:image' content='https://maps.googleapis.com/maps/api/staticmap?center=0,0&amp;markers=color:red%7C48.21,13.49'/>"+
                "</head></html>");
        },x->{});
        t(pin.destination!=null&&pin.destination.lat==48.21&&pin.destination.lon==13.49,"explicit static marker only (synthetic test coordinates)");
        TargetImport.Result canonical=LinkResolver.resolvePage(r.shortLink,r.hint,u->{
            if(TargetImport.shortHost(u))return html("<html><head><meta http-equiv='refresh' content='0; url=https://maps.google.com/?q=46.6872,15.975667'></head></html>");
            throw new AssertionError("Exact coordinate should stop without network");
        },x->{});
        t(canonical.destination!=null&&canonical.destination.lat==46.6872,"meta refresh");
        TargetImport.Result mixed=LinkResolver.resolvePage(expanded,"Example Place",u->html(
            "<head><meta property='og:image' content='https://maps.googleapis.com/maps/api/staticmap?center=48.22,13.49'></head>"+
            "<script type='application/ld+json'>{\"@type\":\"Restaurant\",\"name\":\"Example Place\",\"geo\":{\"@type\":\"GeoCoordinates\",\"latitude\":48.2,\"longitude\":13.4}}</script>"),x->{});
        t(mixed.destination!=null&&mixed.destination.lat==48.2&&mixed.destination.lon==13.4,"JSON-LD");
        TargetImport.Result viewport=LinkResolver.resolvePage(expanded,"Example Place",u->html(
            "<head><meta property='og:image' content='https://maps.googleapis.com/maps/api/staticmap?center=48.22,13.49'></head>"),x->{});
        t(viewport.destination==null&&viewport.lookup.contains("Musterstraße"),"viewport never target");
        TargetImport.Result wrapped=LinkResolver.resolvePage(URI.create("https://maps.app.goo.gl/?link=https%3A%2F%2Fmaps.google.com%2F%3Fq%3D46.6872%2C15.975667"),"",
            u->{throw new AssertionError("Embedded explicit target should not need online request");},x->{});
        t(wrapped.destination!=null&&wrapped.destination.lat==46.6872,"embedded dynamic link");
        URI intent=LinkResolver.normalize(expanded,"intent://maps.google.com/?q=46.6872,15.975667#Intent;scheme=https;package=com.google.android.apps.maps;end");
        t(TargetImport.web(intent,"").destination.lat==46.6872,"Android intent wrapper");
        t(TargetImport.web(URI.create("https://maps.google.com/?q=loc%3A46.6872+15.975667"),null).destination.lon==15.975667,"loc: coordinate conversion");
        TargetImport.Result two=LinkResolver.resolvePage(expanded,"Example Place",u->html("<head><meta name='geo.position' content='48.2;13.4'><meta property='og:image' content='https://maps.googleapis.com/maps/api/staticmap?markers=48.3,13.5'></head>"),x->{});
        t(two.destination==null&&two.lookup!=null,"conflicting metadata not sent");
        System.out.println("PASS: mock shortlink redirect -> extracted postal address; consent preserved; URL wrappers; HTML target metadata; camera center rejected; multiple coordinates not guessed.");
    }
}
