# Schritt-für-Schritt-Benutzeranleitung

## A. Ziel aus park4night senden

1. Öffne **park4night**.
2. Wähle den gewünschten Camping- oder Stellplatz.
3. Tippe auf die Funktion zum Navigieren bzw. zum Öffnen in einer Navigations-App.
4. Wähle **Send to ZENEC** aus der Android-App-Auswahl. Falls Android nach einer Standard-App fragt, wähle für den ersten Test möglichst „Nur diesmal“.
5. Die übernommenen Zielkoordinaten und ggf. der Name werden angezeigt.
6. Wenn die automatische Übertragung aktiv ist, sucht die App dein gespeichertes ZENEC und sendet das Ziel. Bei erstmaliger Übertragung kann eine Geräteauswahl erscheinen. Wenn die Automatik aus ist, tippe auf **Ziel senden**.
7. Bei **Ziel übertragen** wurde die erwartete Geräteantwort empfangen. Prüfe am ZENEC, ob das richtige Ziel angeboten wird. Bei standardmäßig aktiviertem „automatisch schließen“ kehrt die App anschließend zur Quell-App zurück.
8. Starte die Navigation am ZENEC nach eigener Kontrolle.

## B. Ziel aus Google Maps senden

1. Öffne **Google Maps**.
2. Suche einen Ort, eine Adresse oder setze einen konkreten Karten-Pin. Wähle das gewünschte Ziel.
3. Öffne die Ortsdetails und tippe auf **Teilen**.
4. Tippe im Android-Teilen-Menü auf **Send to ZENEC**.
5. Wenn Google Maps GPS-Daten direkt mitgibt oder der Link einen eindeutigen Zielpunkt enthält, übernimmt die App diesen Zielpunkt und sendet ihn gemäß Automatik-Einstellung.
6. Wenn Google nur einen Kurzlink teilt, löst die App diesen über HTTPS auf. Enthält der aufgelöste Link keine eindeutigen Zielkoordinaten, wird die Ortsinformation/Adresse angezeigt.
7. Bei einem Adresslink wähle im Dialog **Jetzt umrechnen** (einmalig) oder **Immer umrechnen** (dauerhafte Erlaubnis). Der Android-Adressdienst kann den Suchtext an seinen Anbieter übertragen.
8. Wähle aus den Vorschlägen den richtigen Zielpunkt aus. Prüfe Name, Adresse und Koordinaten sorgfältig; die Koordinaten einer Adresssuche können vom Google-Ortsmarker abweichen. Wenn der Treffer nicht eindeutig ist, brich ab oder verwende einen direkt geteilten Karten-Pin.
9. Nach Auswahl des Treffpunkts startet im Automatikmodus die Übertragung. Im manuellen Modus **Ziel senden** wählen.
10. Prüfe den Zielpunkt am ZENEC. Die Routenführung startet nicht zwingend automatisch; den gewünschten Vorgang am Navi bestätigen.

Wenn **Send to ZENEC** nicht in der App-Auswahl erscheint: Link in Google Maps kopieren, Send to ZENEC direkt öffnen und unter **Ziel aus anderer App** → **Aus Zwischenablage übernehmen** antippen.

## C. Koordinaten oder Links manuell übernehmen

1. Öffne **Send to ZENEC** direkt über das App-Symbol (nicht über Teilen).
2. Im Abschnitt **Navigationsziel** kannst du Zielname, Breitengrad, Längengrad und optional Adresse eintragen. Breiten- und Längengrad getrennt, in Dezimalgrad (Beispiel: 48.2000 und 13.4000 – nur ein Muster, kein empfohlenes Reiseziel).
3. Für einen kopierten Link oder GPS-Text im Bereich **Ziel aus anderer App** entweder **Aus Zwischenablage übernehmen** antippen oder Text im Eingabefeld einfügen und **Eingegebenes Ziel übernehmen** antippen.
4. Falls keine eindeutigen Koordinaten vorhanden sind, Adresse/Ortsname eingeben und **Adresse in GPS umrechnen (Internet)** wählen. Den richtigen Vorschlag bestätigen.
5. Prüfe die Zielangaben.
6. Tippe auf **Ziel an ZENEC senden** und warte auf die Antwort.
7. Prüfe die Anzeige am Navi.

## D. Einstellungen / Diagnosemodus

Die Konfiguration öffnet sich nur beim direkten Aufruf vom App-Symbol. Oben findest du **Übertragung beim Teilen**:

| Einstellung | Verhalten |
| --- | --- |
| Erkannte Ziele automatisch senden | Ein (Standard): gültiges GPS-Ziel aus einer anderen App wird automatisch übertragen; aus Adresssuche abgeleitete Koordinaten erst nach Auswahl. Aus: du tippst selbst auf „Ziel senden“. |
| Nach ZENEC-Bestätigung automatisch schließen | Ein (Standard): nach bekannter Antwort und erfolgreichem Schreibvorgang wird die kompakte Ansicht beendet. Aus: Status bleibt bis zum Schließen sichtbar. |
| Ausführliche Oberfläche beim Teilen (Diagnosemodus) | Aus (Standard): kompakte Ansicht. Ein: bisherige vollständige Oberfläche beim nächsten Teilen, ohne automatischen Versand oder automatisches Schließen. |

Für den Alltag sind die ersten beiden Einstellungen standardmäßig eingeschaltet. Aktiviere den Diagnosemodus, wenn du mehr Daten sehen, neue Quellen testen oder die Verarbeitung vor dem Senden kontrollieren möchtest. Bei Bedarf lässt sich im Bereich **Ziel aus anderer App** die automatische Maps-Adressumrechnung deaktivieren.

**Wichtig:** Android erlaubt anderen Apps, freigegebene Navigations-Intents aufzurufen. Wenn du nicht willst, dass eine Zielübergabe ohne weitere Bestätigung zum BLE-Versand führt, schalte „Erkannte Ziele automatisch senden“ aus oder aktiviere den Diagnosemodus.

## E. Gerät wechseln

1. Öffne die App direkt.
2. Scrolle zu **Navigationsgerät**.
3. Wähle **Navi suchen / wechseln**.
4. Wähle das eigene, gewünschte ZENEC in der Trefferliste. Bei Geräten mit nur erkanntem Namen wird der benötigte Dienst beim Versand überprüft.

## F. Fehler analysieren

1. Brich einen laufenden Vorgang nur dann ab, wenn nötig. Bei unklarer Übertragung zuerst am Navi nachsehen, ob das Ziel bereits angekommen ist.
2. Öffne die App direkt.
3. Scrolle zu **Testprotokoll**. Die letzte Übertragung bleibt auch nach dem automatischen Schließen gespeichert.
4. Tippe bei Bedarf auf **Testprotokoll kopieren**. Entferne persönliche Koordinaten, Adressen, Zielnamen, vollständige Links, Bluetooth-Gerätekennungen und hexadezimale Nutzdaten (sie können dieselben Informationen enthalten), bevor du das Protokoll Dritten gibst.
5. Falls gewünscht: **Protokoll löschen**. Dadurch wird nur der Textverlauf gelöscht, nicht die separat gespeicherten letzten Zieldaten und die Geräteauswahl.
6. Aktiviere für den nächsten Test den Diagnosemodus.

Siehe [Fehlerbehebung](FEHLERBEHEBUNG.md) für typische Probleme und Lösungen.
