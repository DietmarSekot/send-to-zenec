package at.zenec.sendto;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

/** Maps-only HTTPS resolution, controlled redirects and structured metadata; no JavaScript or consent bypass. */
final class LinkResolver {
    interface RedirectFetcher { URI redirect(URI current) throws IOException; }
    interface Fetcher { Response get(URI current) throws IOException; }
    static final class Response {
        final int code;final String location,html;
        Response(int status,String l,String text){code=status;location=l;html=text;}
    }
    static URI normalize(URI base,String raw) throws IOException {
        if(raw==null||raw.trim().isEmpty())return null;
        String data=raw.trim();
        if(data.length()>16384)throw new IOException("Weiterleitungsadresse zu lang.");
        try{
            if(data.startsWith("intent://")){
                int p=data.indexOf("#Intent;");if(p<0)return null;
                String[] fields=data.substring(p+8).split(";");
                for(String f:fields)if(f.startsWith("S.browser_fallback_url=")){
                    URI fallback=URI.create(TargetImport.decode(f.substring("S.browser_fallback_url=".length())));
                    if(TargetImport.allowedGoogleUrl(fallback))return fallback;
                }
                boolean secure=false;for(String f:fields)if(f.equals("scheme=https"))secure=true;
                if(!secure)return null;
                data="https://"+data.substring("intent://".length(),p);
            }
            return base.resolve(URI.create(data));
        }catch(Exception ex){throw new IOException("Ungültige Maps-Weiterleitung.");}
    }
    private static URI nested(URI u)throws IOException{
        String raw=u.getRawQuery();
        if(raw==null)return null;
        String[] keys=TargetImport.shortHost(u)?new String[]{"link","deep_link_id","afl","ofl"}:
            "/url".equals(u.getPath())?new String[]{"url","q"}:new String[]{};
        for(String key:keys){
            String value=TargetImport.query(raw,key);
            if(value==null)continue;
            URI target=normalize(u,value);
            if(target!=null&&TargetImport.allowedGoogleUrl(target))return target;
        }
        return null;
    }
    private static boolean consent(URI u){
        return u!=null&&u.getHost()!=null&&"consent.google.com".equalsIgnoreCase(u.getHost())&&"https".equalsIgnoreCase(u.getScheme());
    }
    private static boolean redirect(int code){return code==301||code==302||code==303||code==307||code==308;}
    private static String locationLabel(URI u){
        String host=u.getHost(),p=u.getPath();
        if(p==null)return host; if(TargetImport.shortHost(u))return host+" / Kurzlink";
        if(p.startsWith("/maps/place/"))return host+" / maps/place";
        return host+" / Kartenlink";
    }
    private static TargetImport.Result fallback(TargetImport.Result known,String hint,String reason,Consumer<String> log)throws IOException {
        log.accept(reason);
        if(known!=null&&known.lookup!=null&&!known.lookup.trim().isEmpty())return known;
        String name=TargetImport.cleanHint(hint);
        if(!name.isEmpty())return TargetImport.Result.lookup(name,name,"Google Maps geteilter Ortsname");
        throw new IOException(reason);
    }
    static TargetImport.Result resolvePage(URI start,String hint,Fetcher fetcher,Consumer<String> log)throws IOException{
        if(!TargetImport.allowedGoogleUrl(start))throw new IOException("Kein zulässiger Google-Maps-HTTPS-Link.");
        URI current=start;Set<URI> visited=new HashSet<>();TargetImport.Result known=null;long deadline=System.nanoTime()+27_000_000_000L;
        for(int i=0;i<7;i++){
            if(System.nanoTime()>deadline)return fallback(known,hint,"Zeitlimit der Maps-Auflösung erreicht.",log);
            if(!TargetImport.allowedGoogleUrl(current))throw new IOException("Weiterleitung außerhalb von Google Maps blockiert.");
            if(!visited.add(current))return fallback(known,hint,"Google-Weiterleitungsschleife.",log);
            log.accept("Maps-Auflösung Schritt "+(i+1)+": "+locationLabel(current));
            URI wrapper=nested(current);if(wrapper!=null){current=wrapper;continue;}
            if(!TargetImport.shortHost(current)&&!"/url".equals(current.getPath())){
                try{
                    TargetImport.Result r=TargetImport.web(current,hint);
                    if(r.destination!=null){log.accept("Eindeutiger GPS-Zielpunkt aus URL.");return r;}
                    if(r.lookup!=null&&!r.lookup.trim().isEmpty())known=r;
                }catch(IllegalArgumentException ex){
                    log.accept("Kein exakter GPS-Zielpunkt in der URL.");
                    if(!GoogleMapsPage.dedicatedPlace(current))return fallback(known,hint,ex.getMessage(),log);
                }
            }
            Response response;
            try{response=fetcher.get(current);}
            catch(IOException ex){return fallback(known,hint,"Maps-Abruf fehlgeschlagen: "+ex.getMessage(),log);}
            log.accept("Maps HTTP "+response.code);
            if(redirect(response.code)){
                URI next=normalize(current,response.location);
                // Do not submit a Google consent form or circumvent it. Use the already parsed address.
                if(consent(next))return fallback(known,hint,"Google zeigt eine Zustimmungsseite; stattdessen Adressumrechnung.",log);
                if(next==null||!TargetImport.allowedGoogleUrl(next))throw new IOException("Nicht zugelassene Google-Weiterleitung.");
                current=next;continue;
            }
            if(response.code==200&&response.html!=null){
                GoogleMapsPage.Result page=GoogleMapsPage.parse(current,response.html);
                Destination pin=page.unique();
                if(pin!=null){
                    String label=TargetImport.first(pin.name,known==null?null:known.hint,page.name,hint);
                    String address=TargetImport.first(pin.address,page.address,known==null?null:known.lookup);
                    log.accept("Eindeutige markierte GPS-Koordinaten aus strukturierten Seitendaten.");
                    return TargetImport.Result.target(new Destination(pin.latitude,pin.longitude,label,address),"Google Maps Zielmarkierung (HTML-Metadaten)");
                }
                List<URI> next=new ArrayList<>();
                for(URI u:page.links){
                    if(visited.contains(u))continue;
                    try{
                        TargetImport.Result parsed=TargetImport.web(u,hint);
                        if(parsed.destination!=null){next.add(u);continue;}
                        if(parsed.lookup!=null&&known==null)known=parsed;
                    }catch(Exception ignored){}
                    next.add(u);
                }
                if(next.size()==1){current=next.get(0);continue;}
                if(known==null&&page.address!=null)known=TargetImport.placeLookup(page.address,page.name,"Google Maps strukturierte Adresse");
                if(known==null&&page.name!=null)known=TargetImport.Result.lookup(page.name,page.name,"Google Maps Ortsname");
                return fallback(known,hint,page.pins.size()>1?"Mehrdeutige GPS-Markierungen; keine Koordinaten geraten.":"Keine eindeutigen GPS-Daten in der Maps-Seite.",log);
            }
            return fallback(known,hint,"Keine nutzbaren Maps-Koordinaten (HTTP "+response.code+").",log);
        }
        return fallback(known,hint,"Zu viele Maps-Weiterleitungen.",log);
    }
    static TargetImport.Result resolve(URI start,String hint,RedirectFetcher fetcher)throws IOException{
        return resolvePage(start,hint,current->{
            URI u=fetcher.redirect(current);return u==null?new Response(200,null,""):new Response(302,u.toString(),null);
        },s->{});
    }
    static TargetImport.Result resolveOnline(URI start,String hint,Consumer<String> log)throws IOException{
        return resolvePage(start,hint,current->{
            HttpURLConnection c=(HttpURLConnection)current.toURL().openConnection();
            try{
                c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);
                c.setRequestMethod("GET");c.setUseCaches(false);
                c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 Chrome/130.0.0.0 Mobile Safari/537.36");
                c.setRequestProperty("Accept","text/html,application/xhtml+xml");
                int code=c.getResponseCode();
                if(redirect(code))return new Response(code,c.getHeaderField("Location"),null);
                if(code!=200)return new Response(code,null,null);
                String ct=c.getContentType();if(ct!=null&&!ct.toLowerCase(Locale.ROOT).contains("html"))return new Response(code,null,null);
                try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[8192];int n;long until=System.nanoTime()+7_000_000_000L;
                    while((n=in.read(buf))!=-1){
                        if(out.size()+n>1_800_000||System.nanoTime()>until)break;
                        out.write(buf,0,n);
                    }
                    return new Response(code,null,new String(out.toByteArray(),StandardCharsets.UTF_8));
                }
            }finally{c.disconnect();}
        },log);
    }
}
