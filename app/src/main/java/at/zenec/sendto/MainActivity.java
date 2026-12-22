package at.zenec.sendto;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.location.Address;
import android.location.Geocoder;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;

public class MainActivity extends Activity {
    private static final String VERSION="0.2";
    private static final int INK=0xff17313a,MUTED=0xff526970,ACCENT=0xff176b66,PAPER=0xfff1f5f5;
    private static final int PERM=20, ENABLE=21;
    private enum Phase { IDLE, PERMISSION, ENABLE_BLUETOOTH, IMPORT, GEOCODE_CONFIRM, GEOCODE, GEOCODE_SELECT, SCAN, SELECT, CONNECT, DISCOVER, MTU, SUBSCRIBE, WRITE, ACK }
    private Phase phase=Phase.IDLE;
    private final Handler main=new Handler(Looper.getMainLooper());
    private LinearLayout body; private EditText name,lat,lon,address,importText,lookupText;
    private TextView source,unit,state,detail,diagnostic;
    private Button send,find,reference,cancel,copy,clear,importButton,pasteButton,lookupButton;
    private int importGeneration;
    private final StringBuilder log=new StringBuilder();
    private BluetoothAdapter adapter;private BluetoothLeScanner scanner;private ScanCallback scanCallback;
    private final LinkedHashMap<String,Candidate> candidates=new LinkedHashMap<>();
    private BluetoothGatt gatt;private BluetoothGattCharacteristic tx,rx;
    private BluetoothGattDescriptor cccd;
    private byte[] payload;private boolean writeInitiated,writeAccepted,matchingAck,unknownAck,scanForSend,permissionForSend;
    private String rememberedAddress="",rememberedName="";
    private Runnable timeout;private AlertDialog choice;
    private boolean destroyed;
    // Both entry points share device, settings and the latest diagnostic report.
    private SharedPreferences prefs;
    private static MainActivity transferOwner;
    private final SharePolicy policy=new SharePolicy();
    private TextView compactName,compactLocation,compactState,compactDetail,compactHint;
    private ProgressBar compactProgress;
    private Button compactSend,compactLookup,compactCancel,compactClose;
    private CheckBox autoSendSetting,autoCloseSetting,detailedSetting;
    private boolean compactView;
    private boolean acknowledged;
    private long snapshotRevision;
    private Runnable closeTask;
    protected boolean shareEntry(){return false;}
    private boolean compactMode(){return compactView;}
    private SharedPreferences sharedSettings(){
        SharedPreferences p=getSharedPreferences("zenec_shared_v2",MODE_PRIVATE);
        if(!p.getBoolean("migrated",false)){
            SharedPreferences.Editor e=p.edit();
            for(String file:new String[]{"MainActivity","at.zenec.sendto.MainActivity"}){
                SharedPreferences old=getSharedPreferences(file,MODE_PRIVATE);
                for(String key:new String[]{"deviceAddress","deviceName"})
                    if(old.contains(key))e.putString(key,old.getString(key,""));
                if(old.contains("autoMapGeocode"))e.putBoolean("autoMapGeocode",old.getBoolean("autoMapGeocode",false));
            }
            e.putBoolean("migrated",true).apply();
        }
        return p;
    }
    private void saveSnapshot(){
        snapshotRevision=prefs.getLong("lastRevision",0)+1;
        prefs.edit().putLong("lastRevision",snapshotRevision)
            .putString("lastName",val(name)).putString("lastLat",val(lat)).putString("lastLon",val(lon))
            .putString("lastAddress",val(address)).putString("lastSource",source.getText().toString())
            .putString("lastInput",val(importText)).putString("lastLookup",val(lookupText)).apply();
        updateCompact();
    }
    private void restoreSnapshot(){
        snapshotRevision=prefs.getLong("lastRevision",0);
        name.setText(prefs.getString("lastName",""));lat.setText(prefs.getString("lastLat",""));
        lon.setText(prefs.getString("lastLon",""));address.setText(prefs.getString("lastAddress",""));
        source.setText(prefs.getString("lastSource","Manuelle Eingabe"));
        importText.setText(prefs.getString("lastInput",""));lookupText.setText(prefs.getString("lastLookup",""));
    }
    private void reloadLog(){
        log.setLength(0);log.append(prefs.getString("log",""));
        diagnostic.setText(log.toString());copy.setEnabled(log.length()>0);
    }
    private void loadDevice(){
        rememberedAddress=prefs.getString("deviceAddress","");rememberedName=prefs.getString("deviceName","");
    }
    private void maybeAutoSend(){
        if(policy.shouldStart(compactMode(),prefs.getBoolean("autoSend",true),validTarget(),phase==Phase.IDLE)){
            add("Automatische Übertragung nach Zielimport gestartet.");
            requestAction(true);
        }
    }
    private boolean validTarget(){try{readTarget();return true;}catch(Exception e){return false;}}
    private void cancelClose(){if(closeTask!=null){main.removeCallbacks(closeTask);closeTask=null;}}

    private static final class Candidate{
        final BluetoothDevice device;final String label;final int rssi;final boolean advertisedService;
        Candidate(BluetoothDevice d,String n,int r,boolean a){device=d;label=n;rssi=r;advertisedService=a;}
    }

