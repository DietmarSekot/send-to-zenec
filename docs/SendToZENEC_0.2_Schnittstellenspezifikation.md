# Send to ZENEC
## Schnittstellenspezifikation · Version 0.2 (Beta)

**Dokumentstand:** 23. Dezember 2026 · Technische Dokumentation der veröffentlichten Android-Version

**Zweck:** Einen einzelnen Zielpunkt aus park4night, Google Maps oder einer anderen Quell-App übernehmen und mittels Bluetooth Low Energy (BLE) an ein ZENEC-Navigationsgerät senden. Die Routenberechnung einschließlich Fahrzeugprofil, Höhen- und Gewichtsbeschränkungen verbleibt im ZENEC; die App überträgt keine Route und keine Fahrzeugparameter.

### Geltungsbereich und Nachweis

| Gegenstand | Stand |
|---|---|
| App | Send to ZENEC 0.2, versionCode 4 |
| Android | minSdk 33 (Android 13), targetSdk/compileSdk 36 (Android 16) |
| App-ID | `at.zenec.sendto.interim` |
| Erprobte Kombination | Android 16 und ZENEC Z-E3776, Tests vom 22.12.2026 |
| Quellbasis | Veröffentlichtes Quellpaket der Version 0.2; keine nachträgliche Codeänderung |
| Repository | [DietmarSekot/send-to-zenec](https://github.com/DietmarSekot/send-to-zenec) |
| Release | [v0.2-beta](https://github.com/DietmarSekot/send-to-zenec/releases/tag/v0.2-beta) |

APK-SHA-256 (wiederhergestellte Release-Datei):

```text
872e7c39e03758f1d95e2bf80f33e3dfc94df86a4fcd58696edb3f06c9a70d7a
```

### Schnittstellen auf einen Blick

| ID | Schnittstelle | Daten / Funktion |
|---|---|---|
| S1 | Android-Intents / Zwischenablage | Zielkoordinaten, Kartenlink, Zielname oder Adresse |
| S2 | HTTPS zu Google Maps | Optionale Kurzlink- und Zielauflösung |
| S3 | Android Geocoder | Adresse → auszuwählende GPS-Kandidaten |
| S4 | BLE GATT | Protobuf-kodiertes Ziel → Navi; Notification ← Navi |
| S5 | Lokale Konfiguration / Diagnose | Geräteauswahl, Automatik, letzter Import, Testprotokoll |

**Nachweisstufen:** „Implementiert“ bezeichnet Verhalten im veröffentlichten Quellcode. „Beobachtet“ bezeichnet real protokollierte Übertragungen oder Eingänge bei den bisherigen Tests. „Abgeleitet“ bedeutet aus Bytefolgen rekonstruierte Struktur bzw. rechnerisches Beispiel. Diese Spezifikation ist keine offizielle ZENEC- oder FREEONTOUR-Protokolldokumentation. Die Bedeutung nicht bekannter Protobuf-Felder bleibt offen.

<!-- PAGE -->
## 1 · S1: Android-Zielimport

### Registrierung im Android-Manifest

| Einstieg | Intent und Filter |
|---|---|
| `MainActivity` | `ACTION_MAIN` / `CATEGORY_LAUNCHER`; vollständige Bedien-, Konfigurations- und Diagnoseoberfläche |
| `ShareActivity` | `ACTION_VIEW`; DEFAULT + BROWSABLE; URI-Schema `geo`, `google.navigation` |
| `ShareActivity` | `ACTION_VIEW`; DEFAULT + BROWSABLE; HTTPS-Host `maps.app.goo.gl` bzw. `goo.gl` mit Pfadpräfix `/maps/` |
| `ShareActivity` | `ACTION_SEND`; DEFAULT; MIME `text/*` |

VIEW liest `Intent.getDataString()`. SEND liest `Intent.EXTRA_TEXT` als CharSequence; ersatzweise das erste ClipData-Element (Text oder geo-/HTTPS-URI). Ein nicht enthaltener EXTRA_SUBJECT kann bei einem mit HTTPS oder geo beginnenden Text als Titel vorangestellt werden. Weitere lange Kartenlinks werden über geteilten Text oder Einfügen verarbeitet, nicht über einen allgemeinen HTTPS-Intent-Filter. Keine Verarbeitung mehrerer Ziele via ACTION_SEND_MULTIPLE.

### Beobachteter Eingang aus park4night

```text
Action: android.intent.action.VIEW
MIME-Type: null
Data URI:
geo:46.6872,15.975667?q=46.6872,15.975667(Camping%20Parktherme)
Extras: keine
```

Ergebnis: latitude = 46.6872, longitude = 15.975667, name = Camping Parktherme, address = leer. Der nichtleere Parameter q hat Vorrang vor den Basiskoordinaten; URL-Escapes werden UTF-8-dekodiert. Ein q mit Ortsnamen statt Koordinaten führt zur Adresssuche, nicht zum ersatzweisen Senden des Basispunkts.

### Unterstützte Formatbeispiele (implementiert)

| Quelle | Beispiel (Dekodierung bzw. Zielparameter) |
|---|---|
| Android-Navigation | `google.navigation:q=46.6872,15.975667` |
| Google Maps | `/maps/search/?api=1&query=46.6872%2C15.975667`; bei Route explizites `destination` oder `daddr`; eindeutiger Orts-Pin `!3d46.6872!4d15.975667` |
| OpenStreetMap | `https://www.openstreetmap.org/?mlat=46.6872&mlon=15.975667` |
| OsmAnd / Waze | `https://osmand.net/map?pin=46.6872,15.975667`; `https://www.waze.com/ul?ll=46.6872,15.975667` |
| Apple Maps (Link) | `https://maps.apple.com/?daddr=46.6872,15.975667` oder `ll` mit Ortslabel `q` |
| GPS-Text | `46.6872,15.975667 (Camping Parktherme)`; Semikolon statt Komma oder beschriftete Lat-/Lon-Zeilen |

**Validierung:** Ein eindeutiger Zielpunkt, endliche Dezimalwerte in Grad (Breite −90…90, Länge −180…180). Eingabetext bis 16.384 Zeichen. Mehrere verschiedene Pins/Links bzw. mehrere erkannte GPS-Zeilen werden abgelehnt. Kein bloßer Kartenmittelpunkt `@lat,lon` oder Apple-`ll` ohne Label als Ziel. Koordinaten werden nicht geraten.

<!-- PAGE -->
## 2 · S2/S3: Kurzlink und Adressumrechnung

Google Maps übergibt häufig einen Namen mit einem Kurzlink; kein festes Koordinatenformat ist garantiert. Die App versucht zunächst, explizite Zielkoordinaten lokal zu lesen. Nur zur Auflösung noch nicht eindeutiger Google-Maps-Links wird ein HTTPS-Abruf ausgeführt.

### S2 · Google-Maps-Auflösung

| Element | Implementierung in 0.2 |
|---|---|
| Transport | HTTPS GET mit HttpURLConnection, keine automatische Redirect-Verfolgung, keine JavaScript-Ausführung |
| Zulässige Adressen | maps.app.goo.gl, goo.gl/maps/… und definierte Google-Domains mit Maps-Pfad bzw. Maps-Subdomain oder /url; HTTPS ohne Userinfo, Port 443 oder Standard |
| Weiterleitungen | HTTP 301, 302, 303, 307, 308; Location bzw. zulässige eingebettete Ziel-URL; Schleifenerkennung; bis 7 Schritte |
| Zeit / Größe | Connect-/Read-Timeout je 5 s; Resolver-Zeitbudget 27 s (zwischen Schritten geprüft), UI-Timeout 35 s; HTML bis 1.800.000 Byte / Lesezeitbudget 7 s |
| Auswertung | Explizite Zielparameter; eindeutiger Ziel-Pin aus strukturierten HTML-Metadaten; ggf. eindeutiger Folgelink. Mehrdeutigkeit oder fehlender GPS-Punkt → Adresse/Name |
| Zustimmung | Bei Weiterleitung an consent.google.com wird nicht zugestimmt oder umgangen. Bekannte Adresse bzw. Ortsname als Fallback. |

Die HTML-Auswertung ist heuristisch, keine offizielle Maps-API; Änderungen seitens Google können den Import beeinträchtigen. Es gibt keinen API-Key und kein eingebettetes WebView-Skript.

### S3 · Android Geocoder

```java
new Geocoder(context, Locale.getDefault())
    .getFromLocationName(suchtext, 5, geocodeListener);
```

Voraussetzung: Geocoder.isPresent(); Suchtext 1–300 Zeichen; Zeitlimit 25 s. Der Dienst kann die Suchadresse online an seinen Anbieter übertragen. Rückgabe: bis zu fünf Address-Kandidaten; ausschließlich solche mit gültigen Latitude-/Longitude-Werten werden angezeigt. Der ursprüngliche Name bleibt erhalten, die Adresse stammt aus Address.getAddressLine(0) bzw. dem Suchtext. Nutzer muss einen Treffer wählen, auch bei nur einem Vorschlag. „Immer umrechnen“ automatisiert nur den Suchstart, nicht die Auswahl.

### Beobachteter Ablauf: Irish Viking Pub

```text
Geteilter Ortsname: Irish Viking Pub
Kurzlink: https://maps.app.goo.gl/[Kennung]
HTTP 302 → www.google.com/maps/place/… → HTTP 302 (Consent)
Suchadresse: Rainerstraße 23, 4910 Ried im Innkreis
Geocoder: 1 Vorschlag → Nutzer wählt Treffer
GPS: 48.207758899999995, 13.4858196
Adresse: Rainerstraße 23, 4910 Ried im Innkreis, Österreich
```

Das Ergebnis ist ein geokodierter Adresspunkt, nicht notwendigerweise der original markierte Maps-Zielpunkt. Der erfolgreiche anschließende BLE-Versand ist in Abschnitt 6 dokumentiert.

<!-- PAGE -->
## 3 · S4: Bluetooth-LE/GATT-Schnittstelle

Smartphone = GATT-Client (Central); ZENEC = GATT-Server (Peripheral). Verbindung via `connectGatt(context, false, callback, TRANSPORT_LE)`. Kein Bluetooth-Classic-SPP, kein Android Auto und keine FREEONTOUR-App für den Transfer erforderlich.

### UUID-Vertrag (beobachtet und implementiert)

| GATT-Objekt | UUID | Verwendung |
|---|---|---|
| Service | `5f4042e1-78cc-4a75-82d3-4d01282ed143` | Zielübertragung |
| WRITE (TX) | `5f4042e1-78cc-4a75-82d3-4d01282ed144` | PROPERTY_WRITE; Write Request mit Response |
| NOTIFY (RX) | `5f4042e1-78cc-4a75-82d3-4d01282ed145` | PROPERTY_NOTIFY; Geräteantwort |
| CCCD (RX) | `00002902-0000-1000-8000-00805f9b34fb` | Client Characteristic Configuration Descriptor; `01 00` schaltet Notifications ein |

TX/RX sind aus Sicht des Smartphones benannt. Für BLE sind die Systemrechte BLUETOOTH_SCAN (neverForLocation) und BLUETOOTH_CONNECT („Geräte in der Nähe“) nötig. Bluetooth muss eingeschaltet sein. Keine Standortberechtigung oder Geräte-MAC im Datenpaket.

### Zustands- und Timingvertrag

| Phase | Aktion / Erfolgsbedingung | Zeitlimit |
|---|---|---|
| SCAN | Low-latency Scan; lokal auf beworbenen Service oder Namen mit Präfix ZENEC filtern. Gemerktes Gerät + Service → direkt verbinden; sonst Auswahl nach Scanende, RSSI-sortiert. | 10 s |
| CONNECT | GATT verbinden; Status 0, STATE_CONNECTED (2). | 15 s |
| DISCOVER | Service, beide Characteristics, Properties und CCCD prüfen; Gerät merken. | 10 s |
| MTU | `requestMtu(517)`; Status 0, vereinbarte MTU ≥ Paketlänge + 3. | 10 s |
| SUBSCRIBE | `setCharacteristicNotification(rx,true)`; CCCD schreiben; Start und Callback Status 0. | 10 s |
| WRITE | `writeCharacteristic(tx,payload,WRITE_TYPE_DEFAULT)`; Start und Callback Status 0. | 12 s |
| ACK | Exakte 10-Byte-Notification auf RX; auch bei Eingang während WRITE akzeptiert, wenn Write-Callback danach erfolgreich ist. | 12 s nach Write |

Vorab maximal 514 Byte Nutzdaten; nach MTU-Aushandlung maximal MTU − 3. Beispiel: MTU 517 → 514 Byte. Kein Fragmentieren oder spekulativer Langschreibvorgang. Bei fehlendem Dienst, inkompatiblen Properties, zu kleiner MTU, Timeout oder Fehler wird gestoppt; GATT getrennt und geschlossen. Keine automatische Wiederholung. Wurde ein Write gestartet, ist der tatsächliche Empfang bei fehlender Bestätigung offen. Nutzerinteraktionen (Berechtigung, Geräteauswahl) haben kein festes Phasenzeitlimit.

<!-- PAGE -->
## 4 · S4: Nutzdaten und Antwortformat

Das Ziel ist eine verschachtelte Protobuf-Wire-Nachricht ohne zusätzliches eigenes Framing. Der Encoder erzeugt die Felder stets in der unten angegebenen Reihenfolge. Die Bezeichnungen außer den bekannten Nutzdaten sind abgeleitet; eine offizielle .proto-Datei liegt nicht vor.

### Nachrichtenstruktur (TX)

| Ebene | Feld | Wire-Typ / Schlüssel | Wert |
|---|---|---|---|
| Envelope | 2 | Varint (0) · `10` | 1 (Semantik unbekannt) |
| Envelope | 4 | Varint (0) · `20` | 1 (Semantik unbekannt) |
| Envelope | 5 | Length-delimited (2) · `2A` | Payload-Nachricht |
| Payload | 2 | Length-delimited (2) · `12` | Target-Nachricht |
| Target | 1 | Fixed64 (1) · `09` | Latitude, IEEE-754 double, Little Endian |
| Target | 2 | Fixed64 (1) · `11` | Longitude, IEEE-754 double, Little Endian |
| Target | 3 | Length-delimited (2) · `1A` | Zielname UTF-8, leere UI-Eingabe → GPS-Ziel |
| Target | 4 | Length-delimited (2) · `22` | Adresse UTF-8; auch leer explizit: `22 00` |

Jede Feldkennung ist (Feldnummer × 8) + Wire-Typ; Length-delimited-Felder führen die Byte-Länge als Varint (Basis 128) vor den Daten. Umlaute und ß beanspruchen mehr als ein Byte. Es werden keine Fahrzeughöhen, Gewichte, Zwischenziele, Prüfsummen oder Anmeldeinformationen in dieser Nachricht kodiert.

### Rekonstruiertes, illustratives .proto-Schema für TX

```protobuf
syntax = "proto2";
message Envelope {
  optional uint32 field2 = 2;  // beobachteter Wert 1
  optional uint32 field4 = 4;  // beobachteter Wert 1
  optional Payload payload = 5;
}
message Payload { optional Target target = 2; }
message Target {
  optional double latitude = 1;
  optional double longitude = 2;
  optional string name = 3;
  optional string address = 4;
}
```

Damit das Ergebnis bytegleich ist, müssen alle Felder einschließlich der leeren Adresse explizit gesetzt werden. Der Java-Code nutzt einen eigenen Wire-Encoder, keinen generierten Protobuf-Stub.

### Geräteantwort (RX)

```text
10 01 20 01 2A 04 08 01 10 01
```

Envelope: f2 = 1, f4 = 1; f5 enthält vier Bytes mit Varints f1 = 1, f2 = 1. Der Inhalt wird nicht semantisch interpretiert: 0.2 vergleicht exakt alle zehn Bytes mit dem FREEONTOUR-Referenzmitschnitt. Erfolg = erfolgreicher GATT-Write UND identische RX-Notification. Andere Antworten werden protokolliert und nicht als Erfolg gewertet. Eine bestätigte Übertragung belegt nicht die korrekte Zielanzeige oder Routenführung.

<!-- PAGE -->
## 5 · Beispieldaten: Geo-Import und Direktversand

Die Hexdaten sind vollständige Anwendungsnutzlasten, ohne ATT-/HCI-Header. Alle folgenden TX-Bytefolgen wurden aus den jeweiligen Eingabefeldern unabhängig nachgerechnet; die als beobachtet bezeichneten Folgen stimmen mit den bereitgestellten Logs überein.

### A · Park4night: Eingang beobachtet, TX berechnet

- Ziel: Camping Parktherme
- GPS: 46.6872, 15.975667 · Adresse leer · 48 Byte (berechnet)
- Nachweis: Geo-URI empfangen; für exakt diese Koordinaten kein eigener BLE-ACK-Mitschnitt vorgelegt.

```text
10 01 20 01 2A 2A 12 28 09 D5 E7 6A 2B F6 57 47
40 11 A7 92 01 A0 8A F3 2F 40 1A 12 43 61 6D 70
69 6E 67 20 50 61 72 6B 74 68 65 72 6D 65 22 00
```

### B · Bad Radkersburg: TX und RX beobachtet

- Ziel: Bad Radkersburg, 13 Thermenstraße
- GPS: 46.68889, 15.979533 · Adresse leer · 64 Byte
- Log 12:21:09–12:21:34: MTU 517; CCCD und Write bestätigt; RX entspricht Referenz.

```text
10 01 20 01 2A 3A 12 38 09 4E 45 2A 8C 2D 58 47
40 11 9E B4 70 59 85 F5 2F 40 1A 22 42 61 64 20
52 61 64 6B 65 72 73 62 75 72 67 2C 20 31 33 20
54 68 65 72 6D 65 6E 73 74 72 61 C3 9F 65 22 00
```

Dekodierung: 2A 3A = 58 Byte Payload; 12 38 = 56 Byte Target; 09 und 11 leiten je 8 Byte double ein; 1A 22 = 34 Byte Zielname (UTF-8, ß = C3 9F); 22 00 = leere Adresse.

### C · Taiskirchen: TX und RX beobachtet

- Ziel: Taiskirchen im Innkreis, 364/10 Am Pfarrgrund
- GPS: 48.263933, 13.566923 · Adresse leer · 75 Byte
- Log 12:22:58–12:23:00: MTU 517; CCCD und Write bestätigt; RX entspricht Referenz.

```text
10 01 20 01 2A 45 12 43 09 E7 AA 79 8E C8 21 48
40 11 4E B3 40 BB 43 22 2B 40 1A 2D 54 61 69 73
6B 69 72 63 68 65 6E 20 69 6D 20 49 6E 6E 6B 72
65 69 73 2C 20 33 36 34 2F 31 30 20 41 6D 20 50
66 61 72 72 67 72 75 6E 64 22 00
```

**RX für B und C:** `10 01 20 01 2A 04 08 01 10 01`. Beide Beispiele belegen, dass Feld 4 mit leerer Zeichenfolge von der getesteten Gerätekombination auf Protokollebene bestätigt wird.

<!-- PAGE -->
## 6 · Beispieldaten: Google Maps und Referenz

### D · Irish Viking Pub: TX und RX beobachtet

GPS: 48.207758899999995, 13.4858196 · Name: Irish Viking Pub · Adresse: Rainerstraße 23, 4910 Ried im Innkreis, Österreich · 98 Byte.

```text
10 01 20 01 2A 5C 12 5A 09 F9 79 F8 D7 97 1A 48
40 11 F8 82 BB 58 BD F8 2A 40 1A 10 49 72 69 73
68 20 56 69 6B 69 6E 67 20 50 75 62 22 34 52 61
69 6E 65 72 73 74 72 61 C3 9F 65 20 32 33 2C 20
34 39 31 30 20 52 69 65 64 20 69 6D 20 49 6E 6E
6B 72 65 69 73 2C 20 C3 96 73 74 65 72 72 65 69
63 68
```

Auszug aus dem erfolgreichen Test vom 22.12.2026 (Zeitstempel aus dem Nutzertest; Gerätekennung weggelassen):

```text
14:20:08.686 Adressvorschlag gewählt
14:20:10.732 Zielpaket 98 B
14:20:10.758 BLE-Suche gestartet
14:20:11.402 GATT Verbindung: Status 0 / Zustand 2
14:20:12.606 Service, WRITE und NOTIFY verifiziert
14:20:12.714 MTU: 517 Bytes; Status 0
14:20:12.807 CCCD write response: 0
14:20:12.896 Ziel write response: 0
14:20:12.938 RX: 10 01 20 01 2A 04 08 01 10 01
14:20:12.943 Versand abgeschlossen
```

### E · FREEONTOUR-Referenz aus dem Projekt (126 Byte)

GPS: 46.68686, 15.97869 · Name: Campingplatz der Parktherme Bad Radkersburg · Adresse: Thermenstraße 30, 8490, Bad Radkersburg, Österreich. Das erwartete Originalpaket ist in ProtocolTest.java abgelegt und dient als Byte-für-Byte-Regressionstest für den selbst entwickelten Encoder.

```text
10 01 20 01 2A 78 12 76 09 1D 77 4A 07 EB 57 47
40 11 30 D8 0D DB 16 F5 2F 40 1A 2B 43 61 6D 70
69 6E 67 70 6C 61 74 7A 20 64 65 72 20 50 61 72
6B 74 68 65 72 6D 65 20 42 61 64 20 52 61 64 6B
65 72 73 62 75 72 67 22 35 54 68 65 72 6D 65 6E
73 74 72 61 C3 9F 65 20 33 30 2C 20 38 34 39 30
2C 20 42 61 64 20 52 61 64 6B 65 72 73 62 75 72
67 2C 20 C3 96 73 74 65 72 72 65 69 63 68
```

Die realen Mitschnitte B–D entstanden bei der Entwicklung vor Veröffentlichung von 0.2. Die dokumentierte BLE-Kodierung und der Antwortvergleich sind in 0.2 identisch; der Nutzer bestätigte anschließend die Funktion der kompakten Version. Keine neue Hardwareprüfung für dieses Dokument.

<!-- PAGE -->
## 7 · Ablaufdiagramm: Zielimport und Sendeentscheidung

S1–S3: Die kompakte Teilen-Oberfläche und die direkt gestartete Konfigurationsoberfläche teilen dieselbe Import- und Übertragungslogik, unterscheiden sich aber durch die Automatik.

```mermaid
flowchart TD
    A["Quell-App: Teilen / Navigation → ShareActivity"] --> P["Eingabe übernehmen und parsen"]
    B["App-Symbol → MainActivity: manuell / Einfügen"] --> P
    P --> H{"Maps-Link aufzulösen?"}
    H -- Ja --> U["Kontrollierte HTTPS-Auflösung"]
    H -- Nein --> K
    U --> K{"Import-Ergebnis"}
    K -- GPS --> V["Ziel validieren"]
    K -- Adresse --> G["Adressumrechnung erlauben → Geocoder"]
    K -- "kein Ziel / Fehler" --> E["Stopp / manuell korrigieren"]
    G --> R{"Treffer vom Nutzer gewählt?"}
    R -- Ja --> V
    R -- Nein --> E
    V --> D{"Kompakt + AutoSend + neuer Import + bereit?"}
    D -- Ja --> T["Einmal automatisch senden"]
    D -- Nein --> N["Nutzer tippt Senden"]
    T --> F["S4: BLE-Transfer"]
    N --> F
```

**Automatik:** Nur ein neuer Share-Vorgang im Kompaktmodus kann nach gültigem Import einmalig automatisch senden, sofern AutoSend aktiviert ist und kein Vorgang läuft. Die ausführliche Ansicht sendet nur manuell; die Wiederherstellung eines früheren Ziels startet ebenfalls keinen automatischen Versand. Eine bestätigte Adressauswahl kann im Kompaktmodus unmittelbar den automatischen Versand auslösen.

<!-- PAGE -->
## 8 · Ablaufdiagramm: BLE-Transfer und Rückmeldung

S4: Die Anwendung prüft den Service vor Nutzdatenversand und wertet die beiden Erfolgssignale unabhängig voneinander aus.

```mermaid
flowchart TD
    A["Ziel validieren + Protobuf kodieren (≤ 514 B)"] --> B["BLE-Berechtigung / Bluetooth aktiv"]
    B --> C["Scan, gemerktes Gerät oder Nutzerwahl"]
    C --> D["GATT verbinden + Service / Properties / CCCD prüfen"]
    D --> E["MTU 517 anfragen; Paket passt in MTU − 3"]
    E --> F["RX-Notifications aktivieren; CCCD 01 00; Status 0"]
    F --> G["TX: Write Request (mit Response)"]
    G --> H{"Write-Callback 0 UND exakte RX-Notification?"}
    H -- Ja --> I["Erfolg; Verbindung trennen / schließen"]
    I --> J{"Kompakt + AutoClose?"}
    J -- Ja --> K["Status/Toast; nach 1,5 s schließen"]
    J -- Nein --> L["Erfolgsstatus anzeigen"]
    H -- "Fehler / Timeout" --> X["Stopp: trennen / schließen; kein Auto-Retry"]
    B -. "Fehler / Abbruch in jeder Phase" .-> X
    D -. Fehler .-> X
    F -. Fehler .-> X
```

Die Notifications können nach dem Start des Schreibvorgangs bereits vor dessen Write-Callback eintreffen. Der Programmzustand hält beide Flags fest. Ein Erfolg wird erst gemeldet, wenn die beiden Bedingungen erfüllt sind. Eine abweichende Notification führt nicht unmittelbar zum Stopp: Bis zum ACK-Timeout kann noch eine passende Antwort eintreffen.

**Sicherheitsgrenze:** Wurde der Write gestartet, aber nicht eindeutig bestätigt, vor einem manuellen Neuversand zuerst die Zielanzeige am ZENEC prüfen. Es gibt keine Überprüfung der vom Navi berechneten Route. Bedienung und Tests im stehenden Fahrzeug durchführen.

<!-- PAGE -->
## 9 · S5: Konfiguration, Diagnose und Erweiterung

### Lokaler Schnittstellenvertrag

SharedPreferences `zenec_shared_v2` (MODE_PRIVATE), gemeinsam für beide Activities. Die Konfigurationsschalter sind nur über das App-Symbol erreichbar. Die ausführliche Teilen-Ansicht dient zusätzlich zur Fehlersuche.

| Schlüssel | Bedeutung / Standard |
|---|---|
| `autoSend` | true; einmaliger automatischer Versand im Kompaktmodus |
| `autoClose` | true; kompakte Ansicht nach bestätigtem Versand nach 1.500 ms schließen |
| `detailedShare` | false; ausführliche Ansicht beim Teilen aktivierbar |
| `autoMapGeocode` | false; „Immer umrechnen“ startet Suche künftig ohne erneuten Dialog, nicht die Trefferauswahl |
| `deviceAddress`, `deviceName` | lokal gemerktes Zielgerät; keine Befehlsdaten |
| `lastName`, `lastLat`, `lastLon`, `lastAddress` | zuletzt gespeicherte Zieldaten |
| `lastSource`, `lastInput`, `lastLookup`, `lastRevision` | Herkunft, Rohübergabe, Suchtext und Snapshot-Revision |
| `log` | lokales Testprotokoll mit Zeitstempel, Zuständen, Zielkoordinaten sowie TX-/RX-Hexdaten |

Protokoll: Auf etwa 30.000 Zeichen begrenzt; bei Überschreitung wird an einer Zeilengrenze auf ungefähr 24.000 gekürzt. „Testprotokoll kopieren“ übergibt den Text an die Zwischenablage; Löschen entfernt das Log, nicht den letzten Zielsnapshot. Keine automatische Upload-Schnittstelle. Android-Backup ist deaktiviert, unverschlüsselter HTTP-Verkehr untersagt. Für Adressauflösung können Daten an den jeweiligen Dienst gehen; vor Veröffentlichung Logs anonymisieren.

### Quellcode-Zuordnung für weitere Entwicklung

| Datei im Quellpaket | Zuständigkeit |
|---|---|
| AndroidManifest.xml; ShareActivity.java | Android-Registrierung und Teilen-Einstieg |
| TargetImport.java; Destination.java | Normalisierung, Zielmodell, Werteprüfung |
| LinkResolver.java; GoogleMapsPage.java | HTTPS-Auflösung und strukturierte Metadaten |
| Protocol.java | UUIDs, Protobuf-Encoder, Referenz-ACK |
| MainActivity.java; SharePolicy.java | UI, Geocoder, BLE-Zustände, Automatik, Log |
| tests/ProtocolTest.java, ImportTest.java, MapsResolutionTest.java, SharePolicyTest.java | Regression: Wire-Bytes, Formate, simulierte Maps-Antworten, Automatikregeln |

**Erweiterungsregel:** Neue Quellen über TargetImport ergänzen und mit eindeutigen sowie mehrdeutigen Eingaben testen. Bei weiteren Navi-Modellen zunächst GATT-UUIDs, Eigenschaften, MTU und Antwortformat verifizieren. Es wird keine allgemeine ZENEC-Kompatibilität zugesichert; keine explizite anwendungsseitige Authentisierung, keine bestätigte Bedeutung der unbekannten Felder. Bei maximaler Sicherheit AutoSend ausschalten und Ziel manuell prüfen, da die exportierte ShareActivity auch von anderen Apps mit gültigem Intent aufgerufen werden kann.

Quellbezug: [explizites Release-Quellarchiv 0.2](https://github.com/DietmarSekot/send-to-zenec/releases/download/v0.2-beta/SendToZENEC_0.2_Source.zip), dort insbesondere app/src/main/java/at/zenec/sendto/ sowie tests/. Die Beispiele A–D stammen aus den Gesprächs-/Testprotokollen vom 22.12.2026; E aus dem Projekt. Keine Inhalte aus proprietärem Fremdquellcode übernommen.

