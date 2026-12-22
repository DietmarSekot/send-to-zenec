package at.zenec.sendto;

final class Destination {
    final String latitude,longitude,name,address;
    final double lat,lon;
    Destination(String a,String b,String n,String addr){
        latitude=a.trim();longitude=b.trim();lat=Double.parseDouble(latitude);lon=Double.parseDouble(longitude);
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||lat < -90||lat > 90||lon < -180||lon > 180)
            throw new IllegalArgumentException("Koordinaten außerhalb des gültigen Bereichs.");
        name=n==null?"":n.trim();address=addr==null?"":addr.trim();
    }
    static Destination reference(){
        return new Destination("46.68686","15.97869","Campingplatz der Parktherme Bad Radkersburg","Thermenstraße 30, 8490, Bad Radkersburg, Österreich");
    }
    static Destination parse(String input){
        TargetImport.Result r=TargetImport.parse(input);
        if(r.destination==null)throw new IllegalArgumentException("Keine eindeutigen GPS-Koordinaten in der Übergabe.");
        return r.destination;
    }
}