    private int dp(float d){return Math.round(d*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        BluetoothManager m=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);adapter=m==null?null:m.getAdapter();
        prefs=sharedSettings();compactView=shareEntry()&&!prefs.getBoolean("detailedShare",false);loadDevice();
        build();
        reloadLog();
        if(b==null){
            if(shareEntry()){policy.newShare();applyIncoming(getIntent());}
            else restoreSnapshot();
        }
        else {
            name.setText(b.getString("name",""));lat.setText(b.getString("lat",""));lon.setText(b.getString("lon",""));
            address.setText(b.getString("address",""));source.setText(b.getString("source","Manuelle Eingabe"));
            importText.setText(b.getString("importText",""));lookupText.setText(b.getString("lookupText",""));
            policy.restore();snapshotRevision=b.getLong("snapshotRevision",0);
            showState("Bereit","Bei einem unterbrochenen Versand bitte zuerst am Navi prüfen, ob das Ziel angekommen ist.",MUTED);
        }
        showRemembered();refresh();
    }
    @Override protected void onResume(){
        super.onResume();
        if(prefs==null)return;
        loadDevice();showRemembered();reloadLog();
        if(!shareEntry()&&phase==Phase.IDLE&&snapshotRevision!=prefs.getLong("lastRevision",0)){
            restoreSnapshot();showState("Letztes Ziel übernommen","Import und Übertragungsdetails stehen im Testprotokoll.",MUTED);
        }
        refresh();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("name",val(name));out.putString("lat",val(lat));out.putString("lon",val(lon));out.putString("address",val(address));
        out.putString("source",source.getText().toString());out.putLong("snapshotRevision",snapshotRevision);
        out.putString("importText",val(importText));out.putString("lookupText",val(lookupText));
    }
    @Override public void onNewIntent(Intent i){
        super.onNewIntent(i);
        if(phase!=Phase.IDLE){toast("Bitte laufenden Versand beenden, dann Ziel erneut aufrufen.");return;}
        if(!shareEntry())return;
        cancelClose();acknowledged=false;policy.newShare();
        setIntent(i);applyIncoming(i);
    }
    private void applyIncoming(Intent in){
        if(in==null)return;String raw=null;
        try{
            if(Intent.ACTION_VIEW.equals(in.getAction()))raw=in.getDataString();
            if(Intent.ACTION_SEND.equals(in.getAction())){
                CharSequence shared=in.getCharSequenceExtra(Intent.EXTRA_TEXT);raw=shared==null?null:shared.toString();
                if((raw==null||raw.isEmpty())&&in.getClipData()!=null&&in.getClipData().getItemCount()>0){
                    ClipData.Item item=in.getClipData().getItemAt(0);
                    if(item.getText()!=null)raw=item.getText().toString();
                    else if(item.getUri()!=null){String u=item.getUri().toString();if(u.startsWith("geo:")||u.startsWith("https:"))raw=u;}
                }
                String subject=in.getStringExtra(Intent.EXTRA_SUBJECT);
                if(raw!=null&&subject!=null&&!subject.trim().isEmpty()&&!raw.contains(subject)&&
                    (raw.startsWith("https://")||raw.startsWith("geo:")))raw=subject+"\n"+raw;
            }
            if(raw==null){if(shareEntry()){importText.setText("");lookupText.setText("");importError("Keine Zieldaten empfangen.");}return;}
            importText.setText(raw);
            importTarget(raw);
        }catch(Exception e){importError(e.getMessage());}
    }
    private void scrollTop(){
        if(body.getParent() instanceof ScrollView)((ScrollView)body.getParent()).smoothScrollTo(0,0);
    }
    private void importError(String message){
        cleanup();fill(null,"Nicht unterstützte Übergabe");
        add("Zielimport: "+message);
        showState("Ziel nicht eindeutig erkannt",message+" Du kannst Koordinaten manuell eintragen oder eine Adresse suchen.",0xff9a4f18);
        saveSnapshot();scrollTop();
    }
    private void importTarget(String raw){
        if(phase!=Phase.IDLE)return;
        // A new import must never leave the old destination active.
        fill(null,"Zielimport");lookupText.setText("");saveSnapshot();
        try{
            TargetImport.Result r=TargetImport.parse(raw);
            if(r.shortLink!=null){
                final int generation=++importGeneration;
                stage(Phase.IMPORT,"Google-Maps-Link wird aufgelöst …","Google-Maps-Weiterleitung und Zielinformationen werden geprüft. Es wird noch nichts an das Navi gesendet.",35000,()->importError("Linkauflösung hat zu lange gedauert."));
                add("Google-Maps-Link erkannt; erweiterte HTTPS-Auflösung gestartet.");
                scrollTop();
                new Thread(()->{
                    try{
                        TargetImport.Result resolved=LinkResolver.resolveOnline(r.shortLink,r.hint,line->
                            main.post(()->{if(!destroyed&&phase==Phase.IMPORT&&generation==importGeneration)add(line); }));
                        main.post(()->{if(!destroyed&&phase==Phase.IMPORT&&generation==importGeneration){cleanup();applyImportResult(resolved);}});
                    }catch(Exception e){
                        main.post(()->{if(!destroyed&&phase==Phase.IMPORT&&generation==importGeneration){
                            String hint=r.hint==null?"":r.hint;
                            importError(e.getMessage()==null?"Kurzlink konnte nicht aufgelöst werden.":e.getMessage());
                            if(!hint.isEmpty())lookupText.setText(hint);saveSnapshot();
                        }});
                    }
                },"maps-link").start();
            }else applyImportResult(r);
        }catch(Exception e){importError(e.getMessage()==null?"Ungültige Zieldaten.":e.getMessage());}
    }
    private void applyImportResult(TargetImport.Result r){
        if(r.destination!=null){
            Destination d=r.destination;fill(d,r.source);
            add("Ziel importiert ("+r.source+"): "+d.latitude+", "+d.longitude+" ("+d.name+")");
            showState("Ziel übernommen","Koordinaten sind bereit zur Übertragung.",ACCENT);
        }else if(r.lookup!=null&&!r.lookup.trim().isEmpty()){
            fill(null,r.source+" – Adresse statt GPS");
            lookupText.setText(r.lookup);
            String placeLabel=TargetImport.first(r.hint,r.lookup);
            name.setText(placeLabel);address.setText(r.lookup);
            add("Zielimport: Ortsinformation "+placeLabel+"; Suchadresse: "+r.lookup);
            showState("Koordinaten ermitteln","Der Link enthält einen Ortsnamen oder eine Adresse, aber keinen exakten GPS-Punkt. Die Adresse kann jetzt umgerechnet werden.",0xff9a4f18);
            saveSnapshot();
            if(r.source.startsWith("Google Maps"))offerMapGeocode(r.lookup,placeLabel);
        }else {importError("Keine eindeutigen Koordinaten im Ziel.");return;}
        saveSnapshot();refresh();scrollTop();
        if(r.destination!=null)maybeAutoSend();
    }
    private void pasteInput(){
        try{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            if(cm==null||!cm.hasPrimaryClip()){toast("Zwischenablage ist leer.");return;}
            ClipData clip=cm.getPrimaryClip();
            if(clip==null||clip.getItemCount()==0){toast("Zwischenablage ist leer.");return;}
            ClipData.Item item=clip.getItemAt(0);CharSequence t=item.getText();
            if(t==null&&item.getUri()!=null){String u=item.getUri().toString();if(u.startsWith("geo:")||u.startsWith("https:"))t=u;}
            if(t==null){toast("Keine lesbaren Zieldaten in der Zwischenablage.");return;}
            importText.setText(t);importTarget(t.toString());
        }catch(Exception e){toast("Zwischenablage konnte nicht gelesen werden.");}
    }
    private void offerMapGeocode(String q,String label){
        if(!Geocoder.isPresent()){
            showState("Keine Adresssuche verfügbar","Google hat die Adresse geliefert, aber das Gerät bietet keinen Android-Adressdienst. Bitte GPS-Koordinaten direkt aus Maps teilen.",0xff9a4f18);
            return;
        }
        if(prefs.getBoolean("autoMapGeocode",false)){
            startGeocode(q,label);return;
        }
        stage(Phase.GEOCODE_CONFIRM,"Adresse aus Google Maps übernommen","Bitte die Umrechnung in GPS-Koordinaten bestätigen.",0,null);
        choice=new AlertDialog.Builder(this).setTitle("Google-Ziel umrechnen?")
            .setMessage(label+"\n"+q+"\n\nDer Kurzlink enthält keine GPS-Koordinaten. Der Android-Adressdienst kann diese Adresse online in Zielkoordinaten umrechnen. Du bestätigst anschließend den Treffer.")
            .setNegativeButton("Später",(d,w)->{choice=null;phase=Phase.IDLE;refresh();showState("Adresse erkannt","Die Umrechnung kann anschließend gestartet werden.",0xff9a4f18);})
            .setNeutralButton("Immer umrechnen",(d,w)->{
                choice=null;prefs.edit().putBoolean("autoMapGeocode",true).apply();
                startGeocode(q,label);
            })
            .setPositiveButton("Jetzt umrechnen",(d,w)->{choice=null;startGeocode(q,label);})
            .setOnCancelListener(d->{choice=null;phase=Phase.IDLE;refresh();showState("Adresse erkannt","Die Umrechnung kann anschließend gestartet werden.",0xff9a4f18);}).create();
        choice.show();
    }
    private void lookupAddress(){
        if(phase!=Phase.IDLE)return;
        String q=val(lookupText);
        if(q.isEmpty())q=val(address);
        if(q.isEmpty())q=val(name);
        if(q.isEmpty()||q.length()>300){toast("Bitte einen Ortsnamen oder eine Adresse eingeben (max. 300 Zeichen).");return;}
        if(!Geocoder.isPresent()){toast("Auf diesem Smartphone ist kein Android-Adresssuchdienst verfügbar.");return;}
        final String query=q,label=TargetImport.first(val(name),q);
        new AlertDialog.Builder(this).setTitle("Adresse online in GPS umrechnen?")
            .setMessage(query+"\n\nDer Android-Adressdienst kann die Ortsangabe an seinen Anbieter übertragen. Wähle anschließend den richtigen Zielpunkt aus.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Umrechnen",(d,w)->startGeocode(query,label)).show();
    }
    private void geocodeFailure(String q,String label,String why){
        cleanup();fill(null,"Adresse erkannt – noch kein GPS-Ziel");name.setText(label);address.setText(q);lookupText.setText(q);
        add("Adressumrechnung: "+why);
        saveSnapshot();showState("Adressumrechnung nicht erfolgreich",why+" Bitte die Suchadresse prüfen oder aus Maps direkt GPS-Koordinaten teilen.",0xff9a4f18);scrollTop();
    }
    private void startGeocode(String q,String originalLabel){
        if(q==null||q.trim().isEmpty()||q.length()>300){
            geocodeFailure(q==null?"":q,originalLabel,"Suchadresse ist leer oder zu lang.");return;
        }
        fill(null,"Adressumrechnung – Treffer noch nicht bestätigt");
        name.setText(originalLabel);address.setText(q);lookupText.setText(q);saveSnapshot();
        final int generation=++importGeneration;
        stage(Phase.GEOCODE,"Adresse wird in GPS umgerechnet …","Android-Adressdienst sucht Koordinaten für: "+q,25000,()->geocodeFailure(q,originalLabel,"Adresssuche hat zu lange gedauert."));
        add("Adressumrechnung gestartet: "+q);scrollTop();
        try{
            new Geocoder(this,Locale.getDefault()).getFromLocationName(q,5,new Geocoder.GeocodeListener(){
                @Override public void onGeocode(List<Address> results){main.post(()->{
                    if(!destroyed&&phase==Phase.GEOCODE&&generation==importGeneration)showGeocodeResults(q,originalLabel,results);
                });}
                @Override public void onError(String error){main.post(()->{
                    if(!destroyed&&phase==Phase.GEOCODE&&generation==importGeneration)geocodeFailure(q,originalLabel,"Adresssuchdienst hat keine Antwort geliefert.");
                });}
            });
        }catch(Exception e){geocodeFailure(q,originalLabel,"Adresssuchdienst konnte nicht gestartet werden.");}
    }
    private void showGeocodeResults(String q,String originalLabel,List<Address> results){
        disarm();List<Destination> options=new ArrayList<>();List<String> labels=new ArrayList<>();
        if(results!=null)for(Address a:results){
            if(a==null||!a.hasLatitude()||!a.hasLongitude())continue;
            try{
                String addr=a.getMaxAddressLineIndex()>=0?a.getAddressLine(0):"";
                if(addr==null)addr="";
                String label=TargetImport.first(originalLabel,a.getFeatureName(),q);
                Destination d=new Destination(Double.toString(a.getLatitude()),Double.toString(a.getLongitude()),label,addr.isEmpty()?q:addr);
                options.add(d);labels.add(d.address+"\n"+d.latitude+", "+d.longitude);
            }catch(Exception ignored){}
        }
        if(options.isEmpty()){geocodeFailure(q,originalLabel,"Kein Adresstreffer gefunden.");return;}
        add(options.size()+" Adressvorschlag/-vorschläge gefunden (noch nicht bestätigt).");
        stage(Phase.GEOCODE_SELECT,"Adressvorschläge","Bitte einen Treffer auswählen und die Koordinaten vor dem Versand prüfen.",0,null);
        choice=new AlertDialog.Builder(this).setTitle(originalLabel+" – Zielpunkt bestätigen")
            .setItems(labels.toArray(new String[0]),(d,which)->{
                choice=null;cleanup();fill(options.get(which),"Adressumrechnung – manuell bestätigt");
                add("Adressvorschlag gewählt; GPS "+options.get(which).latitude+", "+options.get(which).longitude);
                showState("GPS-Ziel aus Adresse übernommen","Diese Koordinaten sind ein Suchergebnis, kein Original-Zielpunkt von Google. Bitte prüfen und senden.",0xff9a4f18);
                saveSnapshot();refresh();scrollTop();maybeAutoSend();
            }).setNegativeButton("Abbrechen",(d,w)->{choice=null;abort();})
            .setOnCancelListener(d->{choice=null;abort();}).create();choice.show();
    }
    private void fill(Destination d,String origin){
        name.setText(d==null?"":d.name);lat.setText(d==null?"":d.latitude);lon.setText(d==null?"":d.longitude);
        address.setText(d==null?"":d.address);source.setText(origin);saveSnapshot();
    }
    private String val(EditText t){return t.getText().toString().trim();}
    private Destination readTarget(){
        try{
            // The input fields deliberately use decimal points. Allow a single decimal comma in each field.
            String a=val(lat).replace(',','.'),b=val(lon).replace(',','.');
            if(a.isEmpty()||b.isEmpty())throw new IllegalArgumentException("Breiten- und Längengrad sind erforderlich.");
            Destination d=new Destination(a,b,val(name),val(address));
            if(d.name.isEmpty())d=new Destination(a,b,"GPS-Ziel",d.address);
            return d;
        }catch(NumberFormatException e){throw new IllegalArgumentException("Bitte gültige GPS-Koordinaten eingeben.");}
    }

