package at.zenec.sendto;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Offline target extraction. Never interprets a map viewport as a waypoint. */
final class TargetImport {
    static final class Result {
        final Destination destination;final URI shortLink;final String lookup,hint,source;
        Result(Destination d,URI link,String q,String h,String s){destination=d;shortLink=link;lookup=q;hint=h;source=s;}
        static Result target(Destination d,String s){return new Result(d,null,null,null,s);}
        static Result link(URI u,String hint){return new Result(null,u,null,hint,"Google Maps Online-Auflösung");}
        static Result lookup(String q,String s){return new Result(null,null,q,null,s);}
        static Result lookup(String q,String name,String s){return new Result(null,null,q,name,s);}
    }
    private static final String NUM="[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)";
    private static final Pattern COORD=Pattern.compile("^\\s*("+NUM+")\\s*[,;]\\s*("+NUM+")\\s*(?:\\((.*)\\))?\\s*$",Pattern.DOTALL);
    private static final Pattern PLACE_PIN=Pattern.compile("!3d("+NUM+")!4d("+NUM+")(?=!|/|$|[?#&])");
    private static final Pattern URL=Pattern.compile("(?i)https?://[^\\s<>\\u0000-\\u001f]+");
    private static final Pattern GEO_LINE=Pattern.compile("(?im)^\\s*((?:geo:|google\\.navigation:)[^\\r\\n]+)\\s*$");
    private static final Pattern GPS_LINE=Pattern.compile("(?im)^\\s*(?:GPS(?:-Koordinaten)?|Koordinaten|Coordinates|Lat/Lon)\\s*:\\s*([^\\r\\n]+)\\s*$");
    private static final Pattern SEPARATE=Pattern.compile("(?is)(?:^|\\n)\\s*(?:Breitengrad|Latitude|Lat)\\s*[:=]\\s*("+NUM+")\\s*[,;\\n]\\s*(?:Längengrad|Longitude|Lon|Lng)\\s*[:=]\\s*("+NUM+")\\s*$");
    private static final Set<String> GOOGLE_DOMAINS=new HashSet<>(Arrays.asList("google.com","google.at","google.de","google.ch","google.fr","google.it","google.co.uk","google.es","google.nl","google.be","google.cz","google.pl","google.hr","google.si","google.sk","google.hu","google.pt","google.ca","google.com.au","google.co.nz"));
    static String decode(String s){
        try{return URLDecoder.decode(s,StandardCharsets.UTF_8.name());}
        catch(Exception e){throw new IllegalArgumentException("Ungültige URL-Kodierung.");}
    }
    static String query(String q,String key){
        if(q==null)return null;
        for(String param:q.split("&",-1)){
            int equal=param.indexOf('=');
            if(equal>=0&&decode(param.substring(0,equal)).equalsIgnoreCase(key))return decode(param.substring(equal+1));
        }
        return null;
    }
    static String first(String... values){for(String v:values)if(v!=null&&!v.trim().isEmpty())return v.trim();return null;}
    static String cleanHint(String value){
        if(value==null)return "";
        String s=value.replaceAll("(?m)^\\s*(?:https?://|geo:|google\\.navigation:).*$","").trim();
        if(s.length()>240||s.matches("(?i)^(?:Google Maps|Google Maps-Link|Shared via.*|Get directions.*|Route.*)$"))return "";
        return s.replaceAll("\\s*\\r?\\n\\s*",", ");
    }
    static Destination coordsOrNull(String value,String hint){
        if(value==null)return null;
        String v=value.trim();
        // Google loc: may separate decimal latitude and longitude by whitespace or comma.
        if(v.regionMatches(true,0,"loc:",0,4)){
            v=v.substring(4).trim();
            Matcher loc=Pattern.compile("^("+NUM+")\\s+("+NUM+")$").matcher(v);
            if(loc.matches())v=loc.group(1)+","+loc.group(2);
        }
        Matcher m=COORD.matcher(v);if(!m.matches())return null;
        String label=first(m.group(3),cleanHint(hint));
        return new Destination(m.group(1),m.group(2),label,"");
    }
    private static Destination addHint(Destination d,String hint) {
        String label=first(d.name,cleanHint(hint));
        return new Destination(d.latitude,d.longitude,label,d.address);
    }
    static boolean googleHost(String host){
        if(host==null)return false;String h=host.toLowerCase(Locale.ROOT);
        if(h.startsWith("www."))h=h.substring(4);
        else if(h.startsWith("maps."))h=h.substring(5);
        return GOOGLE_DOMAINS.contains(h);
    }
    static boolean shortHost(URI u){
        String h=u.getHost();String p=u.getPath();
        return h!=null&&(h.equalsIgnoreCase("maps.app.goo.gl")||
            (h.equalsIgnoreCase("goo.gl")&&p!=null&&p.startsWith("/maps/")));
    }
    static boolean allowedGoogleUrl(URI u){
        if(u==null||!"https".equalsIgnoreCase(u.getScheme())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return false;
        if(shortHost(u))return true;
        if(!googleHost(u.getHost()))return false;
        String host=u.getHost().toLowerCase(Locale.ROOT),p=u.getPath()==null?"":u.getPath();
        return host.startsWith("maps.")||p.equals("/maps")||p.startsWith("/maps/")||p.equals("/url");
    }
    static Result placeLookup(String value,String hint,String src){
        String full=value==null?"":value.trim(), label=cleanHint(hint);
        if(label.length()>0&&full.regionMatches(true,0,label,0,label.length())&&full.length()>label.length()&&full.charAt(label.length())==','){
            String address=full.substring(label.length()+1).trim();
            if(address.matches("(?s).*\\d.*"))return Result.lookup(address,label,src);
        }
        // Google place links commonly contain "POI, street + number, postal code city".
        int comma=full.indexOf(',');
        if(comma>0){
            String first=full.substring(0,comma).trim(), rest=full.substring(comma+1).trim();
            if(!first.matches("(?s).*\\d.*")&&rest.matches("(?s).*\\d.*")&&rest.matches("(?s).*,\\s*\\d{4,6}\\s+.*"))
                return Result.lookup(rest,first,src);
        }
        return Result.lookup(full,label.isEmpty()?null:label,src);
    }
    private static Result explicitOrLookup(String value,String hint,String src) {
        if(value==null||value.trim().isEmpty())throw new IllegalArgumentException("Keine eindeutige Zielangabe im Link.");
        Destination d=coordsOrNull(value,hint);
        if(d!=null)return Result.target(d,src);
        return Result.lookup(value.trim(),src);
    }
    private static Result geo(String text,String hint){
        String rest=text.substring(4);int k=rest.indexOf('?');
        String base=k<0?rest:rest.substring(0,k);
        String q=k<0?null:query(rest.substring(k+1),"q");
        if(q!=null&&!q.trim().isEmpty())return explicitOrLookup(q,hint,"Geo-URI");
        int sep=base.indexOf(';');if(sep>=0)base=base.substring(0,sep);
        Destination d=coordsOrNull(decode(base),hint);
        if(d==null)throw new IllegalArgumentException("Ungültige Geo-Koordinaten.");
        return Result.target(d,"Geo-URI");
    }
    private static URI uri(String text){
        try{return URI.create(text);}catch(Exception e){throw new IllegalArgumentException("Ungültiger Kartenlink.");}
    }
    private static String cleanUrl(String text){
        while(text.endsWith(".")||text.endsWith(",")||text.endsWith(";"))text=text.substring(0,text.length()-1);
        while(text.endsWith(")")&&count(text,')')>count(text,'('))text=text.substring(0,text.length()-1);
        return text;
    }
    private static int count(String s,char c){int n=0;for(int i=0;i<s.length();i++)if(s.charAt(i)==c)n++;return n;}
    static Result web(URI u,String hint){
        if(u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IllegalArgumentException("Kartenlink mit unzulässiger Adresse.");
        String h=u.getHost(),p=u.getPath()==null?"":u.getPath(),q=u.getRawQuery();
        if(h==null)throw new IllegalArgumentException("Ungültiger Kartenlink.");
        h=h.toLowerCase(Locale.ROOT);
        if(shortHost(u)){
            if(!"https".equalsIgnoreCase(u.getScheme()))throw new IllegalArgumentException("Nur HTTPS-Kurzlinks werden aufgelöst.");
            return Result.link(u,cleanHint(hint));
        }
        if(googleHost(h)&&(h.startsWith("maps.")||p.equals("/maps")||p.startsWith("/maps/"))){
            if(p.contains("/dir/")||p.equals("/maps/dir")||query(q,"daddr")!=null||query(q,"destination")!=null){
                String dest=first(query(q,"destination"),query(q,"daddr"));
                if(dest!=null)return explicitOrLookup(dest,hint,"Google Maps Route – Ziel");
                throw new IllegalArgumentException("Routenlink ohne eindeutiges GPS-Ziel. Bitte Zielort separat teilen.");
            }
            String explicit=first(query(q,"query"),query(q,"q"),query(q,"destination"));
            Destination direct=coordsOrNull(explicit,hint);
            if(direct!=null)return Result.target(direct,"Google Maps");
            boolean place=p.startsWith("/maps/place/")||p.startsWith("/maps/search/");
            String placeName=null;
            if(place){
                String rest=p.substring(p.indexOf('/',6)+1);
                int slash=rest.indexOf('/');String firstPart=slash<0?rest:rest.substring(0,slash);
                placeName=first(firstPart.replace('+',' '),explicit);
                Destination placeCoordinates=coordsOrNull(firstPart,null);
                if(placeCoordinates!=null)return Result.target(addHint(placeCoordinates,hint),"Google Maps Zielpunkt");
                // Google Maps place pin data; reject multiple different pairs.
                String decoded=p+(q==null?"":"?"+decode(q))+(u.getFragment()==null?"":"#"+u.getFragment());
                Matcher m=PLACE_PIN.matcher(decoded);Destination unique=null;
                while(m.find()){
                    Destination d=new Destination(m.group(1),m.group(2),first(placeName,hint),"");
                    if(unique!=null&&(Double.compare(unique.lat,d.lat)!=0||Double.compare(unique.lon,d.lon)!=0))
                        throw new IllegalArgumentException("Mehrere mögliche Zielpunkte im Kartenlink. Bitte GPS-Koordinaten direkt teilen.");
                    unique=d;
                }
                if(unique!=null)return Result.target(unique,"Google Maps Ortsmarkierung");
            }
            if(first(explicit,placeName)!=null)return placeLookup(first(explicit,placeName),hint,"Google Maps Adresse/Ortsname");
            String fallback=cleanHint(hint);
            if(!fallback.isEmpty()&&!p.contains("/@"))return Result.lookup(fallback,"Google Maps – geteilter Ortsname");
            throw new IllegalArgumentException("Google-Maps-Link enthält keinen eindeutig markierten Zielpunkt. Kartenmittelpunkte (@lat,lon) werden nicht als Ziel geraten.");
        }
        if(h.equals("openstreetmap.org")||h.equals("www.openstreetmap.org")){
            String a=query(q,"mlat"),b=query(q,"mlon");
            if(a!=null&&b!=null)return Result.target(new Destination(a,b,cleanHint(hint),""),"OpenStreetMap Markierung");
            throw new IllegalArgumentException("OpenStreetMap-Link ohne markierte Zielkoordinaten.");
        }
        if(h.equals("osmand.net")||h.equals("www.osmand.net")){
            String pin=query(q,"pin");if(pin!=null)return explicitOrLookup(pin,hint,"OsmAnd");
            throw new IllegalArgumentException("OsmAnd-Link ohne Zielmarkierung.");
        }
        if(h.equals("waze.com")||h.equals("www.waze.com")){
            String ll=query(q,"ll");if(ll!=null)return explicitOrLookup(ll,hint,"Waze");
            String text=query(q,"q");if(text!=null)return explicitOrLookup(text,hint,"Waze");
        }
        if(h.equals("maps.apple.com")){
            String dest=query(q,"daddr");if(dest!=null)return explicitOrLookup(dest,hint,"Apple Maps Ziel");
            String query=query(q,"q"),ll=query(q,"ll");
            if(ll!=null&&query!=null&&!query.isEmpty()){
                Destination d=coordsOrNull(ll,query);if(d!=null)return Result.target(d,"Apple Maps Markierung");
            }
            if(query!=null)return explicitOrLookup(query,hint,"Apple Maps");
        }
        throw new IllegalArgumentException("Dieser Kartenlink enthält kein unterstütztes Zielkoordinatenformat. Bitte Koordinaten teilen oder die Adresse suchen.");
    }
    private static Result withHint(Result r,String hint){
        if(r.destination!=null)return Result.target(addHint(r.destination,hint),r.source);
        if(r.shortLink!=null)return Result.link(r.shortLink,first(r.hint,hint));
        return r;
    }
    static Result parse(String input) {
        if(input==null||input.trim().isEmpty())throw new IllegalArgumentException("Keine Zieldaten übergeben.");
        String text=input.trim();if(text.length()>16384)throw new IllegalArgumentException("Zieldaten zu lang.");
        String lower=text.toLowerCase(Locale.ROOT);
        if(lower.startsWith("geo:")&&!text.contains("\n"))return geo(text,null);
        if(lower.startsWith("google.navigation:")&&!text.contains("\n")){
            String rest=text.substring("google.navigation:".length());if(rest.startsWith("?"))rest=rest.substring(1);
            return explicitOrLookup(query(rest,"q"),null,"Android-Navigation");
        }
        Matcher geos=GEO_LINE.matcher(text);
        if(geos.find()){
            String found=geos.group(1).trim();
            if(geos.find())throw new IllegalArgumentException("Mehrere Navigationsziele im geteilten Text.");
            return withHint(parse(found),cleanHint(text.replace(found,"")));
        }
        Matcher urls=URL.matcher(text);LinkedHashSet<String> matches=new LinkedHashSet<>();
        while(urls.find())matches.add(cleanUrl(urls.group()));
        if(matches.size()>1)throw new IllegalArgumentException("Mehrere Links im geteilten Text. Bitte genau ein Ziel teilen.");
        if(matches.size()==1){
            String url=matches.iterator().next();
            String hint=cleanHint(text.replace(url,""));
            URI u=uri(url);
            // Google wrapper or unresolved place reference: let the controlled online resolver inspect it.
            if(allowedGoogleUrl(u)){
                if(shortHost(u)||"/url".equals(u.getPath()))return Result.link(u,hint);
                try{
                    Result r=web(u,hint);
                    if(r.destination!=null)return r;
                    return Result.link(u,first(hint,r.hint));
                }catch(IllegalArgumentException ex){
                    if(GoogleMapsPage.dedicatedPlace(u))return Result.link(u,hint);
                    throw ex;
                }
            }
            return web(u,hint);
        }
        Destination direct=coordsOrNull(text,null);
        if(direct!=null)return Result.target(direct,"GPS-Koordinaten");
        Matcher gps=GPS_LINE.matcher(text);
        if(gps.find()){
            String part=gps.group(1);if(gps.find())throw new IllegalArgumentException("Mehrere GPS-Zeilen.");
            Destination d=coordsOrNull(part,cleanHint(text.replace(part,"").replaceAll("(?im)^\\s*(GPS(?:-Koordinaten)?|Koordinaten|Coordinates|Lat/Lon)\\s*:\\s*$","")));
            if(d!=null)return Result.target(d,"GPS-Text");
            throw new IllegalArgumentException("Kein eindeutig lesbares Koordinatenpaar in der GPS-Zeile.");
        }
        Matcher sep=SEPARATE.matcher(text);
        if(sep.find())return Result.target(new Destination(sep.group(1),sep.group(2),"",""),"GPS-Text");
        // Common share: name line followed by a single coordinate line.
        Destination found=null;String foundLine="";
        for(String line:text.split("\\r?\\n")){
            Destination d=coordsOrNull(line.trim(),null);
            if(d!=null){if(found!=null)throw new IllegalArgumentException("Mehrere GPS-Koordinaten im Text.");found=d;foundLine=line;}
        }
        if(found!=null)return Result.target(addHint(found,text.replace(foundLine,"")),"GPS-Text");
        if(text.length()<=300&&text.matches("(?s).*\\p{L}.*"))return Result.lookup(text.replaceAll("\\s+"," "),"Ortsname / Adresse");
        throw new IllegalArgumentException("Keine eindeutigen GPS-Koordinaten gefunden.");
    }
}
