package at.zenec.sendto;

import java.net.URI;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Conservative extraction from explicitly labelled Maps HTML metadata, never executable scripts or viewport. */
final class GoogleMapsPage {
    private static final Pattern TAG=Pattern.compile("(?is)<(meta|link)\\b((?:[^>\"']|\"[^\"]*\"|'[^']*')*)>");
    private static final Pattern ATTR=Pattern.compile("(?is)([a-z_:][-a-z0-9_:.]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))");
    private static final Pattern JSON_LD=Pattern.compile("(?is)<script\\b([^>]*)>(.*?)</script\\s*>");
    static boolean dedicatedPlace(URI u){
        String p=u.getPath()==null?"":u.getPath(),q=u.getRawQuery();
        return p.startsWith("/maps/place/")||TargetImport.query(q,"cid")!=null||TargetImport.query(q,"ftid")!=null||
            TargetImport.query(q,"query_place_id")!=null;
    }
    static String entities(String in){
        if(in==null)return null;
        String s=in.replace("&quot;","\"").replace("&apos;","'").replace("&#39;","'").replace("&lt;","<").replace("&gt;",">").replace("&amp;","&");
        Matcher m=Pattern.compile("&#(x[0-9a-fA-F]+|[0-9]+);").matcher(s);StringBuffer out=new StringBuffer();
        while(m.find()){
            String replacement=m.group();
            try{String n=m.group(1);int v=n.startsWith("x")?Integer.parseInt(n.substring(1),16):Integer.parseInt(n);if(Character.isValidCodePoint(v))replacement=new String(Character.toChars(v));}catch(Exception ignored){}
            m.appendReplacement(out,Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);return out.toString();
    }
    private static Map<String,String> attrs(String tag){
        Map<String,String> values=new HashMap<>();Matcher m=ATTR.matcher(tag);
        while(m.find())values.put(m.group(1).toLowerCase(Locale.ROOT),entities(TargetImport.first(m.group(2),m.group(3),m.group(4))));
        return values;
    }
    private static String label(String s){
        if(s==null)return null;s=s.replaceFirst("(?i)\\s*[-–·|]\\s*Google Maps\\s*$","").trim();
        if(s.isEmpty()||s.equalsIgnoreCase("Google Maps")||s.length()>240||s.matches("(?is).*find local businesses.*|.*view maps and get driving directions.*"))return null;
        return s;
    }
    static final class Result {
        final List<URI> links=new ArrayList<>();
        final List<Destination> pins=new ArrayList<>();
        String name,address;
        Destination unique(){
            Destination result=null;
            for(Destination d:pins){
                if(result!=null&&(Math.abs(result.lat-d.lat)>1e-6||Math.abs(result.lon-d.lon)>1e-6))return null;
                if(result==null)result=d;
                else if(result.address.isEmpty()&&!d.address.isEmpty())result=d;
            }
            return result;
        }
    }
    private static void addPin(Result r,String a,String b,String name,String address){
        if(a==null||b==null)return;
        try{r.pins.add(new Destination(a,b,name,address));}catch(Exception ignored){}
    }
    private static void addLink(Result result,URI current,String raw){
        if(raw==null||raw.length()>16000)return;
        try{
            URI u=LinkResolver.normalize(current,raw);
            if(u!=null&&TargetImport.allowedGoogleUrl(u)&&!u.equals(current)&&!result.links.contains(u))result.links.add(u);
        }catch(Exception ignored){}
    }
    private static void staticMarker(Result out,URI current,String value,String name){
        if(value==null)return;
        try{
            URI u=current.resolve(value);String host=u.getHost(),p=u.getPath();
            if(!"https".equalsIgnoreCase(u.getScheme())||host==null||p==null||
                !(TargetImport.googleHost(host)||host.equalsIgnoreCase("maps.googleapis.com"))||!p.endsWith("/staticmap"))return;
            // Do not accept center=; an actual markers= coordinate is required.
            String q=u.getRawQuery(),mark=null;int markerCount=0;
            if(q==null)return;
            for(String token:q.split("&")){
                int k=token.indexOf('=');if(k>0&&TargetImport.decode(token.substring(0,k)).equals("markers")){markerCount++;mark=TargetImport.decode(token.substring(k+1));}
            }
            if(markerCount!=1||mark==null)return;
            Destination unique=null;
            for(String part:mark.split("\\|")){
                if(part.contains(":"))continue;
                Destination d=TargetImport.coordsOrNull(part,name);
                if(d!=null){if(unique!=null)return;unique=d;}
                else return;
            }
            if(unique!=null)out.pins.add(unique);
        }catch(Exception ignored){}
    }
    private static String postal(Object address){
        if(address instanceof String)return label((String)address);
        if(!(address instanceof JSONObject))return null;
        JSONObject a=(JSONObject)address;List<String> pieces=new ArrayList<>();
        for(String key:new String[]{"streetAddress","postalCode","addressLocality","addressRegion","addressCountry"}){
            String v=a.optString(key,"").trim();if(!v.isEmpty()&&!v.startsWith("{"))pieces.add(v);
        }return pieces.isEmpty()?null:String.join(", ",pieces);
    }
    private static void structured(Object node,Result r,int depth){
        if(depth>18||r.pins.size()>16)return;
        if(node instanceof JSONArray){
            JSONArray arr=(JSONArray)node;for(int i=0;i<Math.min(arr.length(),100);i++)structured(arr.opt(i),r,depth+1);
        }else if(node instanceof JSONObject){
            JSONObject o=(JSONObject)node;
            JSONObject geo=o.optJSONObject("geo");String name=label(o.optString("name",null)),address=postal(o.opt("address"));
            if(geo!=null&&(name!=null||address!=null)&&geo.opt("latitude")!=null&&geo.opt("longitude")!=null){
                addPin(r,geo.optString("latitude",null),geo.optString("longitude",null),name,address);
                if(r.name==null)r.name=name;if(r.address==null)r.address=address;
            }
            // Only descend into structured entities, not arbitrary scripts or numeric arrays.
            for(String key:new String[]{"@graph","mainEntity","mainEntityOfPage","itemListElement","item","location"})if(o.has(key))structured(o.opt(key),r,depth+1);
        }
    }
    static Result parse(URI current,String html){
        Result r=new Result();if(html==null||html.isEmpty())return r;
        // Limit metadata matching to the real head (outside script contents). JSON-LD is parsed separately.
        String head=html;Matcher end=Pattern.compile("(?i)</head\\s*>").matcher(head);
        if(end.find())head=head.substring(0,end.start());
        head=head.replaceAll("(?is)<script\\b[^>]*>.*?</script\\s*>","").replaceAll("(?s)<!--.*?-->","");
        Map<String,Set<String>> meta=new HashMap<>();List<String> images=new ArrayList<>();
        Matcher tags=TAG.matcher(head);
        while(tags.find()){
            Map<String,String> a=attrs(tags.group(2));
            if(tags.group(1).equalsIgnoreCase("link")){
                if("canonical".equalsIgnoreCase(a.get("rel")))addLink(r,current,a.get("href"));
                continue;
            }
            String key=TargetImport.first(a.get("property"),a.get("name"),a.get("itemprop"));
            String content=a.get("content");
            if(key!=null&&content!=null){
                key=key.toLowerCase(Locale.ROOT);meta.computeIfAbsent(key,k->new LinkedHashSet<>()).add(content);
                if(key.equals("og:url")||key.equals("al:android:url"))addLink(r,current,content);
                if(key.equals("og:image")||key.equals("twitter:image"))images.add(content);
            }
            if("refresh".equalsIgnoreCase(a.get("http-equiv"))&&content!=null){
                Matcher m=Pattern.compile("(?i)^\\s*\\d+(?:\\.\\d+)?\\s*;\\s*url\\s*=\\s*(.+?)\\s*$").matcher(content);
                if(m.matches())addLink(r,current,m.group(1).replaceFirst("^['\"]|['\"]$",""));
            }
        }
        r.name=label(single(meta,"og:title","name"));
        if(!dedicatedPlace(current))return r;
        String position=single(meta,"geo.position");
        if(position!=null)try{
            Destination d=TargetImport.coordsOrNull(position,r.name);if(d!=null)r.pins.add(d);
        }catch(Exception ignored){}
        String a=single(meta,"place:location:latitude","latitude"),b=single(meta,"place:location:longitude","longitude");
        addPin(r,a,b,r.name,null);
        for(String image:images)staticMarker(r,current,image,r.name);
        Matcher scripts=JSON_LD.matcher(html);int count=0;
        while(scripts.find()&&count<12){
            Map<String,String> att=attrs(scripts.group(1));
            if(!"application/ld+json".equalsIgnoreCase(att.get("type")))continue;
            count++;String data=scripts.group(2).trim();
            if(data.length()>300000)continue;
            try{structured(new JSONTokener(data).nextValue(),r,0);}catch(Exception ignored){}
        }
        return r;
    }
    private static String single(Map<String,Set<String>> map,String... keys){
        Set<String> all=new LinkedHashSet<>();for(String key:keys){Set<String> values=map.get(key);if(values!=null)all.addAll(values);}
        return all.size()==1?all.iterator().next():null;
    }
}