    private void build(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(a.left,a.top,a.right,Math.max(a.bottom,ime.bottom));return insets;});
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(14),dp(18),dp(24));scroll.addView(body);
        body.addView(text("Send to ZENEC",28,INK,true));body.addView(text((shareEntry()?"Ausführliche Zielansicht":"Konfiguration & Diagnose")+"  ·  "+VERSION,14,MUTED,false));
        LinearLayout settings=section("Übertragung beim Teilen");
        autoSendSetting=new CheckBox(this);autoSendSetting.setText("Erkannte Ziele automatisch senden");
        autoSendSetting.setChecked(prefs.getBoolean("autoSend",true));settings.addView(autoSendSetting);
        autoSendSetting.setOnCheckedChangeListener((b,checked)->prefs.edit().putBoolean("autoSend",checked).apply());
        autoCloseSetting=new CheckBox(this);autoCloseSetting.setText("Nach ZENEC-Bestätigung automatisch schließen");
        autoCloseSetting.setChecked(prefs.getBoolean("autoClose",true));settings.addView(autoCloseSetting);
        autoCloseSetting.setOnCheckedChangeListener((b,checked)->prefs.edit().putBoolean("autoClose",checked).apply());
        detailedSetting=new CheckBox(this);detailedSetting.setText("Ausführliche Oberfläche beim Teilen (Diagnosemodus)");
        detailedSetting.setChecked(prefs.getBoolean("detailedShare",false));settings.addView(detailedSetting);
        autoSendSetting.setEnabled(!detailedSetting.isChecked());autoCloseSetting.setEnabled(!detailedSetting.isChecked());
        detailedSetting.setOnCheckedChangeListener((b,checked)->{
            prefs.edit().putBoolean("detailedShare",checked).apply();
            autoSendSetting.setEnabled(!checked);autoCloseSetting.setEnabled(!checked);
        });
        settings.addView(text("Im Diagnosemodus bleibt die bisherige Oberfläche sichtbar und du sendest manuell. Diese Einstellungen sind nur über das App-Symbol erreichbar.",13,MUTED,false));
        if(shareEntry())settings.setVisibility(View.GONE);
        LinearLayout target=section("Navigationsziel");
        source=text("Manuelle Eingabe",13,ACCENT,true);target.addView(source);
        name=field(target,"Zielname","z. B. Camping Parktherme",false);
        LinearLayout coordRow=new LinearLayout(this);coordRow.setOrientation(LinearLayout.HORIZONTAL);target.addView(coordRow);
        LinearLayout col1=new LinearLayout(this);col1.setOrientation(LinearLayout.VERTICAL);
        LinearLayout col2=new LinearLayout(this);col2.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams two=new LinearLayout.LayoutParams(0,-2,1);coordRow.addView(col1,two);
        LinearLayout.LayoutParams twoB=new LinearLayout.LayoutParams(0,-2,1);twoB.leftMargin=dp(12);coordRow.addView(col2,twoB);
        lat=field(col1,"Breitengrad","46.6872",true);lon=field(col2,"Längengrad","15.975667",true);
        address=field(target,"Adresse (optional)","Wird nur übertragen, wenn angegeben",false);
        send=button(target,"Ziel an ZENEC senden",()->requestAction(true),true);
        state=text("Bereit",18,INK,true);target.addView(state);
        detail=text("Wähle ein Ziel und starte den Versand. Nur im Stand bedienen.",14,MUTED,false);target.addView(detail);
        cancel=button(target,"Abbrechen",()->abort(),false);
        LinearLayout imports=section("Ziel aus anderer App");
        imports.addView(text("Google Maps: Teilen → Send to ZENEC. Oder kopierten Link / GPS-Text einfügen. Google-Kurzlinks werden online aufgelöst.",13,MUTED,false));
        importText=new EditText(this);importText.setTextSize(15);importText.setHint("Kartenlink, Geo-URI oder Koordinaten");importText.setMaxLines(5);
        importText.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        importText.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16384)});
        imports.addView(importText,new LinearLayout.LayoutParams(-1,-2));
        pasteButton=button(imports,"Aus Zwischenablage übernehmen",this::pasteInput,false);
        importButton=button(imports,"Eingegebenes Ziel übernehmen",()->importTarget(val(importText)),false);
        lookupText=field(imports,"Adresse oder Ortsname (falls keine GPS-Daten)","z. B. Camping Parktherme, Bad Radkersburg",false);
        lookupButton=button(imports,"Adresse in GPS umrechnen (Internet)",this::lookupAddress,false);
        Button mapSetting=button(imports,"Automatische Maps-Adressumrechnung deaktivieren",()->{
            prefs.edit().putBoolean("autoMapGeocode",false).apply();
            toast("Automatische Adressumrechnung deaktiviert.");
        },false);
        if(shareEntry())mapSetting.setVisibility(View.GONE);
        LinearLayout device=section("Navigationsgerät");
        unit=text("",16,INK,true);device.addView(unit);
        device.addView(text("Erkennung über den beobachteten Bluetooth-LE-Dienst. Beim ersten Mal das eigene Navi auswählen.",13,MUTED,false));
        find=button(device,"Navi suchen / wechseln",()->requestAction(false),false);
        LinearLayout test=section("Erster Funktionstest");
        test.addView(text("Lädt das exakt nachgebildete Ziel aus dem FREEONTOUR-Mitschnitt.",13,MUTED,false));
        reference=button(test,"Referenzziel aus FREEONTOUR laden",()->{
            fill(Destination.reference(),"Nachgewiesenes FREEONTOUR-Referenzziel");
            showState("Referenzziel geladen","Das Nutzdatenpaket muss 126 Bytes lang sein. Nur im Stand testen.",ACCENT);
            // Bring the primary action back into view.
            if(body.getParent() instanceof ScrollView)((ScrollView)body.getParent()).smoothScrollTo(0,0);
        },false);
        LinearLayout report=section("Testprotokoll");
        report.addView(text("Enthält Schritte, Bluetooth-Statuscodes und Nutzdaten des Ziels. Bleibt lokal und kann bewusst kopiert werden.",13,MUTED,false));
        copy=button(report,"Testprotokoll kopieren",()->{
            ClipboardManager cb=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cb.setPrimaryClip(ClipData.newPlainText("Send to ZENEC Testprotokoll",log.toString()));toast("Testprotokoll kopiert.");
        },false);
        clear=button(report,"Protokoll löschen",()->{prefs.edit().remove("log").apply();reloadLog();refresh();},false);
        diagnostic=text("",12,INK,false);diagnostic.setTypeface(Typeface.MONOSPACE);diagnostic.setTextIsSelectable(true);report.addView(diagnostic);
        TextView foot=text("Unabhängiger Testprototyp · Internet nur zur Google-Kurzlink-Auflösung und optionalen Adresssuche · keine eigene Routenberechnung.",12,MUTED,false);body.addView(foot);
        if(compactMode()){
            scroll.setVisibility(View.GONE);
            ScrollView compactScroll=new ScrollView(this);compactScroll.setFillViewport(true);
            root.addView(compactScroll,new LinearLayout.LayoutParams(-1,-1));
            LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
            panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(dp(24),dp(24),dp(24),dp(24));compactScroll.addView(panel);
            panel.addView(text("Send to ZENEC",26,INK,true));
            compactName=text("Ziel wird übernommen …",21,INK,true);panel.addView(compactName);
            compactLocation=text("",14,MUTED,false);panel.addView(compactLocation);
            compactProgress=new ProgressBar(this);LinearLayout.LayoutParams pr=new LinearLayout.LayoutParams(dp(42),dp(42));
            pr.topMargin=dp(16);pr.bottomMargin=dp(12);panel.addView(compactProgress,pr);
            compactState=text("Bereit",19,ACCENT,true);panel.addView(compactState);
            compactDetail=text("",14,MUTED,false);panel.addView(compactDetail);
            compactSend=button(panel,"Ziel senden",()->requestAction(true),true);
            compactLookup=button(panel,"Adresse in GPS umrechnen",this::lookupAddress,true);
            compactCancel=button(panel,"Abbrechen",this::abort,false);
            compactClose=button(panel,"Schließen",()->{cancelClose();finish();},false);
            compactHint=text("Konfiguration und letztes Testprotokoll: App-Symbol direkt öffnen.",13,MUTED,false);panel.addView(compactHint);
        }
        setContentView(root);
    }
    private void updateCompact(){
        if(compactName==null)return;
        String label=val(name);
        compactName.setText(label.isEmpty()?"Navigationsziel":label);
        String where=val(address);
        if(!val(lat).isEmpty()&&!val(lon).isEmpty())where+=(where.isEmpty()?"":"\n")+val(lat)+", "+val(lon);
        compactLocation.setText(where);
        compactState.setText(state.getText());compactState.setTextColor(state.getCurrentTextColor());
        compactDetail.setText(detail.getText());
        boolean idle=phase==Phase.IDLE, valid=validTarget();
        compactProgress.setVisibility(idle||phase==Phase.SELECT||phase==Phase.GEOCODE_SELECT||phase==Phase.GEOCODE_CONFIRM?View.GONE:View.VISIBLE);
        compactSend.setVisibility(idle&&valid&&!acknowledged?View.VISIBLE:View.GONE);
        compactLookup.setVisibility(idle&&!valid&&!val(lookupText).isEmpty()?View.VISIBLE:View.GONE);
        compactCancel.setVisibility(idle?View.GONE:View.VISIBLE);
        compactClose.setVisibility(idle?View.VISIBLE:View.GONE);
        compactHint.setVisibility(idle&&!acknowledged?View.VISIBLE:View.GONE);
    }
    private LinearLayout section(String title){
        LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setPadding(dp(16),dp(12),dp(16),dp(14));
        GradientDrawable bg=new GradientDrawable();bg.setColor(Color.WHITE);bg.setCornerRadius(dp(16));bg.setStroke(dp(1),0xffdce7e7);v.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);body.addView(v,lp);
        v.addView(text(title,18,INK,true));return v;
    }
    private TextView text(String s,int size,int c,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(c);t.setTextSize(size);t.setPadding(0,dp(4),0,dp(4));
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private EditText field(LinearLayout v,String label,String hint,boolean decimal){
        v.addView(text(label,13,MUTED,false));EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setHint(hint);
        e.setInputType(decimal?(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED):android.text.InputType.TYPE_CLASS_TEXT);
        v.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;
    }
    private Button button(LinearLayout parent,String title,Runnable run,boolean primary){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setMinHeight(dp(48));b.setTextColor(primary?Color.WHITE:ACCENT);
        GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(10));bg.setColor(primary?ACCENT:0xffe6f2f0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),bg,null));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);parent.addView(b,lp);b.setOnClickListener(v->run.run());return b;
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    private void showState(String title,String message,int color){state.setText(title);state.setTextColor(color);detail.setText(message);updateCompact();}
    private void showRemembered(){unit.setText(rememberedAddress.isEmpty()?"Noch kein ZENEC ausgewählt":rememberedName+" (gemerkt)");}
    private void refresh(){
        boolean idle=phase==Phase.IDLE;
        for(View v:new View[]{name,lat,lon,address,send,find,reference,clear,importText,lookupText,pasteButton,importButton,lookupButton}){v.setEnabled(idle);if(v instanceof Button)v.setAlpha(idle?1f:0.55f);}
        cancel.setEnabled(!idle);cancel.setVisibility(idle?View.GONE:View.VISIBLE);
        copy.setEnabled(log.length()>0);copy.setAlpha(log.length()>0?1f:0.55f);updateCompact();
    }
    private void add(String line){
        log.setLength(0);log.append(prefs.getString("log",""));
        String time=new SimpleDateFormat("HH:mm:ss.SSS",Locale.US).format(new Date());
        log.append(time).append("  ").append(line).append('\n');
        if(log.length()>30000){int p=log.indexOf("\n",log.length()-24000);if(p>=0)log.delete(0,p+1);}
        prefs.edit().putString("log",log.toString()).apply();
        diagnostic.setText(log.toString());copy.setEnabled(true);copy.setAlpha(1f);
    }
    private boolean permitted(){return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    private void requestAction(boolean shouldSend){
        if(phase!=Phase.IDLE)return;
        if(transferOwner!=null&&transferOwner!=this){showState("Übertragung läuft bereits","Bitte den anderen Vorgang beenden.",0xff9a4f18);return;}
        cancelClose();acknowledged=false;
        if(adapter==null){add("Bluetooth-Adapter nicht verfügbar.");showState("Bluetooth nicht verfügbar","Dieses Smartphone stellt keinen Bluetooth-Adapter bereit.",0xff9a4f18);return;}
        if(shouldSend){
            try{
                Destination d=readTarget();saveSnapshot();payload=Protocol.encode(d);
                // ATT payload maximum for the observed 517-byte MTU. No speculative chunking.
                if(payload.length>514)throw new IllegalArgumentException("Zielpaket ist zu lang ("+payload.length+" B). Bitte Name oder Adresse kürzen.");
                add("Ziel: "+d.latitude+", "+d.longitude+"; "+d.name+"; Paket "+payload.length+" B");
                add("Protobuf TX: "+Protocol.hex(payload));
                if(d.address.isEmpty())add("Adresse fehlt: Feld 4 wird als leere Zeichenfolge kodiert (bereits auf Protokollebene bestätigt).");
                if(!compactMode()&&lat.getWindowToken()!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(lat.getWindowToken(),0);
            }catch(Exception e){add("Zielprüfung: "+e.getMessage());showState("Ziel prüfen",e.getMessage(),0xff9a4f18);return;}
        }else payload=null;
        permissionForSend=shouldSend;transferOwner=this;loadDevice();
        if(!permitted()){
            stage(Phase.PERMISSION,"Bluetooth-Berechtigung erforderlich","Bitte Geräte in der Nähe erlauben.",0,null);
            try{requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},PERM);}catch(Exception e){fail("Berechtigungsabfrage fehlgeschlagen: "+e.getMessage());}return;
        }
        enableOrScan(shouldSend);
    }
    private void enableOrScan(boolean shouldSend){
        try{
            if(!adapter.isEnabled()){permissionForSend=shouldSend;stage(Phase.ENABLE_BLUETOOTH,"Bluetooth aktivieren","Bitte Bluetooth einschalten.",0,null);startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),ENABLE);return;}
            startScan(shouldSend);
        }catch(Exception e){fail("Bluetooth nicht verfügbar: "+e.getMessage());}
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] grant){
        super.onRequestPermissionsResult(r,p,grant);
        if(r==PERM&&phase==Phase.PERMISSION&&transferOwner==this){
            if(permitted())enableOrScan(permissionForSend);
            else {cleanup();showState("Berechtigung fehlt","Bitte in den Android-App-Einstellungen „Geräte in der Nähe“ erlauben.",0xff9a4f18);add("BLE-Berechtigung abgelehnt.");}
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==ENABLE&&phase==Phase.ENABLE_BLUETOOTH&&transferOwner==this){
            if(result==RESULT_OK&&permitted())enableOrScan(permissionForSend);
            else {cleanup();showState("Bluetooth nicht aktiviert","Bitte Bluetooth einschalten und erneut versuchen.",0xff9a4f18);add("Bluetooth-Aktivierung abgebrochen.");}
        }
    }
    private void stage(Phase p,String title,String message,long milliseconds,Runnable onTimeout){
        disarm();phase=p;showState(title,message,INK);refresh();
        if(milliseconds>0){final Phase expected=p;timeout=()->{if(!destroyed&&phase==expected)onTimeout.run();};main.postDelayed(timeout,milliseconds);}
    }
    private void disarm(){if(timeout!=null){main.removeCallbacks(timeout);timeout=null;}}
    private void startScan(boolean forSend) {
        scanForSend=forSend;candidates.clear();
        try{
            scanner=adapter.getBluetoothLeScanner();if(scanner==null){fail("BLE-Scanner nicht verfügbar. Bluetooth eingeschaltet?");return;}
            scanCallback=new ScanCallback(){
                @Override public void onScanResult(int type,ScanResult result){main.post(()->{if(scanCallback==this&&phase==Phase.SCAN)found(result);});}
                @Override public void onBatchScanResults(List<ScanResult> results){main.post(()->{if(scanCallback==this&&phase==Phase.SCAN)for(ScanResult r:results)found(r);});}
                @Override public void onScanFailed(int code){main.post(()->{if(scanCallback==this&&phase==Phase.SCAN)fail("BLE-Suche fehlgeschlagen: "+code);});}
            };
            stage(Phase.SCAN,"ZENEC wird gesucht …","Suche nach dem GATT-Dienst oder dem ZENEC-Gerätenamen (10 Sekunden).",10000,this::endScan);
            add("BLE-Suche gestartet (GATT-Dienst "+Protocol.SERVICE+").");
            ScanSettings.Builder s=new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY);
            if(adapter.isLeExtendedAdvertisingSupported())s.setLegacy(false);
            // Locally filter advertisements and scan responses. No unrelated devices are displayed.
            scanner.startScan(null,s.build(),scanCallback);
        }catch(Exception e){fail("BLE-Suche konnte nicht gestartet werden: "+e.getMessage());}
    }
    private void found(ScanResult result){
        if(phase!=Phase.SCAN||result==null||result.getDevice()==null)return;
        try{
            ScanRecord record=result.getScanRecord();boolean advertised=false;
            String label=record==null?null:record.getDeviceName();
            if(record!=null&&record.getServiceUuids()!=null)for(ParcelUuid uuid:record.getServiceUuids()){
                if(Protocol.SERVICE.equals(uuid.getUuid()))advertised=true;
            }
            BluetoothDevice d=result.getDevice();
            if(label==null||label.isEmpty())label=d.getName();
            String key=d.getAddress();
            Candidate old=candidates.get(key);
            if(old!=null){advertised|=old.advertisedService;if((label==null||label.isEmpty())&&!old.label.startsWith("ZENEC-Dienst"))label=old.label;}
            boolean named=label!=null&&label.toUpperCase(Locale.ROOT).startsWith("ZENEC");
            if(!advertised&&!named)return;
            if(label==null||label.isEmpty())label="ZENEC-Dienst …"+key.substring(Math.max(0,key.length()-5));
            Candidate c=new Candidate(d,label,result.getRssi(),advertised);candidates.put(key,c);
            if(old==null){add("Kandidat gefunden: "+label+"; "+(advertised?"Service-UUID bestätigt":"Name erkannt")+"; RSSI "+result.getRssi()+" dBm");}
            detail.setText(candidates.size()+" mögliche(s) ZENEC-Gerät(e) gefunden. Suche läuft …");updateCompact();
            if(scanForSend&&key.equals(rememberedAddress)&&advertised){stopScan();connect(c);}
        }catch(Exception e){fail("BLE-Erkennung: "+e.getMessage());}
    }
    private void stopScan(){
        ScanCallback cb=scanCallback;scanCallback=null;
        if(scanner!=null&&cb!=null)try{scanner.stopScan(cb);}catch(Exception ignored){}
        scanner=null;
    }
    private void endScan(){
        stopScan();
        if(candidates.isEmpty()){fail("Kein ZENEC-Dienst gefunden. Navi eingeschaltet? FREEONTOUR ggf. schließen und erneut suchen.");return;}
        final List<Candidate> list=new ArrayList<>(candidates.values());list.sort((a,b)->Integer.compare(b.rssi,a.rssi));
        String[] labels=new String[list.size()];for(int i=0;i<list.size();i++){Candidate c=list.get(i);labels[i]=c.label+" • "+c.rssi+" dBm"+(c.advertisedService?"\nService erkannt":"\nName erkannt, Service wird geprüft");}
        phase=Phase.SELECT;showState("Navi auswählen","Bitte ausschließlich das eigene ZENEC auswählen.",INK);refresh();
        choice=new AlertDialog.Builder(this).setTitle(scanForSend?"Ziel senden an …":"Eigenes ZENEC auswählen")
            .setItems(labels,(d,which)->{
                choice=null;Candidate c=list.get(which);
                if(scanForSend){connect(c);}
                else {remember(c);cleanup();showState("Navi ausgewählt","Beim nächsten Versand wird der Dienst erneut geprüft.",ACCENT);refresh();}
            }).setNegativeButton("Abbrechen",(d,w)->{choice=null;abort();})
            .setOnCancelListener(d->{choice=null;abort();}).create();
        choice.show();
    }
    private void remember(Candidate c){
        rememberedAddress=c.device.getAddress();rememberedName=c.label;
        prefs.edit().putString("deviceAddress",rememberedAddress).putString("deviceName",rememberedName).apply();showRemembered();
    }
    private Candidate current;
    private void connect(Candidate c){
        if(payload==null){fail("Kein Zielpaket vorbereitet.");return;}
        stopScan();current=c;writeInitiated=false;writeAccepted=false;matchingAck=false;unknownAck=false;tx=null;rx=null;cccd=null;
        stage(Phase.CONNECT,"Verbindung wird aufgebaut …",c.label,15000,()->fail("Zeitüberschreitung beim BLE-Verbindungsaufbau."));
        add("Verbinde über BLE mit "+c.label);
        try{
            gatt=c.device.connectGatt(this,false,callback,BluetoothDevice.TRANSPORT_LE);
            if(gatt==null)fail("Android konnte keine GATT-Verbindung öffnen.");
        }catch(Exception e){fail("GATT-Verbindungsaufbau: "+e.getMessage());}
    }
    private final BluetoothGattCallback callback=new BluetoothGattCallback(){
        @Override public void onConnectionStateChange(BluetoothGatt g,int status,int newState){main.post(()->connection(g,status,newState));}
        @Override public void onServicesDiscovered(BluetoothGatt g,int status){main.post(()->services(g,status));}
        @Override public void onMtuChanged(BluetoothGatt g,int mtu,int status){main.post(()->mtuChanged(g,mtu,status));}
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status){main.post(()->descriptorWritten(g,d,status));}
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int status){main.post(()->characteristicWritten(g,c,status));}
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){
            byte[] copy=value.clone();main.post(()->notification(g,c.getUuid(),copy));
        }
    };
    private boolean current(BluetoothGatt g){return !destroyed&&gatt==g&&phase!=Phase.IDLE;}
    private void connection(BluetoothGatt g,int status,int newState){
        if(!current(g))return;
        add("GATT Verbindung: Status "+status+" / Zustand "+newState);
        if(status!=BluetoothGatt.GATT_SUCCESS){fail("GATT-Verbindungsstatus "+status+". Prüfe die Bluetooth-Verbindung.");return;}
        if(newState==BluetoothProfile.STATE_DISCONNECTED){fail("Das ZENEC hat die Verbindung getrennt.");return;}
        if(newState==BluetoothProfile.STATE_CONNECTED&&phase==Phase.CONNECT){
            try {
                stage(Phase.DISCOVER,"Dienste werden geprüft …","Suche nach der bekannten ZENEC-Service-UUID.",10000,()->fail("Dienstsuche: Zeitüberschreitung."));
                if(!g.discoverServices())fail("GATT-Dienstsuche wurde nicht gestartet.");
            }catch(Exception e){fail("Dienstsuche: "+e.getMessage());}
        }
    }
    private void services(BluetoothGatt g,int status){
        if(!current(g)||phase!=Phase.DISCOVER)return;
        add("GATT-Dienste: Status "+status);
        if(status!=BluetoothGatt.GATT_SUCCESS){fail("Dienstsuche fehlgeschlagen: "+status);return;}
        try{
            BluetoothGattService svc=g.getService(Protocol.SERVICE);
            if(svc==null){fail("Bekannter ZENEC-Dienst fehlt. Keine Daten gesendet.");return;}
            tx=svc.getCharacteristic(Protocol.WRITE);rx=svc.getCharacteristic(Protocol.NOTIFY);
            if(tx==null||rx==null||(tx.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)==0||(rx.getProperties()&BluetoothGattCharacteristic.PROPERTY_NOTIFY)==0){
                fail("Schreib-/Antwort-Characteristic stimmt nicht mit dem Mitschnitt überein. Keine Daten gesendet.");return;
            }
            cccd=rx.getDescriptor(Protocol.CCCD);if(cccd==null){fail("Notification-Descriptor fehlt. Keine Daten gesendet.");return;}
            remember(current);add("Service, WRITE und NOTIFY verifiziert; Gerät gemerkt.");
            stage(Phase.MTU,"Paketgröße aushandeln …","BLE-MTU 517 anfragen.",10000,()->fail("Keine Rückmeldung zur MTU-Anfrage."));
            if(!g.requestMtu(517))fail("MTU-Anfrage konnte nicht gestartet werden.");
        }catch(Exception e){fail("Dienstprüfung: "+e.getMessage());}
    }
    private void mtuChanged(BluetoothGatt g,int mtu,int status){
        if(!current(g)||phase!=Phase.MTU)return;
        add("MTU: "+mtu+" Bytes; Status "+status+"; Zielpaket "+payload.length+" Bytes.");
        if(status!=BluetoothGatt.GATT_SUCCESS||mtu-3<payload.length){fail("Die ausgehandelte Paketgröße reicht für das Ziel nicht aus. Keine Daten gesendet.");return;}
        try{
            stage(Phase.SUBSCRIBE,"Antwortkanal aktivieren …","Notification einschalten und Descriptor schreiben.",10000,()->fail("Keine Bestätigung des Notification-Descriptors."));
            if(!g.setCharacteristicNotification(rx,true)){fail("Notification konnte lokal nicht aktiviert werden.");return;}
            int r=g.writeDescriptor(cccd,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            add("CCCD write start: "+r);
            if(r!=BluetoothStatusCodes.SUCCESS)fail("Descriptor-Schreiben konnte nicht gestartet werden: "+r);
        }catch(Exception e){fail("Antwortkanal: "+e.getMessage());}
    }
    private void descriptorWritten(BluetoothGatt g,BluetoothGattDescriptor d,int status){
        if(!current(g)||phase!=Phase.SUBSCRIBE||!Protocol.CCCD.equals(d.getUuid())||!Protocol.NOTIFY.equals(d.getCharacteristic().getUuid()))return;
        add("CCCD write response: "+status);
        if(status!=BluetoothGatt.GATT_SUCCESS){fail("Notification-Descriptor abgelehnt: "+status);return;}
        try{
            stage(Phase.WRITE,"Ziel wird übertragen …","Schreibe "+payload.length+" Bytes mit GATT Write Request.",12000,()->fail("Keine Bestätigung des GATT-Schreibvorgangs."));
            int r=g.writeCharacteristic(tx,payload,BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            add("Ziel write start: "+r);
            if(r!=BluetoothStatusCodes.SUCCESS){fail("Zielschreiben konnte nicht gestartet werden: "+r);return;}
            writeInitiated=true;
        }catch(Exception e){fail("Zielschreiben: "+e.getMessage());}
    }
    private void characteristicWritten(BluetoothGatt g,BluetoothGattCharacteristic c,int status){
        if(!current(g)||phase!=Phase.WRITE||!Protocol.WRITE.equals(c.getUuid()))return;
        add("Ziel write response: "+status);
        if(status!=BluetoothGatt.GATT_SUCCESS){fail("GATT-Schreibstatus "+status+".");return;}
        writeAccepted=true;
        if(matchingAck){success();return;}
        stage(Phase.ACK,"Warte auf ZENEC-Antwort …","GATT-Schreibvorgang bestätigt. Anwendungsantwort steht noch aus.",12000,()->{
            fail(unknownAck?"Unbekannte Anwendungsantwort erhalten. Bitte Zielanzeige am Navi prüfen.":"Keine Anwendungsantwort empfangen. Bitte Zielanzeige am Navi prüfen.");
        });
    }
    private void notification(BluetoothGatt g,UUID uuid,byte[] data){
        if(!current(g)||!Protocol.NOTIFY.equals(uuid))return;
        add("ZENEC Notification RX: "+Protocol.hex(data));
        if(phase!=Phase.WRITE&&phase!=Phase.ACK)return;
        if(Protocol.referenceAck(data)){
            matchingAck=true;add("Antwort entspricht exakt dem FREEONTOUR-Referenzmitschnitt.");
            if(writeAccepted)success();
        }else{unknownAck=true;add("Antwortformat weicht von der Referenz ab.");}
    }
    private void success(){
        add("Versand abgeschlossen: GATT Write erfolgreich, Referenz-Notification empfangen.");
        cleanup();acknowledged=true;
        showState("Ziel übertragen","ZENEC hat die Übertragung bestätigt. Ziel am Navi prüfen.",ACCENT);
        if(SharePolicy.shouldClose(compactMode(),prefs.getBoolean("autoClose",true),acknowledged)){
            toast("Ziel an ZENEC übertragen");
            closeTask=()->{closeTask=null;if(!destroyed&&acknowledged&&phase==Phase.IDLE)finish();};
            main.postDelayed(closeTask,1500);
        }
    }
    private void fail(String message){
        if(destroyed)return;
        boolean maybeSent=writeInitiated;
        add("STOP: "+message);
        if(maybeSent)add("Ein Ziel-Schreibvorgang wurde gestartet. Nicht automatisch erneut senden.");
        cleanup();
        showState(maybeSent?"Übertragung nicht eindeutig bestätigt":"Übertragung gestoppt",
            message+(maybeSent?" Vor einem erneuten Versuch bitte das ZENEC prüfen.":""),0xff9a4f18);
    }
    private void abort(){
        if(phase==Phase.IDLE)return;
        boolean maybe=writeInitiated;
        add("Benutzer hat Vorgang abgebrochen.");cleanup();
        showState("Abgebrochen",maybe?"Schreibvorgang wurde gestartet; bitte vor Wiederholung Navi prüfen.":"Keine weiteren Daten werden gesendet.",MUTED);
    }
    private void cleanup(){
        importGeneration++;disarm();stopScan();
        if(choice!=null){AlertDialog d=choice;choice=null;d.dismiss();}
        BluetoothGatt old=gatt;gatt=null;
        if(old!=null){try{old.disconnect();}catch(Exception ignored){}try{old.close();}catch(Exception ignored){}}
        tx=null;rx=null;cccd=null;current=null;payload=null;
        writeInitiated=writeAccepted=matchingAck=unknownAck=false;
        phase=Phase.IDLE;if(transferOwner==this)transferOwner=null;if(!destroyed)refresh();
    }
    @Override protected void onDestroy(){
        if(phase!=Phase.IDLE)add("Vorgang unterbrochen; vor erneutem Versand ggf. Zielanzeige am Navi prüfen.");
        destroyed=true;cancelClose();cleanup();main.removeCallbacksAndMessages(null);super.onDestroy();
    }
}
