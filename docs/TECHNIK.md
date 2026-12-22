# Technische Architektur und Erweiterbarkeit

## Datenfluss

```
Quell-App: geo-URI / ACTION_SEND / Google-Maps-Link
    -> ShareActivity (kompakt oder Diagnoseansicht)
    -> TargetImport / LinkResolver / GoogleMapsPage
    -> Destination (GPS, Name, optionale Adresse)
    -> Protocol.encode
    -> BLE-Scan / GATT-Verbindung / Dienstauswahl / MTU / Notify / Write
    -> Geräteantwort auswerten -> Status anzeigen
```

- `MainActivity`: ausführliche UI, gemeinsame Logik, Gerätesuche, Geocoder, Versandablauf.
- `ShareActivity`: separater Android-Einstieg für Teilen/geo; Konfiguration nur über Startsymbol.
- `TargetImport`: Ziel-Parsing, Priorisierung expliziter GPS-Daten, Ablehnung widersprüchlicher Angaben.
- `LinkResolver`: kontrollierte HTTPS-Auflösung unterstützter Google-Maps-Links, Redirect-Limits, Adressfallback; kein Ausführen von fremdem JavaScript.
- `GoogleMapsPage`: strukturierte Zielmetadaten, keine implizite Übernahme des Kamera-Mittelpunkts.
- `Destination`: Werteprüfung und Zielmodell.
- `Protocol`: BLE-Dienst/Characteristics, Protobuf-Kodierung und Vergleich der beobachteten Antwortbytes.
- `SharePolicy`: einmaliger automatischer Versand nach neuem Import, kein automatisches Wiederholen nach Fehler oder Wiederherstellung.
- `tests/`: JVM-Regressionstests ohne physische Geräte; Beispieladressen/Links werden nur als Mock-Daten behandelt. Ein öffentlich bekannter Campingplatz bleibt als explizit ladbares, bytegenaues Referenzziel des ursprünglichen Tests erhalten.

## Weitere Quell-Apps

1. Prüfe, ob die Quell-App `ACTION_VIEW` (geo / google.navigation) oder `ACTION_SEND` (text/*) verwendet.
2. Erfasse nur die notwendige Datenstruktur, nicht komplette private Geräteberichte. Anonymisiere Beispielwerte.
3. Erweitere `TargetImport`; ergänze Regressionstests für konkrete und mehrdeutige Ziele.
4. Bei fehlenden GPS-Daten keine Koordinaten erraten. Adressumrechnung bleibt eine ausdrücklich bestätigte Auswahl.
5. Teste zunächst im Diagnosemodus, im stehenden Fahrzeug.

## Weitere ZENEC-Modelle

Prüfe zuerst die vorhandene Dienst-/Characteristic-Kompatibilität. Daten werden in 0.2 nur nach Dienstprüfung und ausreichend großer MTU gesendet. Ein bekanntes Antwortmuster wird als Bestätigung des Geräts behandelt; bei unbekannter Antwort erfolgt kein automatischer erneuter Versand. Neue Geräte und Firmware-Stände bitte separat in der Kompatibilitätsliste dokumentieren, ohne personenbezogene Gerätedaten.

## Offene Entwicklungspunkte

- Reale Tests mit weiteren Android-Versionen, Geräten, Firmware-Ständen und Quell-Apps.
- Weitere Eingangsformate und bessere Adressauflösung.
- Optionaler, standardmäßig manueller Sicherheitsmodus für externe Android-Intents; aktuell kann ein extern aufgerufener freigegebener Intent mit gültigem Ziel gemäß Nutzereinstellung automatisch senden.
- Automatisierter Android-UI-Test, reproduzierbarer Gradle-Release-Build und CI.
- Bessere Trennung von UI und BLE-Lebenszyklus.

Nur eigene, neu implementierte Beiträge und anonymisierte Testdaten einreichen. Kein proprietärer Fremdquellcode, keine vollständigen HCI-Mitschnitte, keine privaten Schlüssel.
